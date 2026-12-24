import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Variables de entorno en la raíz del proyecto (plantilla: .env.example):
//   .env             flavor local
//   .env.production  flavor production y firma del release
// Prioridad: variable del sistema (CI) > archivo > valor por defecto.
fun loadEnvFile(name: String) = Properties().apply {
    rootProject.file(name).takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

val localEnv = loadEnvFile(".env")
val productionEnv = loadEnvFile(".env.production")

fun Properties.value(name: String): String? =
    (System.getenv(name) ?: getProperty(name))?.trim()?.takeIf { it.isNotEmpty() && "REEMPLAZAR" !in it }

// URL con "/" final (Retrofit la exige); en producción solo HTTPS
fun Properties.url(name: String, default: String, requireHttps: Boolean = false): String {
    val url = value(name) ?: default
    require(url.endsWith("/")) { "$name debe terminar en \"/\": $url" }
    require(!requireHttps || url.startsWith("https://")) { "$name debe usar https://: $url" }
    return "\"$url\""
}

// Sin estas variables el release sale sin firmar.
val releaseKeystore = productionEnv.value("RELEASE_KEYSTORE_FILE")?.let { rootProject.file(it) }

android {
    namespace = "pe.inicteluni.appalta2"
    compileSdk = 36

    defaultConfig {
        applicationId = "pe.inicteluni.appalta2"
        minSdk = 24
        targetSdk = 35
        // Subir versionCode en cada publicación en Play Store
        versionCode = 1
        versionName = "1.0.0"

    }

    signingConfigs {
        if (releaseKeystore != null) {
            require(releaseKeystore.exists()) { "RELEASE_KEYSTORE_FILE no existe: $releaseKeystore" }
            create("release") {
                storeFile = releaseKeystore
                storePassword = productionEnv.value("RELEASE_KEYSTORE_PASSWORD")
                keyAlias = productionEnv.value("RELEASE_KEY_ALIAS")
                keyPassword = productionEnv.value("RELEASE_KEY_PASSWORD")
            }
        }
    }

    // Tres ambientes para la API.
    flavorDimensions += "environment"

    productFlavors {
        create("local") {
            dimension = "environment"

            buildConfigField(
                "String",
                "API_BASE_URL",
                localEnv.url("API_BASE_URL", "http://10.76.45.84:8000/api/")
            )


            buildConfigField(
                "String",
                "TITILER_BASE_URL",
                localEnv.url("TITILER_BASE_URL", "http://10.76.45.84:8001/")
            )

            applicationIdSuffix = ".local"
        }

        create("development") {
            dimension = "environment"

            buildConfigField(
                "String",
                "API_BASE_URL",
                "\"https://proyectos-didt.inictel-uni.edu.pe/api/palta/\""
            )

            buildConfigField(
                "String",
                "TITILER_BASE_URL",
                "\"https://proyectos-didt.inictel-uni.edu.pe/api/tiles/\""
            )

            applicationIdSuffix = ".dev"
        }

        create("production") {
            dimension = "environment"

            buildConfigField(
                "String",
                "API_BASE_URL",
                productionEnv.url("API_BASE_URL", "https://proyectos-didt.inictel-uni.edu.pe/api/palta/", requireHttps = true)
            )

            buildConfigField(
                "String",
                "TITILER_BASE_URL",
                productionEnv.url("TITILER_BASE_URL", "https://proyectos-didt.inictel-uni.edu.pe/api/tiles/", requireHttps = true)
            )
        }
    }

    buildTypes {
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            // R8 desactivado hasta probar en dispositivo las reglas de Gson/Retrofit/LiteRT
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        noCompress += listOf("tflite", "lite")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.viewmodel)
    implementation(libs.kotlinx.kotlinx.coroutines.core)
    implementation(libs.kotlinx.kotlinx.coroutines.android)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material3.adaptive)
    implementation(libs.androidx.navigation.navigation.compose)
    implementation(libs.io.coil.compose)
    implementation(libs.litert)
    implementation(libs.retrofit2.retrofit)
    implementation(libs.retrofit2.gson)
    implementation(libs.maplibre.android)
    implementation(libs.vico.compose)
    implementation(libs.bcrypt)
    implementation(libs.androidx.exifinterface)
    implementation(libs.play.services.location)
    testImplementation(libs.junit)
    // org.json real para tests JVM (en android.jar es un stub sin implementación)
    testImplementation("org.json:json:20240303")
}
