import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// La versión sale de version.properties (p. ej. 0.1.0 → código 100).
val versionProps = Properties().apply { rootProject.file("version.properties").inputStream().use { load(it) } }
val appVersion: String = versionProps.getProperty("VERSION").trim()
val appCode: Int = appVersion.split(".").map { it.toInt() }.let { it[0] * 10000 + it[1] * 100 + it[2] }

// Firma: la llave llega por variables de entorno desde los secretos de GitHub.
val keystorePath: String? = System.getenv("KEYSTORE_FILE")

android {
    namespace = "io.github.invisibleting.denia"
    compileSdk = 34

    defaultConfig {
        applicationId = "io.github.invisibleting.denia"
        minSdk = 29
        targetSdk = 34
        versionCode = appCode
        versionName = appVersion
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEY_STORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (keystorePath != null) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }

    // Un APK por procesador (más ligero) y uno universal.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }

    // Las notas de novedades/ viajan dentro de la app («Novedades de esta versión»).
    sourceSets["main"].assets.srcDirs("src/main/assets", "../novedades")

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // El decodificador FFmpeg de Jellyfin usa APIs de Java modernas: se traen a Android 10 con «desugaring».
        isCoreLibraryDesugaringEnabled = true
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    // Media3 marca parte de su API como «inestable»; se usa a propósito (reproductor propio).
    lint { checkReleaseBuilds = false; abortOnError = false }
    packaging { resources { excludes += listOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/LICENSE*", "/META-INF/NOTICE*", "/META-INF/DEPENDENCIES", "/META-INF/versions/9/module-info.class") } }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.2")
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material:material-icons-extended")

    // Miniaturas e imágenes (GIF y WebP animados incluidos).
    implementation("io.coil-kt:coil-compose:2.7.0")
    // Visor: girar fotos y leer datos de la cámara / GPS (EXIF) e imprimir.
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("androidx.print:print:1.0.0")
    implementation("io.coil-kt:coil-gif:2.7.0")

    // Reproductor: Media3 lee MP4, MKV, AVI, WebM, TS, FLV… y FFmpeg (compilado por Jellyfin, se baja al compilar)
    // decodifica el audio que Android no trae: AC3, E-AC3, DTS, TrueHD, etc.
    implementation("androidx.media3:media3-exoplayer:1.3.1")
    implementation("androidx.media3:media3-ui:1.3.1")
    implementation("org.jellyfin.media3:media3-ffmpeg-decoder:1.3.1+2")

    // Explorador: abrir 7z, TAR, GZ, XZ y BZ2 (Commons Compress + XZ) y RAR (junrar). ZIP lo trae Java.
    implementation("org.apache.commons:commons-compress:1.26.2")
    implementation("org.tukaani:xz:1.9")
    implementation("com.github.junrar:junrar:7.5.5")
}
