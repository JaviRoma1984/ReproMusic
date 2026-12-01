plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.repromusic.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.repromusic.app"
        // Android 10: MediaStore ya da la carpeta (RELATIVE_PATH) y las miniaturas de caratula (loadThumbnail).
        minSdk = 29
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0"

        // Nombre bajo el icono. La copia de pruebas lo cambia (ver buildTypes.debug).
        manifestPlaceholders["appLabel"] = "ReproMusic"
    }

    buildTypes {
        debug {
            isDebuggable = true
            // Para probar en el movil una copia aparte, con sus propios datos, sin tocar
            // la app real: gradlew assembleDebug -PidSuffix=.pruebas
            val suffix = (project.findProperty("idSuffix") as String?).orEmpty()
            applicationIdSuffix = suffix
            if (suffix.isNotEmpty()) manifestPlaceholders["appLabel"] = "ReproMusic PRUEBAS"
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            // Uso personal: se firma con la clave de depuracion para poder
            // instalar el release por cable sin montar un keystore propio.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlinOptions {
        jvmTarget = "21"
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-guava:1.9.0")
    implementation("com.google.guava:guava:33.4.8-android")

    // Reproductor: ExoPlayer + sesion multimedia (notificacion, boton de auriculares,
    // Bluetooth del coche y Android Auto salen de MediaLibraryService).
    val media3 = "1.8.0"
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-session:$media3")
    implementation("androidx.media3:media3-datasource:$media3")

    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
}
