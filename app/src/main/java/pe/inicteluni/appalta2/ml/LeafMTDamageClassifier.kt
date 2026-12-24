package pe.inicteluni.appalta2.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.Log

import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import kotlin.math.exp

data class DiagnosisMTResult(
    val mascaraBitmap: Bitmap?,
    val states: List<Pair<Int, Float>>,
    val face: Pair<Int, Float>?
)

class LeafMTDamageClassifier(
    context: Context,
    modelPath:  String = "leaf_mt_damage_classifier.tflite"){

    // 1. Configuración del modelo con LiteRT Edge
    private val model: CompiledModel = CompiledModel.create(
        context.assets,
        modelPath,
        CompiledModel.Options(Accelerator.CPU) // Puedes probar Accelerator.GPU más adelante
    )

    private val inputBuffers = model.createInputBuffers()
    private val outputBuffers = model.createOutputBuffers()

    // Constantes de la red
    private val IMG_SIZE = 512
    private val NUM_DAMAGE_CLASSES = 5
    private val NUM_FACE_CLASSES = 2 // Ajustar a tu cantidad de patologías (Ej: Mosca Blanca, Queresas...)
    private val mean = floatArrayOf(0.485f, 0.456f, 0.406f)
    private val std = floatArrayOf(0.229f, 0.224f, 0.225f)

    fun analyze(bitmap: Bitmap): DiagnosisMTResult? {
        try {
            // -----------------------------------------------------
            // 1. PREPROCESAMIENTO (Letterboxing + CHW Array)
            // -----------------------------------------------------
            val startPre = System.currentTimeMillis()

            val safeBitmap = ensureBitmapReadable(bitmap)
            val paddedBitmap = letterboxBitmap(safeBitmap)
            val inputTensor = bitmapToFloatArrayCHW(paddedBitmap)

            // Escribir en el buffer de entrada
            inputBuffers[0].writeFloat(inputTensor)

            val timePre = System.currentTimeMillis() - startPre

            // -----------------------------------------------------
            // 2. INFERENCIA (Motor Edge)
            // -----------------------------------------------------
            val startInf = System.currentTimeMillis()

            model.run(inputBuffers, outputBuffers)

            val timeInf = System.currentTimeMillis() - startInf

            // -----------------------------------------------------
            // 3. POSTPROCESAMIENTO
            // -----------------------------------------------------
            val startPost = System.currentTimeMillis()

            // Leer las tres salidas
            require(outputBuffers.size == 3) {
                "Se esperaban 3 salidas, pero se encontraron ${outputBuffers.size}"
            }

            val outputs = outputBuffers.map { it.readFloat() }

            // Identificar las salidas por su tamaño
            val maskFlat = outputs.firstOrNull {
                it.size == IMG_SIZE * IMG_SIZE
            } ?: throw IllegalStateException("No se encontró la salida de segmentación")

            val labelsFlat = outputs.firstOrNull {
                it.size == NUM_DAMAGE_CLASSES
            } ?: throw IllegalStateException("No se encontró la salida de daños")

            val faceFlat = outputs.firstOrNull {
                it.size == NUM_FACE_CLASSES
            } ?: throw IllegalStateException("No se encontró la salida de cara")

            // A. CLASIFICACIÓN MULTIETIQUETA DE DAÑOS
            val damageDetecs = mutableListOf<Pair<Int, Float>>()

            for (i in 0 until NUM_DAMAGE_CLASSES) {
                val prob = sigmoid(labelsFlat[i])

                if (prob > 0.5f) {
                    damageDetecs.add(Pair(i, prob))
                }
            }

            // B. CLASIFICACIÓN DE CARA (HAZ / ENVÉS)
            val faceProbabilities = softmax(faceFlat)

            val faceIndex = faceProbabilities.indices.maxByOrNull {
                faceProbabilities[it]
            } ?: 0

            val faceResult = Pair(
                faceIndex,
                faceProbabilities[faceIndex]
            )

            // C. SEGMENTACIÓN
            val maskBitmap = createMaskOverlay(maskFlat)

            val timePost = System.currentTimeMillis() - startPost

            if (maskBitmap == null) return null

            return DiagnosisMTResult(
                mascaraBitmap = maskBitmap,
                states = damageDetecs,
                face = faceResult
            )

        } catch (e: Exception) {
            Log.e("ML_ERROR", "Error en análisis multitarea: ${e.message}")
            return null
        }
    }

    private fun createMaskOverlay(maskFlat: FloatArray): Bitmap? {
        val totalPixels = IMG_SIZE * IMG_SIZE // 512 * 512 = 262,144 pixeles

        // Creamos un arreglo vacío para guardar los colores finales (pixel por pixel)
        val outputPixels = IntArray(totalPixels)
        var tejidoDetectado = false

        // Iteramos los 262,144 resultados de tu red neuronal
        for (i in 0 until totalPixels) {
            // Aplicamos la Sigmoide para convertir la matemática "cruda" en un porcentaje (0.0 a 1.0)
            val prob = sigmoid(maskFlat[i])

            // Si la red está más del 50% segura de que es hoja
            if (prob > 0.5f) {
                // Color.argb crea un color.
                // 120 es la transparencia (Alpha), 0 Rojo, 255 Verde, 0 Azul = Verde Semitransparente
                outputPixels[i] = Color.argb(120, 0, 255, 0)
                tejidoDetectado = true
            } else {
                // Si la red dice que es fondo (tierra, ramas, padding), lo hace invisible
                outputPixels[i] = Color.TRANSPARENT
            }
        }

        // Si la red predijo puro fondo (no vio hoja), devolvemos null para que la UI arroje el error
        if (!tejidoDetectado) return null

        // Tomamos el arreglo de colores y lo "empaquetamos" en un objeto Bitmap de Android
        return Bitmap.createBitmap(outputPixels, IMG_SIZE, IMG_SIZE, Bitmap.Config.ARGB_8888)
    }

    /**
     * Convierte la imagen al formato CHW (Canales, Alto, Ancho) en un array plano unidimensional
     */
    private fun bitmapToFloatArrayCHW(bitmap: Bitmap): FloatArray {
        val totalPixels = IMG_SIZE * IMG_SIZE
        val intValues = IntArray(totalPixels)
        bitmap.getPixels(intValues, 0, IMG_SIZE, 0, 0, IMG_SIZE, IMG_SIZE)

        // Reservamos memoria para 3 canales * 512 * 512
        val floatInput = FloatArray(totalPixels * 3)

        // Índices base para cada canal (CHW Layout)
        val rOffset = 0
        val gOffset = totalPixels
        val bOffset = totalPixels * 2

        for (i in 0 until totalPixels) {
            val pixel = intValues[i]
            val r = ((pixel shr 16) and 0xFF) / 255f
            val g = ((pixel shr 8) and 0xFF) / 255f
            val b = (pixel and 0xFF) / 255f

            floatInput[rOffset + i] = (r - mean[0]) / std[0]
            floatInput[gOffset + i] = (g - mean[1]) / std[1]
            floatInput[bOffset + i] = (b - mean[2]) / std[2]
        }
        return floatInput
    }

    private fun letterboxBitmap(original: Bitmap): Bitmap {
        val scale = IMG_SIZE.toFloat() / Math.max(original.width, original.height)
        val scaledWidth = Math.round(original.width * scale)
        val scaledHeight = Math.round(original.height * scale)

        val scaledBitmap = Bitmap.createScaledBitmap(original, scaledWidth, scaledHeight, true)
        val paddedBitmap = Bitmap.createBitmap(IMG_SIZE, IMG_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(paddedBitmap)

        canvas.drawColor(Color.BLACK)
        val left = (IMG_SIZE - scaledWidth) / 2f
        val top = (IMG_SIZE - scaledHeight) / 2f
        canvas.drawBitmap(scaledBitmap, left, top, null)

        return paddedBitmap
    }

    private fun ensureBitmapReadable(bmp: Bitmap): Bitmap {
        return if (bmp.config != Bitmap.Config.ARGB_8888) bmp.copy(Bitmap.Config.ARGB_8888, false) else bmp
    }

    private fun sigmoid(x: Float): Float {
        return (1.0 / (1.0 + exp(-x.toDouble()))).toFloat()
    }

    private fun softmax(logits: FloatArray): FloatArray {
        val maxLogit = logits.maxOrNull() ?: 0f

        val expValues = logits.map {
            exp((it - maxLogit).toDouble()).toFloat()
        }

        val sumExp = expValues.sum()

        return FloatArray(logits.size) { i ->
            expValues[i] / sumExp
        }
    }

    fun close() {
        model.close()
    }

}
