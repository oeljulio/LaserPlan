plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Firma Release futura: solo se activa cuando las cuatro variables de entorno
// (o propiedades de Gradle equivalentes) están definidas fuera del repositorio.
// Sin ellas, la variante release sigue generándose sin firmar; Debug no cambia.
// No se almacenan valores por defecto ni secretos en Git.
val releaseKeystorePath: String? = System.getenv("RELEASE_KEYSTORE_PATH")
    ?: project.findProperty("RELEASE_KEYSTORE_PATH")?.toString()
val releaseKeystorePassword: String? = System.getenv("RELEASE_KEYSTORE_PASSWORD")
    ?: project.findProperty("RELEASE_KEYSTORE_PASSWORD")?.toString()
val releaseKeyAlias: String? = System.getenv("RELEASE_KEY_ALIAS")
    ?: project.findProperty("RELEASE_KEY_ALIAS")?.toString()
val releaseKeyPassword: String? = System.getenv("RELEASE_KEY_PASSWORD")
    ?: project.findProperty("RELEASE_KEY_PASSWORD")?.toString()
val hasReleaseSigning = listOf(
    releaseKeystorePath,
    releaseKeystorePassword,
    releaseKeyAlias,
    releaseKeyPassword
).all { !it.isNullOrBlank() }

// Firma fija de las APK Debug de prueba: permite actualizar sin desinstalar.
// La clave llega desde un secreto de CI; sin ella se usa la firma Debug local.
val testKeystorePath: String? = System.getenv("LASERPLAN_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }

android {
    namespace = "com.personal.laserplan"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.personal.laserplan"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    buildFeatures {
        compose = true
    }

    signingConfigs {
        if (testKeystorePath != null) {
            // Contraseña y alias convencionales de Android Debug: lo secreto es el archivo.
            getByName("debug") {
                storeFile = file(testKeystorePath)
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseKeystorePath!!)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        // La APK de pruebas no es depurable: así Android optimiza el código y los
        // tiempos se parecen a los de uso real. No admite depurador.
        debug {
            isDebuggable = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    implementation(project(":geometry"))
    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    // Motor 3D (decisión D8).
    implementation(libs.filament.android)
    implementation(libs.filament.gltfio)

    debugImplementation(libs.compose.ui.tooling)

    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.junit)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
}

// El registro de CI muestra la causa completa de una prueba fallida, no solo la línea.
tasks.withType<Test>().configureEach {
    testLogging {
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
