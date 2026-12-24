<div align="center">

# 🥑 App_Mobile Android (Kotlin)

**Diagnóstico inteligente de hojas de palta Hass y monitoreo de estaciones agrometeorológicas**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.3-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024)-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)
[![LiteRT](https://img.shields.io/badge/IA-LiteRT%20on--device-FF6F00?logo=tensorflow&logoColor=white)](https://ai.google.dev/edge/litert)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

Desarrollado por el **equipo de [INICTEL-UNI](https://github.com/pdsiia-inictel-uni)**

</div>

---

## ✨ Funcionalidades

- 📷 **Diagnóstico de hojas**: toma una foto (o elígela de la galería) y un modelo de IA
  **en el teléfono, sin internet** resalta la hoja y detecta daños por arañita roja,
  mosca blanca o queresas, con recomendaciones de manejo.
- 🗂️ **Historial** de diagnósticos guardado en el teléfono.
- 📡 **Estaciones**: estado en línea, batería, mapa satelital, lecturas de 6 sensores
  (aire, suelo, pH, presión) y gráficos históricos.
- 🤖 **Asistente IA**: pregunta en lenguaje natural por los datos de una estación.
- 👤 **Cuenta**: registro, verificación por correo, recuperación de contraseña y acceso
  sin conexión tras el primer ingreso.

Backend: [appalta2-backend](https://github.com/pdsiia-inictel-uni/appalta2-backend).

## 🧱 Tecnologías

Kotlin · Jetpack Compose (Material 3) · Navigation · Retrofit + OkHttp · CameraX ·
LiteRT · SQLite · MapLibre · Vico (gráficos) · bcrypt

## 🚀 Inicio rápido

Requisitos: Android Studio (JDK 17–21) y el backend corriendo
([guía](https://github.com/pdsiia-inictel-uni/appalta2-backend#-inicio-rápido)).

```bash
git clone https://github.com/pdsiia-inictel-uni/appalta2.git
cd appalta2
cp .env.example .env        # API_BASE_URL del backend local
```

1. Copia el modelo `leaf_mt_damage_classifier.tflite` en `app/src/main/assets/`.
2. Abre el proyecto en Android Studio y elige la variante **localDebug**
   (*Build Variants*) y ejecuta **app**.

| Dónde corre la app | `API_BASE_URL` en `.env` |
|---|---|
| Emulador | `http://10.0.2.2:8000/api/` |
| Teléfono físico | `http://<IP-de-tu-PC>:8000/api/` |

## ⚙️ Configuración

| Archivo | Uso |
|---|---|
| `.env.example` | Plantilla documentada (en git) |
| `.env` | Variante **local** (backend de tu PC; en *debug* permite HTTP) |
| `.env.production` | Variante **production** (solo HTTPS) y firma del *release* |

La variante **development** apunta al servidor de INICTEL-UNI y no lee archivos `.env`.

## 📦 Versión de producción

```bash
cp .env.example .env.production   # URL https:// y datos del keystore (RELEASE_*)
./gradlew bundleProductionRelease     # AAB para Play Store
./gradlew assembleProductionRelease   # APK firmado
```

Detalles y checklist: [DEPLOY.md del backend](https://github.com/pdsiia-inictel-uni/appalta2-backend/blob/main/DEPLOY.md#11-publicar-la-app-android).

## 📁 Estructura

```
app/src/main/java/pe/inicteluni/appalta2/
├── MainActivity.kt   # navegación y creación de ViewModels
├── data/             # repositorios (auth, estaciones, chat) y SQLite local
├── network/          # Retrofit: API REST y asistente (streaming)
├── ml/               # LeafMTDamageClassifier (modelo LiteRT)
├── ui/screens/       # pantallas Compose
├── ui/viewmodels/    # estado de cada pantalla
└── utils/            # PasswordHasher (bcrypt), fechas
```

## 🧪 Tests

```bash
./gradlew testLocalDebugUnitTest
```

## 👥 Equipo

Desarrollado por el **equipo de [INICTEL-UNI](https://github.com/pdsiia-inictel-uni)** — Instituto
Nacional de Investigación y Capacitación de Telecomunicaciones, Universidad Nacional de Ingeniería.

## 📄 Licencia

Distribuido bajo la licencia [MIT](LICENSE).
