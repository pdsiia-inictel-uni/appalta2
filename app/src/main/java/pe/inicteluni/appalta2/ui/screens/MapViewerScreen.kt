
package pe.inicteluni.appalta2.ui.screens

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.sources.TileSet
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.PropertyFactory
import pe.inicteluni.appalta2.data.models.TileJsonResponse
import pe.inicteluni.appalta2.network.GeoMapConfig
import pe.inicteluni.appalta2.network.RetrofitClient
import java.net.URI
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.expressions.Expression
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import pe.inicteluni.appalta2.data.models.TreeNdviInfo
import pe.inicteluni.appalta2.data.models.NdviSummaryResponse
import org.maplibre.android.style.layers.LineLayer
import pe.inicteluni.appalta2.BuildConfig
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

@Composable
private fun LayerSwitch(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge
        )

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun NdviRangeCard(
    title: String,
    count: String,
    range: String,
    interpretation: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) color.copy(alpha = 0.10f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (selected) color.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .background(color, RoundedCornerShape(50))
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$count árboles",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = color
                    )
                }

                Text(
                    text = range,
                    style = MaterialTheme.typography.labelMedium,
                    color = color,
                    fontWeight = FontWeight.Medium
                )

                Text(
                    text = interpretation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = if (selected) "✓" else "○",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) color
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun NdviLegend() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "3. ESCALA DE VALORES NDVI",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFFD7191C),
                            Color(0xFFFF8500),
                            Color(0xFFF4D000),
                            Color(0xFFA8C900),
                            Color(0xFF43A500),
                            Color(0xFF145A00)
                        )
                    ),
                    shape = RoundedCornerShape(20.dp)
                )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("0.00", style = MaterialTheme.typography.labelSmall)
            Text("0.30", style = MaterialTheme.typography.labelSmall)
            Text("0.55", style = MaterialTheme.typography.labelSmall)
            Text("0.75", style = MaterialTheme.typography.labelSmall)
            Text("1.00", style = MaterialTheme.typography.labelSmall)
        }

        Text(
            text = "Rojo: menor NDVI · Verde: mayor NDVI",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MapLayersSheet(
    sheetState: androidx.compose.material3.SheetState,
    showRgbLayer: Boolean,
    onRgbChange: (Boolean) -> Unit,
    showNdviLayer: Boolean,
    onNdviChange: (Boolean) -> Unit,
    showOptimal: Boolean,
    onOptimalChange: (Boolean) -> Unit,
    showModerate: Boolean,
    onModerateChange: (Boolean) -> Unit,
    showLow: Boolean,
    onLowChange: (Boolean) -> Unit,
    onResetFilters: () -> Unit,
    onDismiss: () -> Unit,
    // Nuevos parámetros
    optimalCount: String,
    moderateCount: String,
    lowCount: String
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        scrimColor = Color.Black.copy(alpha = 0.45f),
        dragHandle = {
            androidx.compose.material3.BottomSheetDefaults.DragHandle()
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Análisis de vegetación NDVI",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Capas y distribución del vuelo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TextButton(onClick = onDismiss) {
                    Text("Cerrar")
                }
            }

            HorizontalDivider()

            Text(
                text = "1. CAPAS DEL MAPA",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )

            LayerSwitch(
                title = "Mosaico RGB",
                checked = showRgbLayer,
                onCheckedChange = onRgbChange
            )

            LayerSwitch(
                title = "Polígonos NDVI",
                checked = showNdviLayer,
                onCheckedChange = onNdviChange
            )

            HorizontalDivider()

            Text(
                text = "2. DISTRIBUCIÓN POR RANGO NDVI",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Toca una categoría para mostrar u ocultar sus árboles en el mapa.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            NdviRangeCard(
                title = "Óptimo",
                count = optimalCount,
                range = "NDVI mayor a 0.75",
                interpretation = "Actividad fotosintética y vigor vegetal normales. Sin estrés aparente.",
                color = Color(0xFF16852B),
                selected = showOptimal,
                onClick = { onOptimalChange(!showOptimal) }
            )

            NdviRangeCard(
                title = "Moderado",
                count = moderateCount,
                range = "NDVI 0.55 – 0.75",
                interpretation = "Disminución del vigor vegetal. Requiere monitoreo preventivo.",
                color = Color(0xFFE9A400),
                selected = showModerate,
                onClick = { onModerateChange(!showModerate) }
            )

            NdviRangeCard(
                title = "Bajo",
                count = lowCount,
                range = "NDVI menor o igual a 0.55",
                interpretation = "Posible estrés severo o muy baja biomasa foliar.",
                color = Color(0xFFD7191C),
                selected = showLow,
                onClick = { onLowChange(!showLow) }
            )

            if (!showOptimal || !showModerate || !showLow) {
                TextButton(
                    onClick = onResetFilters,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Restablecer filtros")
                }
            }

            HorizontalDivider()

            NdviLegend()
        }
    }
}

