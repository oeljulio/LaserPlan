# Local Build Optimization — LaserPlan (Andronix Debian)

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

**Estado:** documentación de auditoría y medición local; no es implementación ni autorización de fase. No sustituye la CI oficial de GitHub Actions.

## 1. Entorno, versiones y recursos

| Ítem | Valor |
|---|---|
| Sistema | Debian dentro de Andronix (proot), `Linux localhost 6.12.0-andronix #1 SMP PREEMPT aarch64` |
| Arquitectura | `aarch64` (Linux ARM64) |
| CPUs | 8 |
| Memoria RAM | 7,3 GiB total (≈2,1–2,5 GiB disponibles) |
| Swap | 7,3 GiB (≈5,3 GiB usado) |
| Almacenamiento disponible | 163 GiB en `/dev/block/dm-25` |
| JDK | Temurin 17.0.21 (`JAVA_HOME=/home/oel/tools/java/temurin-17`) |
| Gradle Wrapper | 9.6.0 |
| Android Gradle Plugin | 9.4.1 |
| Kotlin Gradle Plugin | 2.5.0 |
| Compose Compiler Plugin | 2.5.0 |
| Compose BOM | 2026.12.00 |
| compileSdk | 37.2 (API 37.2) |
| minSdk / targetSdk | 26 / 36 |
| Módulos | `:app`, `:geometry` (Kotlin/JVM puro, sin Android en `:geometry`) |
| ADB | `/usr/bin/adb` disponible; `adb devices -l` sin dispositivos conectados |

## 2. Configuración de Gradle: anterior y actual

### Antes (`gradle.properties`)
```
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
org.gradle.caching=true
org.gradle.parallel=true
android.useAndroidX=true
kotlin.code.style=official
```

### Actual (`gradle.properties`)
```
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
org.gradle.caching=true
org.gradle.parallel=true
org.gradle.configuration-cache=true
android.useAndroidX=true
kotlin.code.style=official
```

- Único cambio: `org.gradle.configuration-cache=true`.
- `org.gradle.daemon=true` y `org.gradle.daemon.idletimeout=0` se mantienen en `~/.gradle/gradle.properties` (fuera del repositorio); el daemon permanece en reposo (~485 MiB).
- No se modificaron `build.gradle.kts`, wrapper, dependencias ni módulos.
- No se añadieron dependencias ni módulos.

## 3. Configuration Cache

### Activación
Añadida la propiedad `org.gradle.configuration-cache=true` en `gradle.properties`.

### Comprobación
- Primera ejecución con `--configuration-cache`: imprime `Configuration cache entry stored.` (≈46,9 s en ejecución completa de las 4 tareas, almacenando la entrada).
- Ejecuciones consecutivas: imprime `Reusing configuration cache.` / `Configuration cache entry reused.` (~5,7–6,4 s en ejecución completa con tareas `UP-TO-DATE`).
- `./gradlew --status`: daemon `IDLE 9.6.0` entre ejecuciones.
- Tamaño de `.gradle/configuration-cache`: 2,8 MiB (2 archivos).
- Se verificó que no emite problemas de configuración cache con AGP 9.4.1 / Kotlin 2.5.0 / Gradle 9.6.0.

### Alcance y límites observados
- Configuration Cache reduce el **coste de configuración** de la build; no acelera por sí solo la compilación de Kotlin ni las tareas de prueba.
- Cuando el daemon se reinicia (comportamiento observado del entorno OpenCode entre invocaciones), se paga de nuevo el coste de almacenar la entrada (~40–47 s en ejecución completa).
- En repeticiones con tareas `UP-TO-DATE`, no hubo resultados `FROM-CACHE` del Build Cache: las salidas ya existían localmente.

## 4. Build Cache

- `org.gradle.caching=true` ya estaba activo.
- Build Cache local: `~/.gradle/caches/build-cache-1`, **104 MiB y 284 entradas observadas**.
- En las mediciones locales no se observaron aciertos `FROM-CACHE` porque todas las salidas estaban `UP-TO-DATE`.
- No se borraron cachés ni se ejecutó `clean`.

## 5. Gradle Daemon

- Un daemon de Gradle 9.6.0 persiste en reposo entre invocaciones (estado `IDLE`).
- `org.gradle.daemon.idletimeout=0`: no expira automáticamente (~485 MiB en reposo).
- Se observó que el entorno OpenCode puede detener el daemon entre invocaciones, lo que genera outliers de 20–47 s por reinicio; esos tiempos no son comparaciones controladas.

## 6. Mediciones antes/después

Tiempos medidos con `date +%s%N` alrededor de `./gradlew ... --console=plain`. Todas las tareas ya estaban `UP-TO-DATE` en las repeticiones (salidas preexistentes); no hubo recompilación de Kotlin innecesaria.

