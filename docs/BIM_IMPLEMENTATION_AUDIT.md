# Auditoría general de implementación BIM

**Fecha:** 2026-12-22  
**Repositorio:** `oeljulio/LaserPlan` (privado)  
**Rama auditada:** `bim/first-wall-editor`  
**PR:** [#2 — feat(bim): primera rebanada funcional del editor BIM](https://github.com/oeljulio/LaserPlan/pull/2)  
**HEAD:** `03694820e551ee1deb61b1e4db5fff44c5390066`  
**Base:** `main` en `e8c86e2f0a7893ea6cc77ac489781dad8acbdba9`

## 1. Resultado ejecutivo

La rama ya contiene software ejecutable y no solo pruebas: una primera pantalla de
editor BIM, un modelo documental Kotlin/JVM, creación/selección/edición de muros,
cámara de planta y persistencia local nativa. La CI #133 compila, ejecuta las
tareas de pruebas y lint y genera el APK Debug para el HEAD auditado.

**Conclusión:** vertical slice inicial funcional y compilable; todavía no es una
plataforma BIM profesional completa ni demuestra conformidad geométrica general.
La mayor parte de las decisiones BIM aprobadas siguen en fase de diseño o sin
implementación.

## 2. Estado Git y verificación

- PR #2 abierto, no fusionado; `main` no se ha modificado por esta rama.
- 28 commits, 27 archivos cambiados en el PR al momento de la auditoría.
- CI #133: [run 51193037330](https://github.com/oeljulio/LaserPlan/actions/runs/51193037330),
  estado `completed / success`, HEAD exacto `03694820e551ee1deb61b1e4db5fff44c5390066`.
- Job único `Build, tests and APK`; todas las etapas finalizaron correctamente.
  Gradle informa `BUILD SUCCESSFUL in 3m 41s`.
- Tareas solicitadas y completadas: `:geometry:test`,
  `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`.
  El log no proporciona un total de tests fiable para consignar aquí.
- Artefacto [LaserPlan-debug](https://github.com/oeljulio/LaserPlan/actions/runs/51193037330/artifacts/17604822536):
  ID `17604822536`, 14.330.537 bytes, SHA-256
  `d961812254f5f29a8789824398a4c3419dc0d736ffa748920c3ee29951a6e05a`,
  expiración 2027-01-05T23:07:09Z.
- La evidencia confirma build Debug, pruebas configuradas, lint y publicación
  del artefacto. **No confirma instalación/uso físico de este APK**, build
  Release minificado, rendimiento en dispositivo ni aceptación geométrica.
- No se han añadido módulos ni dependencias ni se han modificado archivos
  Gradle en esta rebanada.

## 3. Inventario funcional

| Área | Estado | Evidencia / límite |
|---|---|---|
| Documento BIM | **Parcial implementado** | `BimDocument` inmutable, revisiones, niveles, vértices y muros verticales. |
| Fuente única y planta | **Parcial alineado** | El contorno de muro se deriva del eje y espesor; no se persiste un segundo plano. Aún no existen otras vistas. |
| Topología compartida | **Parcial** | Se reutiliza un ID al tocar explícitamente el marcador de un vértice. No hay snapping geométrico, división de muros ni resolución automática de encuentros. |
| Edición de muros | **Implementado en alcance inicial** | Crear, seleccionar y editar longitud, espesor y altura; cambios producen nueva revisión. Longitud se rechaza si mover el extremo compartido alteraría otro elemento. |
| Cámara 2D | **Implementada en alcance inicial** | Pan, zoom, zoom anclado, rejilla adaptativa, ajustar encuadre y restablecer; estado separado del documento. |
| Persistencia nativa | **Parcial implementada** | `laserplan-bim` schema 1, JSON estricto, hash SHA-256, revisión/niveles/vértices/muros, guardado serializado y atómico, backup y recuperación. |
| Recuperación | **Parcial** | Recupera backup válido y el store rechaza sobrescribir cuando todas las copias existentes están dañadas. No hay flujo guiado de recuperación/reset ni biblioteca de documentos. |
| Pruebas UI | **Parcial** | Robolectric/Compose comprueba entrada, creación y aplicación de propiedades; no equivale a prueba física en Android. |
| Editor heredado | **Transición en curso** | MainActivity abre BIM; código legacy sigue en source set principal y el harness heredado usa actividad de debug. No se ha eliminado ni demostrado que esté excluido del APK Debug. |
| Release | **Pendiente** | No consta build Release minificado, R8, tamaño ni aceptación en dispositivo para este nuevo editor. |

## 4. Alineación con decisiones aprobadas

- **D1 — modelo espacial único:** dirección respetada por la primera rebanada:
  existe un documento BIM y la planta es derivada. El modelo actual solo
  representa XY más parámetros Z de muros; no es aún un modelo espacial 3D
  completo ni ofrece otras vistas editables.
- **D2 — congelar/absorber legado:** la entrada de la app ya es BIM y no se
  añaden funciones al editor anterior en esta rama. El código legacy permanece
  por el soporte de pruebas; su necesidad debe revisarse antes de retirarlo.
- **D3 — formato nativo:** existe un primer formato propio versionado con
  integridad y escritura atómica. No cierra D3: faltan biblioteca/identidad de
  documentos, datos paramétricos y relaciones, migraciones de esquema futuras,
  recuperación guiada e importación legacy independiente.
- **D4/D5/D6:** sin implementación BIM todavía: huecos y su posición vertical,
  extensión vertical de espacios y primitivas gráficas 2D separadas.
- **D7 — componentes paramétricos:** sin evaluador, definiciones, instancias ni
  reglas declarativas ejecutables.
- **D8 — Filament:** no integrado; correcto mantener la frontera
  `SpatialRenderer` pendiente hasta disponer de geometría derivada y contratos.
- **D9 — módulos/dependencias:** no se han añadido; se mantiene `:app` y
  `:geometry`.
- **D10 — sesión y vistas:** cámara desacoplada ya implementada; sesión
  documental, comandos comunes, ChangeSet, Undo/Redo, derivaciones por revisión
  y vistas 2D/3D editables siguen pendientes.
- **D11 — geometría constructiva:** todavía no hay kernel constructivo BIM
  general ni encuentros 3D por bandas Z. El documento actual no demuestra
  validez de sólidos ni conformidad del dominio geométrico completo.
- **BIM-0:** el contrato y corpus experimental siguen siendo una puerta previa
  para precisión, tolerancias, encuentros, procedencia y diagnósticos. La
  implementación inicial no debe introducir rejillas ni tolerancias geométricas
  no aprobadas.

## 5. Riesgos y observaciones técnicas

1. **Selección dependiente de escala:** `BimEditorViewModel.selectWallAt()`
   usa un umbral fijo en milímetros (`max(250, thickness/2 + 150)`). La
   facilidad de selección cambia con el zoom y la densidad de pantalla. Conviene
   trasladar el hit-test a coordenadas de pantalla o convertir una tolerancia
   de interacción dp a mm usando la cámara actual. No confundirla con tolerancia
   geométrica.
2. **Carga fallida y modo de edición:** si `BimDocumentStore.load()` falla,
   el ViewModel presenta un documento vacío y un mensaje que promete no
   sobrescribir archivos, pero no bloquea la edición. El store sí rechaza
   guardar cuando las copias existentes están dañadas; aun así, el usuario
   puede editar un estado temporal que no podrá persistir. Debe exponerse un
   estado de solo lectura y un flujo explícito de recuperación/reset.
3. **Cobertura de persistencia:** hay round-trip, corrupción, recuperación y
   protección frente a copias dañadas, pero faltan pruebas de fallos de
   escritura, concurrencia, cierre/recreación del ViewModel y recuperación
   observada desde la UI.
4. **Alcance geométrico:** no hay resolución de intersecciones, detección de
   duplicados/solapes ni división topológica. La conectividad solo aparece por
   identidad explícita del vértice. Es una limitación conocida del slice, no
   debe presentarse como topología constructiva completa.
5. **Modelo/documento:** un único `model.bim`; sin biblioteca, nombre/identidad
   de proyecto, guardar como, gestión de documentos ni migraciones de esquema.
6. **Legacy y release:** el código antiguo permanece en `app/src/main`; la
   actividad de pruebas heredadas está en debug, pero eso no excluye por sí solo
   el resto del código legacy del APK Debug. No se ha verificado R8/Release.
7. **Prueba física:** no hay constancia de instalación y validación del APK
   #133 en el dispositivo del usuario.

## 6. Funcionalidad todavía ausente

- Muros con encuentros L/T/cruz/oblicuos, cortes, uniones y edición topológica
  general.
- Huecos (puertas, ventanas, pasos), relaciones con muro anfitrión y validación
  vertical D4.
- Espacios/recintos y su extensión vertical D5.
- Losas, pilares, cubiertas y escaleras.
- Componentes paramétricos declarativos, versionado de definiciones y
  relaciones de anfitrión D7.
- Primitivas gráficas 2D independientes D6, cotas asociativas y anotaciones.
- Sección, alzado y vista 3D editables sobre el mismo modelo; geometría
  constructiva derivada y renderer Filament.
- Sesión documental, comandos/ChangeSet, Undo/Redo y coordinación transaccional
  completa D10.
- Biblioteca de proyectos/documentos, recuperación guiada e importación
  legacy explícita.
- Exportación PDF/DXF/SVG, medición BLE, historial y trazabilidad.

## 7. Prioridades recomendadas

1. **Endurecer la rebanada actual:** hit-test de selección en pantalla; modo
   seguro no editable tras fallo de carga; pruebas de persistencia/concurrencia
   y de recuperación desde la UI.
2. **Completar el contrato de documento/sesión:** identidad del documento,
   ciclo de guardado y comandos transaccionales sin duplicar la fuente de
   verdad; mantener la biblioteca como funcionalidad separada y justificable.
3. **Continuar geometría de muros:** operaciones topológicas y encuentros solo
   según contratos BIM-0 aprobados; no introducir tolerancias/rejillas
   arbitrarias ni modificar silenciosamente geometría.
4. **Implementar huecos y espacios:** D4/D5, relaciones anfitrión y validación
   vertical explícita.
5. **Extender elementos constructivos y primitivas:** losas/pilares/cubiertas/
   escaleras y dibujo 2D diferenciado conforme a D6/D11.
6. **Componentes declarativos:** D7 con evaluador cerrado y límites validados.
7. **Vistas y 3D:** sección/alzado y luego 3D editable sobre el modelo central;
   integrar Filament detrás de `SpatialRenderer` solo tras cumplir BIM-0/D8/D11.
8. **Release y dispositivo:** build minificado, compatibilidad Android,
   tamaño/memoria/rendimiento y aceptación física antes de cualquier release.

## 8. Decisiones y límites de esta auditoría

- No se ha fusionado PR #2 ni se ha modificado `main`.
- No se ha declarado cerrada ninguna fase BIM por el mero éxito de CI.
- No se han cambiado dependencias, módulos, Gradle ni configuración de modelos.
- Esta revisión es estática del contenido publicado y de la evidencia CI; no
  sustituye ejecución local adicional, revisión independiente Nemotron,
  pruebas físicas ni validación geométrica experimental del corpus.
