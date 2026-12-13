# LaserPlan — PROJECT STATUS

## Estado actual
Reconstrucción desde cero. Estructura Android inicial configurada.
Dos commits locales creados: 1283c95 (base inicial) y ff141e7 (documentación).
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
- Instalación CI del paquete platforms;android-37.0 alineada con el SDK local.
- Paso CI para normalizar android-37.0 como android-37 mediante enlace simbólico, validando android.jar.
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
- Árbol de trabajo limpio, sin cambios pendientes.
- No se ha modificado el repositorio remoto.
- No se ha generado ningún APK.

## Pendiente
1. Sincronizar el proyecto nuevo con GitHub cuando se autorice.
2. Ejecutar primera compilación oficial en CI.
3. Corregir cualquier incompatibilidad detectada por CI.
4. Implementar primitivas geométricas y pruebas.
5. Desarrollar editor 2D.
6. Incorporar persistencia local.
7. Integrar medición BLE.
8. Desarrollar exportación PDF y futuro 3D.

## Evidencia CI
Todavía no existe ninguna ejecución de GitHub Actions
correspondiente a esta reconstrucción.