| Comando | Antes: 1.ª ejecución | Antes: consecutiva | Después: 1.ª con CC (almacena) | Después: consecutiva (reutiliza CC) |
|---|---:|---:|---:|---:|
| `:geometry:test` | 30,41 s* | 4,49 s | 29,47 s | **3,44 s** |
| `:app:testDebugUnitTest` | 12,32 s | 6,55 s | 13,12 s | **5,01 s** |
| `:app:lintDebug` | 8,01 s | 34,96 s** | 9,94 s | **4,96 s** |
| `:app:assembleDebug` | 8,14 s | 33,44 s** | 8,25 s | **5,26 s** |
| Ejecución completa (4 tareas) | 8,93 s | 36,36 s** | 46,90 s | **5,67–6,40 s** |
| Verificación diaria (sin APK: geometry + app test + lint) | — | — | 38,54 s | **6,04 s** |

\* Primera invocación con arranque de daemon.\
\** Outliers por reinicios externos del daemon observados en el entorno; no son comparaciones controladas.

### Comparación controlada final (mismas condiciones, todo UP-TO-DATE, daemon activo)
| Configuración | 1.ª | 2.ª consecutiva |
|---|---:|---:|
| Sin Configuration Cache (`--no-configuration-cache`) | 38,13 s | 9,38 s |
| Con Configuration Cache | 7,22 s (reutiliza) | 23,87 s (reinicio externo de daemon) |

Con el daemon activo, Configuration Cache reduce el coste fijo por invocación en torno al **30–40 %** (ejecución completa de ~9 s a ~5,7–6,4 s).

Las mediciones de tiempos proceden de la sesión de trabajo del 2026-12-24 y no se repitieron en la revisión documental posterior.

## 7. UP-TO-DATE vs FROM-CACHE

- `UP-TO-DATE`: la tarea no necesita reejecutarse porque sus entradas y salidas están presentes y sin cambios en esta misma máquina. Es la norma en repeticiones locales sin modificaciones.
- `FROM-CACHE`: la tarea se restaura desde el Build Cache local (resultados de una ejecución previa en otra máquina o tras borrar salidas). No se observó en repeticiones locales porque todo ya estaba `UP-TO-DATE`.
- Ejecución completa final con `--rerun`: 75 tareas → 63 `UP-TO-DATE`, 7 `NO-SOURCE`, 2 `SKIPPED`, **3 ejecutadas realmente** (`:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`); `:app:assembleDebug` permaneció `UP-TO-DATE`.

## 8. Comandos diarios recomendados

```bash
# Iteración rápida (sin empaquetar APK)
./gradlew :geometry:test :app:testDebugUnitTest :app:lintDebug

# Generar APK Debug cuando se necesite instalar o probar
./gradlew :app:assembleDebug

# Verificación completa previa a publicar/documentar
./gradlew :geometry:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

- Ejecutar varias tareas en una sola invocación para compartir configuración y daemon.
- Usar `--rerun` solo para verificar que una tarea se ejecuta realmente; no para recompilación rutinaria.
- No ejecutar `:app:assembleDebug` en cada iteración si no se necesita la APK.

## 9. Limitaciones y comportamiento observado

- **No afirmar que Configuration Cache acelera la compilación de Kotlin:** reduce el coste de configuración; las tareas de compilación y prueba siguen ejecutándose según sus entradas.
- Lint Debug informa 0 errores y 15 advertencias (`lint-results-debug.txt`).
- El estado del kernel BIM-3 está en `BIM_3_P2_WALL_KERNEL.md`; las cantidades BIM siguen deshabilitadas.
- Las ejecuciones locales no constituyen evidencia oficial de CI.
- GitHub Actions está operativo (repositorio público) y es la verificación oficial.
- Robolectric 4.12 en Linux aarch64 requiere `@ConscryptMode(ConscryptMode.Mode.OFF)` en pruebas que inicializan el entorno Android (aplicado en `BimEditorViewModelTest`, igual que el resto de pruebas Robolectric del proyecto).

## 10. Resultados locales históricos del 2026-12-24 (no CI oficial)

| Verificación | Resultado |
|---|---|
| `:geometry:test` | 614/614 (64 suites, 0 fallos, 0 errores, 0 omitidas) |
| `:app:testDebugUnitTest` | 446/446 (62 suites, 0 fallos, 0 errores, 0 omitidas) |
| `:app:lintDebug` | 0 errores, 15 advertencias |
| `:app:assembleDebug` | Correcto; APK de 15.312.996 bytes, SHA-256 `4e5d18dec1f91f95d21202998e2375ac03a6f3a3e3b50e1d971f358f9b086f5e` |

El usuario confirmó que la APK instalada funciona correctamente (aceptación física básica; no valida el kernel BIM-3). Detalle en `docs/PROJECT_STATUS.md`.

Tras integrar la identidad topológica (mismo día): `:geometry:test` 625/625, `:app:testDebugUnitTest` 446/446 y lint sin errores en una sola invocación (5 min 6 s; 13 tareas ejecutadas, 29 `UP-TO-DATE`, Configuration Cache reutilizada). La APK anterior no incluye estos cambios.
