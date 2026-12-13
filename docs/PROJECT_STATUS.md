# LaserPlan — PROJECT STATUS

## Estado actual
Reconstrucción desde cero. Estructura Android inicial configurada.
Tres commits iniciales publicados en main; último commit: 8c27f65.
Todavía no existe una compilación oficial verificada.

## Entorno comprobado
- Andronix Debian 13 ARM64.
- Temurin JDK 17.0.21.
- Gradle global 9.5.0.
- Android SDK: /home/oel/Android/Sdk.
- Plataforma Android 37.0 instalada en platforms/android-37.0.
- Build Tools 36.0.0 y 37.0.0 instaladas.
- Git y GitHub CLI disponibles.
- Repositorio remoto oeljulio/LaserPlan privado.
- Rama principal remota: main.

## Decisiones
- Aplicación 100 % offline.
- Kotlin, Jetpack Compose y Material 3.
- Clean Architecture y MVVM.
- app: interfaz e integración Android.
- geometry: motor geométrico Kotlin/JVM independiente.
- Unidad geométrica interna: milímetros.
- Modelo geométrico único para 2D y futuro 3D.
- BLE desacoplado del motor geométrico.
- minSdk 26, compileSdk 37, targetSdk 36 inicialmente.
- applicationId: com.personal.laserplan.

## Versiones configuradas
- AGP 9.4.1.
- compileSdk Android 17 API 37.2, pendiente de validación CI.
- Gradle Wrapper 9.6.0.
- Kotlin 2.5.0.
- Compose Compiler Plugin 2.5.0.
- Compose BOM 2026.12.00.
- Activity Compose 1.13.0.
- JDK 17.

Compatibilidad de AGP, Gradle y Kotlin contrastada con
documentación oficial. La compilación del proyecto aún está pendiente.

## Implementado
- Directorio local nuevo.
- Repositorio Git local inicializado en main.
- Primer commit local: 1283c95 (Initial LaserPlan Android project foundation).
- 17 archivos incluidos en el primer commit.
- Diagnóstico del entorno.
- Configuración Gradle raíz.
- Catálogo de versiones.
- Módulo Android app.
- Módulo Kotlin/JVM geometry.
- Dependencia app -> geometry.
- Actividad inicial con Jetpack Compose.
- AndroidManifest.xml y strings.xml.
- Gradle Wrapper 9.6.0 generado y copiado.
- Workflow android-ci.yml configurado para GitHub Actions.
- Acciones CI fijadas a checkout v7.0.1, setup-java v6, setup-android v4.0.4, setup-gradle v6 y upload-artifact v7.0.2.
- Workflow actualizado para instalar Android SDK 37.2, requerido por las dependencias Compose actuales; se elimina el workaround anterior de android-37.0.
- SHA-256 de gradle-wrapper.jar comprobado.
- SHA-256 de distribución Gradle configurado en el Wrapper.
- .gitignore.

## Verificado
- Los dos archivos XML parsean correctamente.
- El SHA-256 del Wrapper JAR coincide con el valor de referencia.
- El Wrapper apunta a Gradle 9.6.0.
- El workflow referencia el paquete Android 37.0 instalado localmente.
- Revisión manual del workflow y comprobación de espacios completadas.
- Workflow validado con actionlint 1.7.12, sin errores y código de salida 0.
- Tras añadir la normalización del SDK Android 37.0, actionlint volvió a finalizar con código 0.
- git diff --check del cambio actual finalizó con código 0.
- SHA-256 del archivo actionlint descargado verificado.
- La dependencia app -> geometry está declarada.
- AGP 9.4.1 requiere Gradle 9.6.0 como mínimo.
- Kotlin 2.5.0 es compatible con AGP 9.4.1 y Gradle 9.6.0.
- Primer commit local verificado: 1283c95.
- Los cambios actuales de API 37.2 todavía no se han publicado en el repositorio remoto.
- No se ha generado ningún APK.

## Incidencias y correcciones en curso
- Primera ejecución CI del proyecto nuevo: fallo en :app:checkDebugAarMetadata.
- Evidencia: seis dependencias Compose 1.13.1 requieren compileSdk API 37.1 o superior; CI compilaba con API 37.0.
- Corrección aplicada localmente: compileSdk API 37.2 y workflow actualizado.
- actionlint y git diff --check finalizaron correctamente tras el cambio.
- Pendiente: commit, ejecución CI y verificación de compilación, pruebas y APK.

## Pendiente
1. Corregir cualquier incompatibilidad detectada en la siguiente ejecución CI.
2. Implementar primitivas geométricas y pruebas.
3. Desarrollar editor 2D.
4. Incorporar persistencia local.
5. Integrar medición BLE.
6. Desarrollar exportación PDF y futuro 3D.

## Evidencia CI
- Ejecución inicial: 49105244216.
- Resultado: failure.
- Causa confirmada: seis dependencias Compose 1.13.1 requieren compileSdk API 37.1 o superior.
- La corrección API 37.2 está pendiente de una nueva ejecución CI.
- No existe todavía un APK válido de esta reconstrucción.