private const val TAG = "MapViewer"

/**
 * Estilo base de imágenes satelitales de Esri.
 */

private val ARC_GIS_STYLE = """
{
  "version": 8,
  "sources": {
    "arcgis-satellite": {
      "type": "raster",
      "tiles": [
        "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"
      ],
      "tileSize": 256,
      "minzoom": 0,
      "maxzoom": 17,
      "attribution": "Tiles © Esri"
    }
  },
  "layers": [
    {
      "id": "satellite-layer",
      "type": "raster",
      "source": "arcgis-satellite"
    }
  ]
}
""".trimIndent()

private fun applyNdviFilters(
    map: MapLibreMap,
    showOptimal: Boolean,
    showModerate: Boolean,
    showLow: Boolean,
    visible: Boolean,
    selectedTreeId: String?
) {
    val style = map.style ?: return

    style.removeLayer("selected-tree-layer")
    style.removeLayer("trees-ndvi-layer")

    val ndvi = Expression.toNumber(Expression.get("avg_ndvi"))

    val activeFilters = mutableListOf<Expression>()

    if (showOptimal) {
        activeFilters += Expression.gt(
            ndvi,
            Expression.literal(0.75)
        )
    }

    if (showModerate) {
        activeFilters += Expression.all(
            Expression.gt(ndvi, Expression.literal(0.55)),
            Expression.lte(ndvi, Expression.literal(0.75))
        )
    }

    if (showLow) {
        activeFilters += Expression.lte(
            ndvi,
            Expression.literal(0.55)
        )
    }

    val combinedFilter = when (activeFilters.size) {
        0 -> Expression.eq(
            Expression.get("tree_id"),
            Expression.literal("__no_matching_tree__")
        )
        1 -> activeFilters.first()
        else -> Expression.any(*activeFilters.toTypedArray())
    }

    val ndviColor = Expression.interpolate(
        Expression.linear(),
        ndvi,
        Expression.stop(0.00, Expression.color(android.graphics.Color.parseColor("#D7191C"))),
        Expression.stop(0.30, Expression.color(android.graphics.Color.parseColor("#FF8500"))),
        Expression.stop(0.55, Expression.color(android.graphics.Color.parseColor("#F4D000"))),
        Expression.stop(0.75, Expression.color(android.graphics.Color.parseColor("#A8C900"))),
        Expression.stop(0.85, Expression.color(android.graphics.Color.parseColor("#43A500"))),
        Expression.stop(1.00, Expression.color(android.graphics.Color.parseColor("#145A00")))
    )

    val treesLayer = FillLayer(
        "trees-ndvi-layer",
        "trees-ndvi-source"
    ).withFilter(combinedFilter).withProperties(
        PropertyFactory.fillColor(ndviColor),
        PropertyFactory.fillOpacity(0.75f),
        PropertyFactory.fillOutlineColor(android.graphics.Color.DKGRAY),
        PropertyFactory.visibility(
            if (visible) {
                org.maplibre.android.style.layers.Property.VISIBLE
            } else {
                org.maplibre.android.style.layers.Property.NONE
            }
        )
    )

    style.addLayer(treesLayer)

    if (selectedTreeId != null && visible) {
        highlightSelectedTree(map, selectedTreeId)
    }

}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapViewerScreen(
    storageId: String,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current

    var tileJson by remember {
        mutableStateOf<TileJsonResponse?>(null)
    }

    var mapLibreMap by remember {
        mutableStateOf<MapLibreMap?>(null)
    }

    var baseStyleReady by remember {
        mutableStateOf(false)
    }

    var cogAdded by remember {
        mutableStateOf(false)
    }

    var selectedTree by remember {
        mutableStateOf<TreeNdviInfo?>(null)
    }

    var treesLayerReady by remember {
        mutableStateOf(false)
    }

    var showLayersPanel by remember {
        mutableStateOf(false)
    }

    var showRgbLayer by remember {
        mutableStateOf(true)
    }

    var showNdviLayer by remember {
        mutableStateOf(true)
    }

    var showOptimal by remember { mutableStateOf(true) }
    var showModerate by remember { mutableStateOf(true) }
    var showLow by remember { mutableStateOf(true) }

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = false
    )

    var ndviSummary by remember {
        mutableStateOf<NdviSummaryResponse?>(null)
    }

    var isLoadingNdviSummary by remember {
        mutableStateOf(false)
    }

    // Inicializar MapLibre.
    LaunchedEffect(Unit) {
        MapLibre.getInstance(context)
    }

    // Obtener el TileJSON desde FastAPI.
    LaunchedEffect(storageId) {
        tileJson = null
        cogAdded = false

        try {

            val response = withContext(Dispatchers.IO) {
                RetrofitClient.mapsApi.getRgbTileJson(storageId)
            }

            if (!response.isSuccessful) {
                throw Exception("Error TileJSON: ${response.code()}")
            }

            tileJson = response.body()
                ?: throw Exception("TileJSON vacío")

        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo TileJSON", e)
        }
    }

    LaunchedEffect(storageId) {

        ndviSummary = null
        isLoadingNdviSummary = true

        try {

            val response = withContext(Dispatchers.IO) {
                RetrofitClient.mapsApi.getTreesNdviSummary(storageId)
            }

            if (response.isSuccessful) {

                ndviSummary = response.body()
                    ?: throw Exception("Resumen NDVI vacío")

            } else {
                throw Exception(
                    "Error obteniendo resumen NDVI: ${response.code()}"
                )
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo resumen NDVI", e)

        } finally {
            isLoadingNdviSummary = false
        }
    }

    DisposableEffect(mapLibreMap, treesLayerReady) {

        val map = mapLibreMap

        if (map == null || !treesLayerReady) {
            onDispose {}
        } else {

            val listener = org.maplibre.android.maps.MapLibreMap.OnMapClickListener { latLng ->

                // Convertir coordenadas geográficas a coordenadas de pantalla.
                val screenPoint = map.projection.toScreenLocation(latLng)

                // Consultar los polígonos visibles en el punto seleccionado.
                val features = map.queryRenderedFeatures(
                    screenPoint,
                    "trees-ndvi-layer"
                )

                if (features.isNotEmpty()) {

                    val feature = features.first()

                    try {
                        val treeId = feature
                            .getProperty("tree_id")
                            ?.asString ?: "Sin identificador"

                        val avgNdvi = feature
                            .getNumberProperty("avg_ndvi")
                            .toDouble()

                        val ndviState = feature
                            .getStringProperty("ndvi_state")

                        val treeInfo = TreeNdviInfo(
                            treeId = treeId,
                            avgNdvi = avgNdvi,
                            ndviState = ndviState
                        )

                        selectedTree = treeInfo

                        highlightSelectedTree(map, treeInfo.treeId)

                    } catch (e: Exception) {
                        Log.e(TAG, "Error leyendo propiedades del árbol", e)
                        selectedTree = null
                    }

                    true

                } else {
                    selectedTree = null
                    highlightSelectedTree(map, null)
                    false
                }
            }

            map.addOnMapClickListener(listener)

            onDispose {
                map.removeOnMapClickListener(listener)
            }
        }
    }

    // Agregar el COG cuando estén disponibles el mapa,
    // el estilo base y el TileJSON.

    LaunchedEffect(tileJson, baseStyleReady, mapLibreMap) {

        val map = mapLibreMap ?: return@LaunchedEffect
        val tiles = tileJson ?: return@LaunchedEffect

        if (!baseStyleReady || cogAdded) {
            return@LaunchedEffect
        }

        try {
            // Ajustar el zoom a toda la extensión del mosaico.
            moveCameraToMosaic(map, tiles)

            // Incorporar el mosaico RGB.
            addCogRasterLayer(
                map = map,
                tileData = tiles,
                titilerBaseUrl = GeoMapConfig.TITILER_BASE_URL
            )

            addTreesNdviLayer(
                map = map,
                storageId = storageId
            )

            treesLayerReady = true

            cogAdded = true

        } catch (e: Exception) {
            Log.e(TAG, "Error agregando la capa COG", e)
        }
    }

    LaunchedEffect(
        mapLibreMap,
        showRgbLayer,
        showNdviLayer,
        showOptimal,
        showModerate,
        showLow,
        selectedTree
    ) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (!treesLayerReady) return@LaunchedEffect

        // Visibilidad del mosaico RGB
        map.style?.getLayer("cog-rgb-layer")?.setProperties(
            PropertyFactory.visibility(
                if (showRgbLayer) {
                    org.maplibre.android.style.layers.Property.VISIBLE
                } else {
                    org.maplibre.android.style.layers.Property.NONE
                }
            )
        )

        // Aplicar filtro y visibilidad de los polígonos NDVI
        applyNdviFilters(
            map = map,
            showOptimal = showOptimal,
            showModerate = showModerate,
            showLow = showLow,
            visible = showNdviLayer,
            selectedTreeId = selectedTree?.treeId
        )
    }

    val mapView = rememberMapViewWithLifecycle()

    Box(modifier = Modifier.fillMaxSize()) {

        AndroidView(
            modifier = Modifier.fillMaxSize(),

            factory = {
                mapView.apply {

                    getMapAsync { map ->

                        // Guardar la instancia del mapa.
                        mapLibreMap = map

                        // Cargar el estilo base de ArcGIS.
                        map.setStyle(
                            Style.Builder().fromJson(ARC_GIS_STYLE)
                        ) {

                            baseStyleReady = true
                        }

                        map.uiSettings.isLogoEnabled = false
                        map.uiSettings.isAttributionEnabled = false
                    }
                }
            },

            update = {}
        )

        Text(
            text = "Imágenes satelitales © Esri",
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
            color = Color.White,
            fontSize = 11.sp
        )

        FloatingActionButton(
            onClick = {
                showLayersPanel = true
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary
        ) {
            Text(
                text = "☷",
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = 24.sp
            )
        }

        if (showLayersPanel) {
            MapLayersSheet(
                sheetState = sheetState,
                showRgbLayer = showRgbLayer,
                onRgbChange = {
                    showRgbLayer = it
                },
                showNdviLayer = showNdviLayer,
                onNdviChange = {
                    showNdviLayer = it
                },
                showOptimal = showOptimal,
                onOptimalChange = { showOptimal = it },
                showModerate = showModerate,
                onModerateChange = { showModerate = it },
                showLow = showLow,
                onLowChange = { showLow = it },
                // Cantidades obtenidas desde FastAPI
                optimalCount = ndviSummary?.distribution?.optimal?.count?.toString()
                    ?: if (isLoadingNdviSummary) "..." else "--",

                moderateCount = ndviSummary?.distribution?.moderate?.count?.toString()
                    ?: if (isLoadingNdviSummary) "..." else "--",

                lowCount = ndviSummary?.distribution?.low?.count?.toString()
                    ?: if (isLoadingNdviSummary) "..." else "--",
                onResetFilters = {
                    showOptimal = true
                    showModerate = true
                    showLow = true
                },
                onDismiss = {
                    showLayersPanel = false
                }
            )
        }
        selectedTree?.let { tree ->

            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 8.dp
                )
            ) {

                Column(
                    modifier = Modifier.padding(16.dp)
                ) {

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Árbol #${tree.treeId}",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f)
                        )

                        TextButton(
                            onClick = {
                                selectedTree = null
                                mapLibreMap?.let { map ->
                                    highlightSelectedTree(map, null)
                                }
                            }
                        ) {
                            Text("Cerrar")
                        }
                    }

                    Text(
                        text = "NDVI promedio",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = "%.3f".format(tree.avgNdvi),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = "Estado: ${tree.ndviState}",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}

/**
 * Agrega el raster RGB COG como una capa sobre ArcGIS.
 */
private fun addCogRasterLayer(
    map: MapLibreMap,
    tileData: TileJsonResponse,
    titilerBaseUrl: String
) {

    val style = map.style

    if (style == null) {
        throw IllegalStateException("El estilo del mapa no está disponible")
    }

    if (tileData.tiles.isEmpty()) {
        throw IllegalStateException("El TileJSON no contiene URLs de tiles")
    }

    // Reemplazar localhost por la IP accesible desde el celular.
    // No reconstruir las URLs con java.net.URI porque puede
    // modificar los caracteres {z}, {x}, {y}.
    val publicBase = titilerBaseUrl.trimEnd('/')

    val publicTileUrls = tileData.tiles.map { tileUrl ->
        tileUrl
            .replace("http://localhost:8001", publicBase)
            .replace("http://127.0.0.1:8001", publicBase)
            .replace("http://titiler:8000", publicBase)
    }

    // Construir TileSet usando la versión recibida del TileJSON.
    val tileSet = TileSet(
        tileData.tileJson ?: "3.0.0",
        *publicTileUrls.toTypedArray()
    )

    tileSet.setMinZoom(0f)

    tileData.maxZoom?.let {
        tileSet.setMaxZoom(it.toFloat())
    }

    // Crear fuente raster.
    val rasterSource = RasterSource(
        "cog-rgb-source",
        tileSet,
        512
    )

    if (style.getSource("cog-rgb-source") == null) {
        style.addSource(rasterSource)
    }

    // Crear capa raster encima de la imagen satelital.
    if (style.getLayer("cog-rgb-layer") == null) {

        val rasterLayer = RasterLayer(
            "cog-rgb-layer",
            "cog-rgb-source"
        ).withProperties(
            PropertyFactory.rasterOpacity(1f)
        )

        style.addLayer(rasterLayer)

    }
}

private fun moveCameraToMosaic(
    map: MapLibreMap,
    tileData: TileJsonResponse
) {
    val bounds = tileData.bounds

    if (bounds == null || bounds.size != 4) {
        Log.e(TAG, "No hay bounds válidos en el TileJSON")
        return
    }

    val mosaicBounds = LatLngBounds.Builder()
        .include(
            LatLng(
                bounds[1], // Sur
                bounds[0]  // Oeste
            )
        )
        .include(
            LatLng(
                bounds[3], // Norte
                bounds[2]  // Este
            )
        )
        .build()

    // Ajustar la cámara para mostrar todo el mosaico.
    map.animateCamera(
        CameraUpdateFactory.newLatLngBounds(
            mosaicBounds,
            80
        ),
        1000
    )

}

private fun addTreesNdviLayer(
    map: MapLibreMap,
    storageId: String
) {
    val style = map.style
        ?: throw IllegalStateException("Estilo no disponible")

    // Obtener la URL desde el flavor activo
    val geoJsonUrl =
        "${BuildConfig.API_BASE_URL}v1/maps/$storageId/trees/ndvi"

    // Fuente GeoJSON remota
    if (style.getSource("trees-ndvi-source") == null) {
        val source = GeoJsonSource(
            "trees-ndvi-source",
            URI(geoJsonUrl)
        )

        style.addSource(source)
    }

    // Colorear cada polígono según avg_ndvi
    if (style.getLayer("trees-ndvi-layer") == null) {

        val ndviColor = Expression.interpolate(
            Expression.linear(),
            Expression.toNumber(Expression.get("avg_ndvi")),

            Expression.stop(0.00, Expression.color(android.graphics.Color.parseColor("#D7191C"))),
            Expression.stop(0.30, Expression.color(android.graphics.Color.parseColor("#FF8500"))),
            Expression.stop(0.55, Expression.color(android.graphics.Color.parseColor("#F4D000"))),
            Expression.stop(0.75, Expression.color(android.graphics.Color.parseColor("#A8C900"))),
            Expression.stop(0.85, Expression.color(android.graphics.Color.parseColor("#43A500"))),
            Expression.stop(1.00, Expression.color(android.graphics.Color.parseColor("#145A00")))
        )

        val treesLayer = FillLayer(
            "trees-ndvi-layer",
            "trees-ndvi-source"
        ).withProperties(
            PropertyFactory.fillColor(ndviColor),
            PropertyFactory.fillOpacity(0.75f),
            PropertyFactory.fillOutlineColor(android.graphics.Color.DKGRAY)
        )

        style.addLayer(treesLayer)

    }
}

private fun highlightSelectedTree(
    map: MapLibreMap,
    treeId: String?
) {
    val style = map.style ?: return

    style.removeLayer("selected-tree-layer")

    if (treeId == null) return

    val filterValue: Any = treeId.toLongOrNull() ?: treeId

    val selectedLayer = LineLayer(
        "selected-tree-layer",
        "trees-ndvi-source"
    ).withProperties(
        PropertyFactory.lineColor(android.graphics.Color.WHITE),
        PropertyFactory.lineWidth(3.5f),
        PropertyFactory.lineOpacity(1f)
    ).withFilter(
        Expression.eq(
            Expression.get("tree_id"),
            Expression.literal(filterValue)
        )
    )

    style.addLayer(selectedLayer)
}
