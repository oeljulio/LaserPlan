# LaserPlan — Estrategia de APK Debug, firma futura y primera Release

> **Vigencia (2026-12-29).** Sigue sin haber Release. El «estado actual» de 2026-12-20 es histórico; ver `PROJECT_STATUS.md`.

> **Estado actual (2026-12-20):** `main` =
> `837e2470487fb304c014456cd284545fa37cedf6`, sincronizada con `origin/main`.
> La estrategia de APK Debug y preparación condicional de Release está
> implementada y publicada históricamente en el commit
> `91bc4f650fbac87f9ef27200af3a62d4de9f1975`, verificado en CI oficial run
> `49598362757` (`success`, `workflow_dispatch`, artefacto único
> `LaserPlan-debug` ID `16907798214`). Evidencia CI oficial vigente sobre
> `main`: run `50556242401` (`success`, job `155996178757`,
> `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug` y
> `:app:assembleDebug`), artefacto `LaserPlan-debug` ID `17337168252`, ZIP
> 13.954.446 bytes, SHA-256
> `c384e0eb87097a52f72c42aa16b1aae0563dbc875728a60d095cea06a3b59cf2`,
> expiración 2027-01-03. El keystore definitivo **no se ha generado** y no se
> ha configurado ningún secreto. Este documento separa hechos comprobados,
> cambios implementados y requisitos pendientes; no autoriza preparar ni
> publicar una Release. Las referencias a `raw-union-candidate` en el historial
> corresponden a la línea ya integrada en `main`.

## 1. Estrategia durante el desarrollo

- El único APK habitual de desarrollo es `LaserPlan-debug`.
- CI oficial (GitHub Actions, `.github/workflows/android-ci.yml`) ejecuta:
  - `:geometry:test`
  - `:app:testDebugUnitTest`
  - `:app:lintDebug`
  - `:app:assembleDebug`
- Se publica únicamente el artefacto `LaserPlan-debug`
  (`app/build/outputs/apk/debug/*.apk`) con retención de 14 días.
- No se ejecuta `lintRelease` ni `assembleRelease` en cada CI de desarrollo.
- No se crean tags, GitHub Releases ni publicaciones externas durante desarrollo.
- El repositorio GitHub permanece privado.
- Las pruebas y verificaciones de calidad que no dependen de compilar Release se
  conservan.

### Descarga e instalación para pruebas internas

1. Abrir **Actions** en el repositorio privado de GitHub y seleccionar la
   ejecución oficial de `main` (o de la rama de trabajo autorizada; el workflow
   admite `workflow_dispatch` para lanzarla manualmente).
2. Descargar el artefacto `LaserPlan-debug` desde la página de la ejecución.
3. Descomprimirlo y obtener el APK (por ejemplo `app-debug.apk`).
4. Instalarlo en un dispositivo Android de pruebas; si ya había una versión
   instalada con la misma firma Debug, actualizar con:
   `adb install -r app-debug.apk` (o habilitar instalación de aplicaciones de
   origen desconocido para instalarlo manualmente).
5. Este APK es solo para pruebas internas: no es distribuible ni sirve para
   validar la firma Release.

> El APK Debug usa la firma Debug de Android (independiente de la futura firma
> Release) y no debe publicarse ni considerarse un artefacto de distribución.

## 2. Firma Debug y separación respecto a Release

- **Debug:** utiliza la clave Debug de Android (`~/.android/debug.keystore`,
  alias `androiddebugkey` en un entorno local estándar; en CI cada entorno
  genera su propia firma Debug si no existe). Sirve exclusivamente para
  desarrollo y pruebas internas.
- **Release futura:** usará un almacén PKCS12 distinto, con alias y contraseñas
  propios, custodiado fuera de Git.
- Nunca se reutiliza la clave Debug para distribuir una Release.
- Cambiar la clave Release rompe la cadena de actualización de Android para el
  mismo `applicationId` (`com.personal.laserplan`); no debe cambiarse sin una
  estrategia formal de rotación/Play App Signing.

### Infraestructura Gradle preparada (sin keystore)

`app/build.gradle.kts` incorpora un bloque condicional de firma Release:

- Solo crea `signingConfigs["release"]` si están definidas **las cuatro**
  variables de entorno (o propiedades de Gradle equivalentes):
  - `RELEASE_KEYSTORE_PATH`: ruta al almacén PKCS12 fuera del repositorio.
  - `RELEASE_KEYSTORE_PASSWORD`
  - `RELEASE_KEY_ALIAS`
  - `RELEASE_KEY_PASSWORD`
