plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(libs.jts.core)
    testImplementation(libs.kotlin.test)
}

// Bim3AcceptanceTraceabilityTest lee estos archivos: deben invalidar la caché de la tarea.
tasks.test {
    inputs.files(
        rootProject.file("docs/BIM_GEOMETRY_ACCEPTANCE_MATRIX.md"),
        rootProject.file("app/src/test/java/com/personal/laserplan/bim/presentation/BimEditorViewModelTest.kt")
    ).withPathSensitivity(PathSensitivity.RELATIVE)
}

// Los tiempos de las pruebas de rendimiento deben verse en el registro de GitHub Actions.
tasks.withType<Test>().configureEach { testLogging.showStandardStreams = true }