- Si falta cualquiera, el bloque `release` se mantiene sin `signingConfig` y se
  genera sin firmar como hasta ahora; **Debug no se ve afectado**.
- No hay valores por defecto, contraseñas ni secretos ficticios en el código.
- `.gitignore` excluye `/keystore/`, `*.keystore`, `*.jks`, `*.p12` y
  `keystore.properties` para evitar commits accidentales.

## 3. Firma definitiva (preparación, sin generar todavía)

Datos recomendados para cuando se autorice la generación:

| Aspecto | Recomendación |
|---|---|
| Formato de almacén | PKCS12 (`.p12`/`.keystore`), estándar abierto y compatible con Android/Play App Signing; evitar JKS legado para claves nuevas |
| Algoritmo y tamaño | RSA 4096 bits recomendado (mínimo RSA 2048); alternativa EC `secp256r1`/`prime256v1` |
| Validez del certificado | Al menos 25 años (por encima del requisito de actualizaciones Android posterior a 2033); no debe caducar durante la vida útil de la app |
| `keyAlias` propuesto | `laserplan-release` |
| Custodia | Generar en máquina aislada/offline, fuera de CI y del repositorio; permisos restrictivos; copias **3-2-1**: 3 copias en 2 medios distintos, 1 fuera de sitio/offline |
| Contraseñas | Contraseñas fuertes y únicas, guardadas en gestor de contraseñas/almacén cifrado separado del keystore |
| Huella del certificado | Registrar SHA-256 del certificado tras generarlo en el expediente seguro de release (no es secreto, pero no hay que generarlo todavía) |

### GitHub Secrets (nombres previstos, sin configurar ahora)

Para una futura compilación Release en CI se prevén secretos de repositorio con
estos nombres (sin valores en Git ni en este documento):

- `RELEASE_KEYSTORE_BASE64` — almacén PKCS12 codificado en base64; el job de
  release lo descodificaría a un archivo temporal fuera del árbol de trabajo y
  pasaría su ruta en `RELEASE_KEYSTORE_PATH`.
- `RELEASE_KEYSTORE_PASSWORD`
- `RELEASE_KEY_ALIAS` (`laserplan-release`)
- `RELEASE_KEY_PASSWORD`

Los secretos se inyectarían solo en un job de release autorizado, con alcance de
job y sin imprimir valores en logs. Alternativamente, la firma puede ejecutarse
en un entorno local/offline autorizado usando las mismas variables de entorno.

### Pérdida de clave y compatibilidad de actualizaciones

- Sin Play App Signing: si se pierde el keystore/certificado de Release, no es
  posible publicar actualizaciones del mismo `applicationId`; los usuarios
  tendrían que desinstalar y reinstalar. Por eso las copias 3-2-1 son críticas.
- Con Play App Signing (si se decide publicar en Google Play): Google custodia
  la clave de firma de la app y la pérdida de la **upload key** puede
  recuperarse mediante soporte. Debe decidirse antes de la primera publicación.
- La actualización Android exige mismo `applicationId` y misma firma de
  certificado. No cambiar `applicationId` sin una decisión de producto y
  migración explícita.

## 4. Primera Release: requisitos pendientes

La primera Release se preparará cuando LaserPlan esté estable y solo se
publicará con **autorización expresa**. Checklist verificable:

1. [ ] Compilación Release activada con `isMinifyEnabled = true` y
   `isShrinkResources = true` (configuración ya conservada en
   `app/build.gradle.kts` y `app/proguard-rules.pro`).
2. [ ] **R8/JTS revalidado antes de la primera Release:** ejecutar
   `lintRelease` y `assembleRelease` en CI oficial y comprobar que JTS 1.20.0
   conserva las clases necesarias en DEX sin debilitar las reglas ProGuard
   acotadas; la compatibilidad definitiva con R8 debe verificarse de nuevo
   aunque la fase R8/release histórica se superara en el run `49548216101`.
3. [ ] Verificar en el APK Release firmado los 4 assets de licencias/avisos
   (`assets/third_party/THIRD_PARTY_NOTICES.txt`, `JTS-LICENSES.md`,
   `jts-core-1.20.0-LICENSE-EDL-1.0.txt`,
   `jts-core-1.20.0-LICENSE-EPL-2.0.txt`) y las clases JTS requeridas.
4. [ ] Revisión legal final de `docs/THIRD_PARTY_NOTICES.md` y de la licencia
   dual EDL-1.0/EPL-2.0 (selección EDL-1.0 declarada, sin dictamen jurídico).
   Verificar obligaciones de avisos en la distribución.
5. [ ] Generar el keystore definitivo fuera de CI según §3, con copias 3-2-1,
   y configurar los secretos fuera de Git solo si la Release se compilará en CI.
6. [ ] Actualizar `versionCode`/`versionName` desde `1`/`0.1.0` a los valores de
   la primera Release.
7. [ ] Verificar la firma del APK Release (certificado, alias y SHA-256),
   tamaño y contenido.
8. [ ] Ejecutar pruebas de aceptación completas y validación física en
   dispositivo Android real con el APK Release **firmado** (el APK release de CI
   histórico es unsigned y no satisface esta validación).
9. [ ] Revisar que no haya secretos, keystores ni credenciales en Git.
10. [ ] Obtener autorización expresa antes de crear tag, GitHub Release o
    publicar; no publicar en tiendas sin decisión y autorización adicionales.

## 5. R8, JTS y avisos: estado conservado

- La configuración Release y las reglas `app/proguard-rules.pro` permanecen
  intactas (reglas acotadas a paquetes/clases JTS usados, sin keep globales).
- El workflow de desarrollo ya no ejecuta verificaciones R8/release rutinarias;
  los requisitos quedan documentados para la primera Release.
- Hecho histórico verificado: en el run CI `49548216101` (commit `74d1a01`) se
  superaron `lintRelease`, `assembleRelease`/`minifyReleaseWithR8` y la
  verificación de 6 clases JTS y 4 assets en el APK release unsigned. Esa
  evidencia no sustituye la revalidación sobre el APK Release firmado final.

## 6. Estado de integración, CI y licencias

- **Integración funcional:** RAW_UNION y F3 están integrados en `main`
  (`837e247`) y F3 está cerrada (validación física de F3.2 reconocida por
  dirección el 2026-12-18). El cierre funcional de F3 y de las fases
  F0–F5.2.3/F6.0–F6.2 no equivale al cumplimiento de los requisitos de una
  futura Release descritos en §4. El contrato RAW_UNION no se ha alterado.
- **CI oficial vigente (`main`):** commit
  `837e2470487fb304c014456cd284545fa37cedf6`, run `50556242401` (`success`,
  job `155996178757` "Build, tests and APK"), con `:geometry:test`,
  `:app:testDebugUnitTest`, `:app:lintDebug` y `:app:assembleDebug`;
  artefacto `LaserPlan-debug` ID `17337168252`, ZIP 13.954.446 bytes, SHA-256
  `c384e0eb87097a52f72c42aa16b1aae0563dbc875728a60d095cea06a3b59cf2`,
  expiración 2027-01-03. Esta verificación no sustituye la validación física
  en dispositivo ni la validación de una Release firmada.
- **Evidencia histórica de CI:** el workflow reducido a Debug descrito en §1
  quedó verificado en el run oficial `49598362757` (`workflow_dispatch`,
  2026-12-15), conclusión `success`, sobre el commit
  `91bc4f650fbac87f9ef27200af3a62d4de9f1975`: `:geometry:test`,
  `:app:testDebugUnitTest`, `:app:lintDebug` y `:app:assembleDebug` correctos;
  artefacto único `LaserPlan-debug` ID `16907798214` (13.406.710 bytes en API;
  `app-debug.apk` 13.893.749 bytes, SHA-256
  `113aec2f814e8cf213f159cc554d3d6ec902733de2d9b379623114aeafff2c97`).
  Evidencia histórica previa: runs `49541895703` (debug/tests/lint) y
  `49548216101` (incluía R8/release), también `success`. No se ejecutó Gradle
  local.
- **Licencias:** textos EDL-1.0, EPL-2.0, `JTS-LICENSES.md` y
  `THIRD_PARTY_NOTICES.txt` presentes en `app/src/main/assets/third_party/` y
  en `docs/THIRD_PARTY_NOTICES.md`; la selección EDL-1.0 está declarada como
  opción de distribución, pero **la revisión legal final sigue pendiente** y no
  existe dictamen jurídico definitivo. Debe revisarse antes de distribución
  pública.
- **Firma y Release:** infraestructura Gradle condicional y `.gitignore`
  preparados; keystore definitivo no generado, secretos no configurados,
  revalidación R8/JTS y validación física de una futura APK Release firmada
  pendientes; no existe Release, tag ni publicación. Este trabajo no autoriza
  preparar ni publicar una Release.
