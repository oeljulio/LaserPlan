# LaserPlan — Especificación gráfica arquitectónica 2D

> Se escribió para el editor 2D retirado. Sus criterios gráficos no se han contrastado con la app actual.

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

> **Estado:** documento de **diseño técnico aprobado** (2026-12-20) tras la
> auditoría gráfica DeepSeek + Nemotron 3.5 Super VL, las observaciones P0/P1,
> las **decisiones arquitectónicas aprobadas D-B1/D-L1/D-H1/D-H2/D-E1/D-V1**
> (§6.0) y las **decisiones técnicas aprobadas T1–T7** (§8.10). **Etapa A
> cerrada en diseño** el 2026-12-20; posteriormente el usuario autorizó su
> implementación y **F6.5.1.1 está completada y cerrada**: publicada en `main`
> (`bc46f4ddca1ccc664cbf8cffe0941d816b510899`, commit documental de evidencias
> `cec2521`) el 2026-12-21, tras corregir la auditoría NO APTO (B-1 frontera
> visible recortada, I-1 relleno fallback, I-2 diálogo real de ventana y
> seguimientos) y cerrar la reauditoría con observaciones menores no
> bloqueantes; **CI oficial run `50859480057` `success`, job `156977188611`,
> APK `LaserPlan-debug` ID `17463114597` verificado y validación física del
> usuario confirmada**. Los contratos de §8 permanecen vigentes sin cambios de
> alcance; el commit documental `cec2521` no está probado por dicha ejecución
> CI. **F6.5.1.2 está completada y cerrada**: publicada en `main`
> (implementación `b7d75260e0bb8586e6f5c51a72dd5587cfdad497`, commit documental
> de auditoría `69ee2bf52af0a3dc8e4eacc56990e10447cfc655`) el 2026-12-21
> (puertas batientes configurables con `DoorConfig`, esquema v5; ver §9),
> auditada como **APTO** con observaciones menores no bloqueantes, verificada
> por CI oficial (run `50915316938`, job `157170151331`, APK `LaserPlan-debug`
> ID `17488655167`) y validada físicamente por el usuario (constancia registrada
> 2026-12-22). F6.5 no se declara cerrada; resto de F6.5 y F6.6–F6.12
> pendientes. Los cambios documentales previos se conservan.
> **Nomenclatura definitiva:** `F6.5.1.1` (primer corte de `F6.5.1`;
> `F6.5 → F6.5.1 → F6.5.1.1`) y `F6.5.1.2` (segundo corte de `F6.5.1`). Las
> menciones históricas a «F6.5.1» en otros documentos se refieren a esta misma
> línea; no se usa `F6.5.1.1.1`.
> **Base de partida histórica:** `main` en
> `91f179f9d02f73356d93b0ac45a10e5b587c2ecd` (F6.4 cerrada y validada
> físicamente por el usuario); estado verificado antes del commit documental
> v1.5: `main` en `9a5403426646cc51dc82183e49efc4f2831f7a1c` (BIM v1.4
> publicada), con F6.5.1.1 (`bc46f4d`/`cec2521`) y F6.5.1.2
> (`b7d7526`/`69ee2bf`) publicadas y cerradas.
> **Leyenda de estado:** `[HECHO]` comportamiento actual verificado en código;
> `[FUTURO]` contrato derivado/diseño para F6.5 o fases posteriores, no
> implementado; `[C]` convención arquitectónica consolidada (referencias en
> §7); `[LP]` propuesta propia de LaserPlan sujeta a revisión; `[DECISIÓN
> APROBADA D-xx]` acuerdo arquitectónico vigente de §6.0; `[DECISIÓN
> APROBADA]` contrato técnico aprobado de §8 (T1–T7), implementado, verificado
> en CI oficial (run `50859480057`) y validado físicamente por el usuario;
> `[HECHO F6.5.1.2]` implementación publicada en `main` (`b7d7526`, documental
> `69ee2bf`), CI oficial verde (run `50915316938`), auditada APTO con
> observaciones menores no bloqueantes y validada físicamente por el usuario
> (constancia 2026-12-22).
> LaserPlan no declara conformidad certificada con ninguna norma.

## 1. Objetivo y alcance

Definir la representación gráfica profesional de planos arquitectónicos 2D
para LaserPlan: paredes, puertas, ventanas, pilares, suelos, cubiertas, cotas,
textos, símbolos, jerarquía de líneas, colores/rellenos, selección, escala y
composición de planos. La especificación debe guiar F6.5.1.1 y las fases
gráficas posteriores (F6.6–F6.8, F6.10, F6.12) sin duplicar la fuente de verdad
ni anticipar implementación.

**Dentro del alcance del diseño:** criterios visuales y semánticos,
separación arquitectura/estilo/escala/exportación, contratos de datos
derivados y criterios de aceptación gráficos.

**Fuera de alcance de este trabajo:** implementación de render, cambios de
modelo o persistencia, nuevos parámetros de huecos (se definirán en F6.5),
preferencias de usuario, SNAP configurable, línea de ubicación de paredes,
tema oscuro, 3D, BIM, exportación real DXF/SVG/PDF (F6.12), nuevas
dependencias o módulos.

### 1.1 Situación actual comprobada `[HECHO]` (solo referencia)

- `:geometry` es Kotlin/JVM puro; `GeometryModel` es la fuente única en mm con
  niveles, capas (`LayerElement`: color ARGB, `lineWidthMm` con 0.25 mm por
  defecto, `visible`, `locked`, `printEnabled`) y materiales
  (`MaterialElement`: color ARGB y `MaterialPattern`). JTS 1.20.0 permanece
  encapsulado en el adaptador interno de `:geometry`.
- RAW_UNION (`WallJoinGeometry`) es derivado y regenerable: `outlines` con
  propietario único por pared, `boundaryLoops` con `wallIds`, diagnóstico y
  fallback determinista. El render pinta rellenos por propietario y perfila
  `boundaryLoops`; la selección de pared y `HitTester.hitWall` usan la región /
  `boundarySegmentsForWall` de RAW_UNION.
- Los huecos (`WallOpeningElement`: `DOOR`/`WINDOW`/`PASSAGE`, `offsetFromStartMm`,
  `widthMm`, `heightMm`, `referenceFace`, `placement`, capa, visibilidad,
  nivel y material) se dibujan actualmente como un trazo sobre el eje
  (`drawOpenings`) y **aún no interrumpen** el relleno ni la silueta derivada.
  RAW_UNION solo diagnostica cobertura de huella (`OPENING_NEAR_JOIN`),
  proximidad a uniones y fallback (`OpeningJoinPolicy` `DIAGNOSE`/`FAIL`).
  `EditorViewModel` usa `WallJoinCache()` con opciones por defecto
  (`DIAGNOSE`, `minimumOpeningClearanceMm = 0`).
- `PlanGeometry.isWithinWall` admite huecos que tocan los extremos de la pared
  (`offset >= 0` y `offset + width <= length + epsilon`). La validación actual
  no rechaza huecos solapados o contiguos entre sí en una misma pared.
- `WallOpeningElement` **no** tiene aún parámetros de bisagra, sentido de
  giro, número de hojas, tipología de ventana, marco, alféizar ni etiqueta.
  `referenceFace` existe; `FlipOpeningFaceUseCase` invierte solo
  `referenceFace`; `reverseWall` recalcula el offset, invierte `referenceFace`
  y conserva la posición física del hueco; `CadTransformPlan` invierte
  `referenceFace` en paredes reflejadas al aplicar simetría.
- `MaterialPattern` (NONE/SOLID/DIAGONAL_HATCH/CROSS_HATCH/DOTS) existe en el
  modelo y en el gestor de materiales, pero el render actual solo aplica color
  de material/capa; todavía no dibuja tramas.
- Cotas: lineales (`HORIZONTAL`/`VERTICAL`) y `ALIGNED` implementadas con
  render ISO verificado (línea fina, líneas auxiliares, trazos oblicuos, texto
  paralelo legible desde abajo, coma decimal, estados `ORPHANED`/`INVALID`);
  Angular/Radial/Diametral permanecen `PLANNED` (F6.10).
- Pilares, suelos, cubiertas y escaleras arquitectónicas están declarados
  `PLANNED` (F6.6–F6.9). Existen primitivas no topológicas independientes
  (`RectangleElement`, `CircleElement`, `SegmentElement`, `PointElement`) con
  relleno opcional `FillStyle`.
- `Viewport` gestiona solo la proyección a pantalla (`center`, `scalePxPerMm`,
  `widthPx`, `heightPx`; fórmula `screenPx = widthPx/2 + (world - center) *
  scalePxPerMm`, con Y invertida). El render Compose usa constantes de
  pantalla (px/sp) y un factor acotado derivado de `LayerElement.lineWidthMm`
  (`layerStrokeWidthFactor`); **no existe todavía** proyección a documento,
  escala de papel ni un resolutor de estilo con rol gráfico/token de papel.
- El orden de dibujo actual pinta el relleno de habitaciones antes que las
  paredes (`drawRooms` antes que `drawWalls`); un recorte de pared sin máscara
  de fondo dejaría ver ese relleno dentro del hueco.

## 2. Arquitectura: una fuente de verdad, cuatro responsabilidades separadas

```
GeometryModel + catálogos (niveles, capas, materiales)  ← única fuente persistente (mm)
        │
        ▼  derivación geométrica pura (:geometry, caché por revisión y nivel)
Vistas derivadas: RAW_UNION, recorte de huecos, contornos, resolución de
cotas, etiquetas, símbolos arquitectónicos en mm, futuros pilares/suelos/cubiertas
        │
        ▼  resolución de estilo pura (sin Compose/Android)
Estilo efectivo: rol gráfico, color, grosor de papel, tipo de línea,
relleno/trama, opacidad, política de impresión
        │
        ├─► proyección a pantalla (Viewport px/mm + escala UI) ─► Compose Canvas
        │                                                        + overlays de interacción
        └─► proyección a documento (escala 1:S) ─► futuros DXF / SVG / PDF (F6.12)
```

| Responsabilidad | Contenido | Dónde vive / persiste | Regla |
|---|---|---|---|
| **Geometría (fuente)** | Elementos, topología, IDs, niveles, huecos, cotas con anclas, capas, materiales, parámetros arquitectónicos futuros | `:geometry`, persistencia JSON versionada | Única fuente de verdad; mm internos; nunca derivados |
| **Derivación geométrica** | RAW_UNION, recorte/representación de huecos, contornos, resolución de cotas, etiquetas, símbolos en mm, derivaciones de pilares/suelos/cubiertas | `:geometry` puro, caché por revisión + nivel/ámbito | Regenerable, nunca persistida; fallback con diagnóstico explícito |
| **Estilo gráfico** | Rol (corte/visto/anotación), color, grosor nominal de papel, tipo/patrón de línea, relleno/trama, opacidad, impresión, estados de interacción | Capa pura sin Android/Compose (funciones/políticas); no persistida | No muta el modelo; no sustituye color de capa/material del usuario sin regla explícita |
| **Escala y proyección** | Zoom de pantalla (`px/mm`, `dp/sp`) y escala de documento (`1:S`, mm de papel) | Política de presentación/exportación; no persistida como geometría | Símbolos en mm de modelo; grosores, textos y tramas en mm de papel |
| **Exportación vectorial** | DXF (mm 1:1), SVG (`viewBox`), PDF (papel a escala) | F6.12, desde vistas derivadas + estilo | Nunca captura del Canvas ni rasterizado; mismos datos y semántica visual |

### 2.1 Reglas arquitectónicas

1. **Sin geometría duplicada:** los símbolos (hoja/arco de puerta, marco de
   ventana, sección de pilar, líneas de cubierta) son derivados en mm desde el
   modelo y sus parámetros; no son entidades editables ni se persisten. Las
   cotas siguen sin almacenar valor; se resuelven desde sus anclas.
2. **RAW_UNION no se reemplaza:** la silueta y las regiones de pared siguen
   saliendo de `WallJoinGeometry`. El recorte visual de huecos (F6.5) es una
   vista derivada que consume RAW_UNION + huecos; no modifica
   `WallElement`/`WallOpeningElement`, IDs, ejes, espesores ni el contrato de
   unión. Los fallbacks mantienen su diagnóstico visible y su aspecto
   diferenciado.
3. **Estilo separado de geometría:** un cambio de capa, color, material,
   tema, zoom o escala no cambia el modelo, la topología, el hit-test ni las
   medidas. El hit-test y el snapping usan el modelo y las vistas derivadas,
   respetando visibilidad/bloqueo de capa; no dependen de píxeles ni de
   grosores.
4. **Escala separada:** el modelo y los símbolos usan mm reales. Grosores de
   línea, alturas de texto, trazos de cota, flechas/trazos y paso de trama se
   expresan en **mm de papel** en documento y se proyectan a pantalla con
   **tokens dp/sp independientes del zoom** para presentación, según la
   decisión aprobada **D-E1/T1** (§6.5/§8.2); la geometría y los símbolos
   permanecen vinculados al modelo y al `Viewport`. Los valores cuantitativos
   concretos (dp/sp, umbrales de legibilidad, paso de trama en pantalla) están
   definidos y aprobados en §8.2 (T1) y deberán probarse al implementar. En
   documento los tokens de papel se aplican exactamente a la escala 1:S.
5. **Sin estado gráfico persistido:** zoom, selección, resaltados, grid,
   previsualizaciones, diagnósticos y cachés no se guardan. Solo se persisten
   propiedades del modelo y, cuando existan, ajustes de documento/impresión
   versionados (F6.12), nunca su representación derivada.
6. **Sin abstracciones prematuras:** no se crea un IR gráfico universal ni un
   módulo Gradle nuevo. Se usan valores/políticas puras y `when` exhaustivos
   controlados, reutilizables por Compose y por los futuros escritores.
7. **Precedencia de estilo (con decisiones aprobadas D-L1/D-H2):**
   - Visibilidad/bloqueo efectivos: `ElementStylePolicy`. Por decisión
     aprobada **D-H2** (§6.4), la visibilidad efectiva del hueco (propia y de
     su capa) controla conjuntamente símbolo y recorte de pared; una capa
     bloqueada sigue visible/dibujada, pero no es seleccionable ni editable.
   - **Rol arquitectónico:** define la clase de línea (corte/visto/anotación),
     el tipo de línea y el grosor de papel. Por decisión aprobada **D-L1**
     (§6.2), los roles arquitectónicos prevalecen sobre
     `LayerElement.lineWidthMm`.
   - **Material:** aporta color y trama de relleno de superficies cuando existe
     (paredes, huecos, futuros pilares/suelos/cubiertas); no altera el color
     de la silueta ni la geometría. La semántica de `MaterialPattern` y color
     se precisa en §3.2.
   - **Capa:** aporta color de trazo, `printEnabled`, `visible`, `locked` y
     `lineWidthMm`. Por decisión aprobada **D-L1**, `lineWidthMm` se aplica a
     geometría genérica (segmentos, rectángulos, círculos, puntos) o como
     fallback cuando no hay rol arquitectónico; no prevalece sobre el grosor
     de papel de los roles arquitectónicos.
   - **Tema/valores LaserPlan:** color y grosor por defecto si no hay capa,
     material o rol aplicable.
   - **Estados de interacción:** selección, previsualización, arrastre y
     diagnóstico se superponen después del estilo base; nunca se persisten ni
     se exportan.
8. **Localización:** todo texto visible sigue el patrón `EditorMessage`/
   `strings.xml`; los números de cota usan el separador decimal del locale.

## 3. Convenciones gráficas y decisiones LaserPlan

Leyenda: `[C]` convención consolidada; `[LP]` propuesta LaserPlan sujeta a
revisión; `[HECHO]` implementado hoy; `[FUTURO]` contrato no implementado;
`[DECISIÓN APROBADA D-xx]` acuerdo arquitectónico vigente (§6.0);
`[DECISIÓN APROBADA]` contrato técnico aprobado de §8 (T1–T7), implementado y
publicado en `main` (`bc46f4d`, 2026-12-21), verificado en CI oficial (run
`50859480057`) y validado físicamente por el usuario; `[HECHO F6.5.1.2]`
implementación publicada en `main` (`b7d7526`, documental `69ee2bf`), CI oficial
verde (run `50915316938`), auditada APTO con observaciones menores no
bloqueantes y validada físicamente por el usuario (constancia 2026-12-22).

### 3.1 Jerarquía de grosores, tipos de línea y orden de dibujo

`[C]` En dibujo técnico/arquitectónico la línea continua ancha define
contornos visibles y elementos cortados; la continua fina se usa para cotas,
líneas auxiliares, tramas y símbolos; la discontinua para elementos ocultos o
situados por encima del plano de corte; la cadena (trazo largo-punto) para
ejes y simetrías. ISO 128-2 establece la relación de grosores (serie
0,13–0,18–0,25–0,35–0,50–0,70–1,00 mm, factor ≈√2) y patrones de trazo
proporcionales al grosor (p. ej. discontinuo 12d/3d). En planta arquitectónica,
el plano de corte es horizontal (convencionalmente ~1,2 m): lo cortado
(paredes, pilares, jambas) domina; lo visto se dibuja con grosor medio; lo
situado por encima se dibuja discontinuo y fino.

`[LP]` Escala de tokens nominales de papel y asignación semántica por rol
(implementada localmente para pantalla/papel en F6.5.1.1; exportación F6.12
pendiente). Por decisión aprobada **D-L1** (§6.2), los roles
arquitectónicos prevalecen sobre `LayerElement.lineWidthMm`, que se reserva
para geometría genérica o fallback. Por decisión aprobada **D-E1** (§6.5), la
presentación en pantalla usa tokens dp/sp independientes del zoom, con
geometría/símbolos ligados a modelo y `Viewport`; los valores cuantitativos de
esos tokens están definidos y aprobados en §8.2 (T1):

| Token | Grosor de papel | Tipo de línea | Uso LaserPlan |
|---|---:|---|---|
| `SHEET_FRAME` | 0,70 mm | Continua | Marco de hoja y cajetín (solo documento, F6.12) |
| `CUT_HEAVY` | 0,50 mm | Continua | Contorno de paredes cortadas, jambas de huecos, pilares y elementos cortados |
| `OBJECT_MEDIUM` | 0,35 mm | Continua | Elementos arquitectónicos vistos no cortados: hoja de puerta, marcos, escaleras (cuando existan) |
| `LAYER_DEFAULT` | `lineWidthMm` de capa (0,25 mm por defecto) | Continua | Geometría genérica o fallback sin rol arquitectónico (**D-L1 aprobada**; los roles prevalecen) |
| `ANNOTATION_FINE` | 0,18 mm | Continua | Líneas y auxiliares de cota, arco de giro, vidrio, líneas de cubierta, líderes y tramas |
| `AUX_FINE` | 0,13 mm | Continua o cadena | Ejes/centros auxiliares, rejilla en pantalla (no impresa), detalles menores |
| `HIDDEN_ABOVE` | 0,18–0,25 mm | Discontinua | Elementos ocultos o por encima del corte (aleros, vigas futuras) |
| `FALLBACK_DIAG` | 0,25–0,35 mm | Discontinua roja | Fallback RAW_UNION/diagnóstico (estado actual conservado) |
| `PREVIEW` | 0,25 mm | Discontinua | Borradores y previsualizaciones (estado de interacción) |

`[HECHO]` En la implementación publicada de F6.5.1.1 (2026-12-21, CI oficial
verde y validación física confirmada; F6.5.1.1 cerrada) el render de `:app` aplica `GraphicStyleResolver` y esta
tabla de tokens para los roles arquitectónicos: poché/trama y contorno recortado
de pared, símbolos de huecos, habitaciones, rejilla, etiquetas, grips,
selección/previsualización y fallback. `GraphicStyleResolver` y `ScreenMetrics`
son puros y están cubiertos por pruebas JVM. **Las cotas F4 y
las primitivas genéricas no se migran en F6.5.1.1** y conservan su render y
`layerStrokeWidthFactor` actuales; su migración queda para una fase gráfica
posterior (clamp 0,75–4 dp ya definido para capa genérica). Con **D-E1
aprobada**, la presentación en pantalla usa tokens dp/sp independientes del
zoom para grosores, textos, trazos y tramas, mientras la geometría y los
símbolos permanecen ligados al modelo y al `Viewport`; no hay LOD en
F6.5.1.1. En documento (F6.12) el grosor nominal de papel se usará tal cual
(en DXF, el equivalente normalizado correspondiente); para geometría
genérica/fallback, `lineWidthMm` de capa no perteneciente a la serie ISO se
cuantizará de forma documentada al exportar según **D-L1/T5 aprobadas**.

`[C]`/`[LP]` Orden de dibujo determinista (de atrás hacia delante; alineado
con §8.3.4 y `ArchitecturalDrawOrder`):

1. Fondo de papel (blanco; el tema claro actual se mantiene).
2. Rellenos y tramas de suelos/superficies (F6.7–F6.8).
3. Relleno muy suave de habitaciones.
4. Máscara de vacío de huecos recortados con color de papel (tapa rellenos
   inferiores; no se exporta ni persiste).
5. Rejilla de pantalla (solo editor, nunca exportada; visible también dentro
   del vacío si está activada).
6. Poché/relleno de paredes RAW_UNION recortadas y contornos/jambas derivados
   (una sola frontera visible sin interfaces internas).
7. Símbolos arquitectónicos: puertas, ventanas, escaleras; líneas de cubierta.
8. Geometría genérica y primitivas por capa/id determinista.
9. Cotas, textos y etiquetas.
10. Overlays de interacción: selección, previsualización, grips, snap,
    referencias, marcadores de diagnóstico y avisos (nunca exportados).

### 3.2 Colores, rellenos, tramas y estados

`[LP]` Paleta semántica base (tema claro; el tema oscuro queda para diseño
posterior). Los colores de capa/material del usuario prevalecen según §2.1:

| Token | ARGB | Uso |
|---|---|---|
| `paper` | `0xFFFFFFFF` | Fondo de plano y huecos/vacíos |
| `ink` | `0xFF263238` | Trazos principales por defecto y texto |
| `inkSecondary` | `0xFF546E7A` | Trazos secundarios, auxiliares de cota |
| `cutFillNeutral` | `0xFFDDE3E6` | Poché neutro de paredes/pilares sin material |
| `roomFill` | `0x148AB4F5` | Veladura muy suave de habitación (sin tapar muros) |
| `grid` | `0xFFE0E0E0` | Rejilla de pantalla |
| `selection` | `0xFF1565C0` | Selección, grips, ancla activa y previsualización |
| `dimension` | `0xFF37474F` | Línea de cota (auxiliares `0xFF607D8B`) |
| `warningText` | `0xFFBF360C` / `0xFFD84315` | Cota huérfana/inválida y avisos |
| `fallback` | `0xFFD32F2F` | Fallback RAW_UNION y error |
| `roomLabel` | `0xFF1A237E` | Número de habitación |

- **Capas `[HECHO]`:** `colorArgb` define el color de trazo de sus elementos;
  la capa `Capa 0` conserva su valor por defecto actual (`0xFF455A64`),
  compatible con la tinta. `visible=false` excluye del dibujo; `locked=true`
  se dibuja sin cambios de color y no es seleccionable ni editable.
  `printEnabled` excluye la capa de impresión/exportación documental futura.
- **Relleno de primitivas `[HECHO]`:** `FillStyle` propio de
  `RectangleElement`/`CircleElement` se dibuja solo si `fill != null`; el
  contorno siempre se dibuja. No se altera su contrato actual.
- **Material y poché de paredes `[HECHO LOCALMENTE F6.5.1.1]`:** el relleno de la región de pared
  usará el material si existe; si no, poché neutro `cutFillNeutral`. El
  contorno usa color de capa/tinta, nunca el color del material. El relleno se
  dibuja bajo los contornos para no emborronar la silueta. Las tramas se
  recortan al polígono derivado; valores aprobados en §8.2.2 (T1): pantalla
  paso 8,0 dp a 45° y trazo 0,75 dp; papel paso 2,0 mm y trazo 0,13 mm.
- **Semántica de `MaterialPattern` `[LP]`/`[HECHO]`:** el modelo ya guarda
  color y patrón; el render actual solo pinta color (sin tramas). Semántica
  objetivo `[FUTURO]`:
  - `NONE`: sin trama; el color del material no genera líneas de trama. Su
    aplicación como tinte/veladura del relleno base y su intensidad están
    aprobadas en §8.2.2–§8.2.3 (T1): alfa `0x40` sobre poché neutro.
  - `SOLID`: relleno sólido del color del material.
  - `DIAGONAL_HATCH`: rayado diagonal simple en color de material.
  - `CROSS_HATCH`: rayado cruzado en color de material.
  - `DOTS`: retícula de puntos en color de material.
  En todos los casos el contorno y la silueta no cambian. El material de un
  hueco se aplica a hoja/marco cuando exista, no al vacío del hueco.
- **Habitaciones `[HECHO]`:** relleno muy suave y número centrado en el punto
  interior derivado (`RoomLabelPlacement`); el nombre/área no se muestran en
  el lienzo salvo el número (contrato vigente), y se reservan para
  listados/anexos.
- **Vacíos de huecos `[HECHO LOCALMENTE F6.5.1.1]`:** el vacío de un hueco se compone con color de
  fondo de papel y **tapa/masca** cualquier relleno de habitación o suelo que
  quede debajo en el orden de dibujo; no debe verse la veladura de habitación
  dentro del hueco. Los símbolos de puerta/ventana se dibujan por encima.
- **Estados de interacción `[LP]`:** selección con halo/contorno de acento
  `selection` y grips, sin tapar el relleno ni alterar el color persistente;
  selección múltiple idéntica; previsualización discontinua en acento; cota
  huérfana/inválida en naranja/rojo con marcador y texto localizado sin valor
  inventado; fallback RAW_UNION en rojo discontinuo con banner; error del
  editor en banner accesible. Ningún overlay se incluye en exportación.
- **Accesibilidad:** el color no es el único portador de significado (se
  combinan grosor, tipo de línea, etiqueta y marcador); se mantiene contraste
  suficiente sobre fondo claro.

### 3.3 Paredes

- **Silueta y encuentros `[HECHO]`/`[C]`/`[LP]`:** la planta corta las paredes
  por su espesor real; los encuentros L/T/cruz/oblicuos y multi-pared se
  resuelven con la geometría derivada RAW_UNION existente (ingletes, núcleos,
  unión sólida), sin perfiles crudos superpuestos ni parches manuales. El
  contorno de la unión usa `CUT_HEAVY`; el relleno sigue §3.2. En fallback se
  dibuja el perfil crudo en rojo discontinuo y se muestra su diagnóstico;
  nunca se presenta como unión correcta.
- **Caras `[HECHO]`:** `LEFT`/`RIGHT` son derivadas del sentido del eje
  (izquierda de start→end). No se colorean ni etiquetan por defecto para no
  ensuciar el plano; en selección/edición de huecos o cotas puede mostrarse un
  indicador de cara de referencia como overlay no exportado. El eje no se
  dibuja por defecto. La **línea de ubicación de paredes** (centro/cara
  izquierda/cara derecha) es una decisión de diseño posterior y no se
  implementa ni queda fijada en esta especificación.
- **Huecos en pared `[HECHO]`:** desde F6.5.1.1 el hueco interrumpe relleno y
  silueta mediante la vista derivada de recorte (§3.3.1); la máscara de vacío y
  la rejilla se componen en el orden contractual. La selección de pared y
  `HitTester.hitWall` consumen la frontera recortada atribuida.

#### 3.3.1 Recorte derivado de huecos `[HECHO LOCALMENTE F6.5.1.1]` (contrato F6.5)

Implementado en F6.5.1.1 (2026-12-21, CI oficial verde y validación física
confirmada; F6.5.1.1 cerrada) como **vista derivada** en `:geometry` puro, con
caché por revisión+ámbito. El contrato se mantiene y debe cumplir:

- **Entrada y huella:** consume `WallJoinGeometry` y los huecos efectivamente
  visibles según la decisión aprobada **D-H2** (§6.4); los huecos solapados o
  contiguos irresolubles son rechazados en validación según **D-H1** aprobada
  (§6.3). La huella de cada hueco debe reutilizar la misma semántica
  geométrica que `WallJoinResolver.openingFootprint`: rectángulo definido por
  `PlanGeometry.openingSpan` a lo largo del eje y todo el espesor de la pared
  centrado en el eje (`±thickness/2`).
- **Sustracción sin mutar la fuente:** la huella se sustrae de la región de
  pared derivada (RAW_UNION/regiones propietarias) solo a efectos de la vista;
  nunca se modifica `WallElement`, `WallOpeningElement`, `placement`, IDs,
  ejes, espesores, contornos de habitaciones ni `WallJoinGeometry` original.
  RAW_UNION sigue siendo la base de hit-test geométrico de pared en tanto no
  exista la vista derivada; JTS permanece encapsulado en `:geometry` y no se
  exponen tipos JTS.
- **Cobertura completa y uniones:** un hueco solo se recorta si su huella
  queda íntegramente contenida en la región propietaria/unión de su pared:
  cobertura `>= 1 - GeometryTolerances.JOIN_OPENING_COVERAGE_EPSILON`, sin
  invadir el núcleo de unión ni regiones de otra pared. Si la cobertura es
  insuficiente, si el hueco queda próximo a una unión y el diagnóstico
  `OPENING_NEAR_JOIN` se produce, o si existe cualquier ambigüedad de unión,
  **no se aplica recorte parcial**: se conserva la silueta RAW_UNION para ese
  hueco/pared, se mantiene el hueco en el modelo y se expone el diagnóstico
  existente o el que F6.5 defina, sin geometría parcial ni silenciosa. Si el
  resultado de unión es `WallJoinResult.Failure` o fallback, no se recorta
  sobre el fallback: se mantiene el fallback determinista y su diagnóstico.
  Debe respetarse `OpeningJoinPolicy` (`DIAGNOSE`/`FAIL`) y aclararse el
  efecto de `minimumOpeningClearanceMm` (hoy por defecto 0, por lo que no
  activa avisos por holgura salvo configuración expresa). Otros huecos con
  cobertura completa en la misma pared pueden recortarse de forma
  independiente; nunca se genera un recorte global que tape diagnósticos.
- **Extremos, jambas y slivers:** el recorte se limita a los planos de jamba
  en `placement.start`/`placement.end`, perpendiculares al eje y atravesando
  el espesor. Las jambas se perfilan con `CUT_HEAVY`; las caras de pared
  llegan hasta la jamba sin doble contorno. Si el hueco toca un extremo de
  pared (`offset = 0` o `offset + width = length`, permitido por
  `PlanGeometry.isWithinWall`), la jamba coincide con el extremo y se dibuja
  **una sola línea** (sin duplicar contorno). Segmentos/anillos degenerados o
  slivers cuya longitud/área quede por debajo de las tolerancias geométricas
  existentes (`GeometryTolerances.GEOMETRIC_EPSILON`/`OUTLINE_EPSILON`) se
  descartan sin crear loops inválidos; los umbrales aprobados en §8.3.2
  (T4: `JOIN_BOUNDARY_MATCH_MM=1e-4 mm` y `CUTOUT_SLIVER_AREA_MM2=1e-4 mm²`)
  se justifican y prueban en F6.5.1.1.
- **Huecos solapados o contiguos `[DECISIÓN APROBADA D-H1]`:** durante la
  validación del primer corte F6.5 se rechazarán los solapes y la contigüidad
  irresoluble; **no se introduce unión booleana de huecos**. El rechazo es
  atómico y no altera el modelo. La definición operativa, tolerancia
  (`JOIN_BOUNDARY_MATCH_MM=1e-4 mm`), diagnóstico y rechazo en carga están
  aprobados en §8.4 (T2) y se probarán en F6.5.1.1.
- **Visibilidad `[DECISIÓN APROBADA D-H2]`:** la visibilidad efectiva del
  hueco (su `visible` y la de su capa) controla conjuntamente el recorte de
  pared y el símbolo. Un hueco o capa ocultos no generan recorte ni símbolo;
  una pared oculta no muestra pared, recorte ni símbolo. Una capa bloqueada
  sigue visible/dibujada (símbolo y recorte), pero no es seleccionable ni
  editable.
- **Frontera derivada atribuida:** la vista de recorte debe exponer los
  segmentos de frontera visible de la pared recortada atribuidos a su
  `wallId`, incluidas jambas y caras recortadas, con propietarios únicos y sin
  solapes, **excluyendo las interfaces internas entre regiones propietarias**
  (uniones L/T/cruz/oblicuas). `WallJoinGeometry.boundarySegmentsForWall` sigue
  siendo el contrato RAW_UNION y no se altera. Render, selección, referencias,
  hit-test y futura exportación consumen la **misma** vista derivada: la
  selección de pared no debe resaltar tramos eliminados por el hueco ni omitir
  las jambas, y `HitTester.hitWall` deberá usar la vista recortada para la
  región de pared (sin redibujar nunca el perfil crudo). Una pared sin región
  visible no dibuja perfil crudo al seleccionarse (regla permanente).
- **Diagnósticos y fallback:** se conservan y muestran los diagnósticos de
  RAW_UNION (`OPENING_NEAR_JOIN`, `EMPTY_WALL_REGION`, `INVALID_INPUT`,
  `OVERLAY_FAILED`, `INVALID_OUTPUT_GEOMETRY`, fallback) y los que añada F6.5
  para recorte inválido; cualquier fallo de derivación devuelve diagnóstico y
  fallback determinista sin modificar el modelo, con aspecto rojo discontinuo
  y banner accesible, nunca presentado como unión/recorte correctos.
- **Propiedades no dibujadas en planta:** espesor, altura, material y capa se
  consultan/editan en propiedades, listados y exportación; no se anotan como
  texto por defecto en la planta.

### 3.4 Puertas

`[C]` En planta, una puerta batiente se representa con el hueco interrumpiendo
la pared, la hoja en posición abierta (convencionalmente 90°) desde la bisagra
y un cuarto de círculo fino que indica el sentido de giro; la bisagra está en
el punto donde la hoja se une al marco, y el arco define el espacio barrido. La
doble hoja usa dos hojas y dos arcos simétricos. Las correderas se representan
con hoja desplazada paralela a la cara y flecha de sentido, sin arco.

`[HECHO]` Estado actual: `WallOpeningElement` con `OpeningType.DOOR` o
`PASSAGE` se dibuja con el trazo provisional de `drawOpenings`; **no existe**
símbolo de puerta, hoja, arco, marco ni parámetros de bisagra/giro. El único
dato de orientación existente es `referenceFace`, que se invierte en
`FlipOpeningFaceUseCase` y en `reverseWall` (que además recalcula el offset
conservando la posición física); `CadTransformPlan` invierte `referenceFace` al
reflejar la pared en simetría.

`[HECHO LOCALMENTE F6.5.1.1]` Contrato de símbolo con la decisión aprobada
**D-B1** (§6.1) del primer corte (cerrado y validado físicamente; la
configuración editable de bisagra/giro se incorporó en F6.5.1.2 según el
siguiente bloque, y las tipologías adicionales permanecen fuera de alcance):

- **Marco geométrico canónico:** para una pared, `u = PlanGeometry.direction(wall)`
  (start→end) y `n = PlanGeometry.leftNormal(wall)` (normal izquierda, cara
  `LEFT` positiva). El tramo del hueco es `PlanGeometry.openingSpan(wall,
  opening)` = `placement`; las jambas son los planos perpendiculares a `u` en
  `placement.start` y `placement.end`, atravesando el espesor `±thickness/2`.
  Todas las primitivas del símbolo se derivan en mm reales de este marco y
  nunca se persisten.
- **Símbolo inicial determinista `[DECISIÓN APROBADA D-B1]`:** para el primer
  corte F6.5.1.1, una puerta `DOOR` se dibuja como puerta batiente de **una
  hoja con bisagra en `START` y giro hacia `LEFT`**, en el marco local de la
  pared (`u` start→end, normal izquierda `n`), **independiente de
  `referenceFace`**. En este primer corte **no se añaden parámetros al modelo
  ni migración de persistencia**; la configuración editable de bisagra, giro,
  hojas y tipología queda para una fase posterior. `referenceFace` sigue
  siendo la cara de anclaje/etiqueta y `FlipOpeningFace` solo la invierte; no
  determina el giro ni mueve el símbolo. No se cambia el contrato F3.
- **Bisagra, pivote, hoja y arco:** el pivote es la intersección del plano de
  jamba de la bisagra con la cara de la pared del lado de giro (o con la cara
  interior del marco en ese lado si existe marco). La hoja abierta parte del
  pivote, es perpendicular a `u` hacia el lado de giro y tiene longitud igual
  al hueco libre (distancia entre caras interiores de jambas o marco; si no hay
  marco, `widthMm`). El arco de giro es un cuarto de círculo de radio igual a
  la longitud de la hoja, centrado en el pivote, desde la hoja cerrada a lo
  largo del hueco hacia la jamba opuesta hasta la hoja abierta a 90°. La hoja
  usa `OBJECT_MEDIUM` y el arco `ANNOTATION_FINE` (los roles prevalecen sobre
  `LayerElement.lineWidthMm` por **D-L1 aprobada**); jambas `CUT_HEAVY`. El
  vacío del hueco es fondo de papel/máscara según §3.2 y §3.3.1; no se rellena
  de color. En el primer corte la bisagra es `START` y el giro `LEFT` por
  definición; no se leen ni persisten parámetros de puerta.
- **Ampliación posterior:** doble hoja (dos hojas iguales, una por jamba, con
  pivotes en cada jamba sobre el mismo lado de giro, arcos simétricos que se
  encuentran en el centro del hueco), corredera (hoja desplazada paralela a la
  cara de giro sin arco, con flecha de sentido) y otras tipologías (abatible,
  plegable, vaivén, enrollable, pivotante) quedan para fases posteriores con
  parámetros editables y no se dibujan con símbolos inventados. **Paso
  (`PASSAGE`):** hueco limpio sin hoja, arco ni marco, con jambas `CUT_HEAVY`
  y vacío de papel.
- **Transformaciones:** mover, girar y copiar conservan la posición física del
  hueco. En el primer corte, al no existir parámetros persistidos, el símbolo
  se deriva siempre del marco local actual de la pared (`START`/`LEFT`); por
  tanto `reverseWall`, simetría y giro recalculan el símbolo a partir de la
  geometría transformada, y `referenceFace` no altera el símbolo. La
  conservación física de bisagra/giro mediante parámetros editables se
  documentará y probará en la fase posterior correspondiente. `splitWall`
  reasigna el hueco al tramo que contiene su posición física conservando la
  posición.
- **Etiqueta:** designación opcional (p. ej. `P1`) junto al hueco, fuera del
  arco y legible; requiere parámetros futuros no incluidos en el primer corte;
  si no hay etiqueta no se dibuja texto; el ancho se consulta en
  propiedades/listado, no como texto permanente sobre el símbolo.

`[HECHO F6.5.1.2]` Configuración editable de puerta batiente de una hoja
(publicada en `main` `b7d7526`, documental `69ee2bf`, CI oficial run
`50915316938` y validación física confirmada; contrato detallado en §9):

- **Modelo:** `WallOpeningElement.doorConfig: DoorConfig?` con
  `DoorHinge {START, END}` y `DoorSwing {LEFT, RIGHT}`; obligatoria en `DOOR` y
  prohibida (`null`) en `WINDOW`/`PASSAGE`. Puertas nuevas usan
  `DoorConfig.DEFAULT = START/LEFT`, que reproduce exactamente el símbolo D-B1.
- **Geometría:** bisagra en la jamba `START` o `END`; giro hacia `LEFT` o
  `RIGHT` en el marco local (`u` inicio→fin, `LEFT` = normal izquierda). El
  pivote se sitúa en la cara de pared del lado de giro sobre la jamba de
  bisagra; la hoja cerrada recorre esa cara hacia la jamba opuesta, la hoja
  abierta es perpendicular hacia el lado de giro y el arco es un cuarto de
  círculo de radio `widthMm` con sentido derivado del cruce de vectores. Roles,
  estilo y `referenceFace` independiente se conservan.
- **Transformaciones:** `reverseWall` intercambia bisagra y giro conservando
  físicamente pivote, hoja y arco; la simetría de pared conserva la bisagra e
  invierte el giro; mover, girar, copiar, dividir, recortar y alargar conservan
  configuración y posición física. `FlipOpeningFace` solo invierte
  `referenceFace` y no altera el símbolo.
- **UI y persistencia:** controles accesibles de bisagra y giro en propiedades
  Completo solo para puertas; esquema v5 con `doorHinge`/`doorSwing` y
  migración v4→v5 (`START`/`LEFT` en puertas existentes, `null` en ventanas y
  pasos). Doble hoja, corredera, plegable, vaivén, marco de puerta, etiquetas,
  alféizar, divisiones de ventana y listado siguen pendientes.

### 3.5 Ventanas

`[C]` La ventana en planta se dibuja como un hueco en la pared con marco y
líneas finas paralelas que representan el acristalamiento; no se rellena como
masa maciza salvo el marco. El alféizar y la altura pertenecen a sección,
propiedades y listado, no a la planta.

`[HECHO]` Estado actual: `WallOpeningElement` con `OpeningType.WINDOW` tiene
solo offset, ancho, alto, `referenceFace` y `placement`; se dibuja con el trazo
provisional de `drawOpenings`. **No existen hoy** marco, vidrio, alféizar ni
símbolo derivado de ventana en el render.

`[HECHO LOCALMENTE F6.5.1.1]` Contrato de símbolo con la decisión aprobada
**D-V1** (§6.6) implementado localmente en el primer corte (alféizar,
divisiones de hojas y correderas permanecen fuera de alcance):

- **Marco local y vacío:** se usa el mismo marco `(u, n)` y `placement` de
  `PlanGeometry.openingSpan`. El hueco es el rectángulo entre las jambas y todo
  el espesor de la pared; su recorte sigue §3.3.1 y su vacío se compone con
  fondo de papel/máscara (§3.2). Las jambas se perfilan con `CUT_HEAVY`.
- **Retranqueo y marco:** una ventana nueva requiere una definición válida del
  marco (`[DECISIÓN APROBADA D-V1]`). Con el parámetro `frameDepthMm`
  (profundidad medida desde cada cara de pared hacia el eje), debe cumplir
  `0 < frameDepthMm < wall.thicknessMm / 2` y validarse en F6.5. El marco se
  deriva como dos líneas paralelas a `u`, a distancia `thicknessMm/2 -
  frameDepthMm` desde cada cara (una por lado), unidas por las jambas entre
  `placement.start` y `placement.end`, con `OBJECT_MEDIUM` (los roles
  prevalecen sobre `LayerElement.lineWidthMm` por **D-L1 aprobada**). No se
  dibujan líneas fuera del hueco ni se duplica el contorno o relleno de pared;
  el material del hueco se aplica al marco, no al vacío.
- **Vidrio:** una línea fina `ANNOTATION_FINE` centrada en el eje de la pared
  (`n = 0`), de jamba a jamba, para vidrio simple; doble vidrio o divisiones
  solo si un parámetro futuro lo declara explícitamente, sin inventar líneas.
  El vidrio usa trazo secundario fino, sin relleno azul decorativo.
- **Ventanas existentes sin marco y paredes delgadas `[DECISIÓN APROBADA
  D-V1]`:** las ventanas existentes sin marco conservan un símbolo simplificado
  sin inventar dimensiones: jambas `CUT_HEAVY`, vacío de papel y una línea de
  vidrio centrada `ANNOTATION_FINE` (sin líneas de marco). Las ventanas nuevas
  requieren una definición válida del marco; no se inventa un default. El
  esquema v4 (`frameDepthMm: Double?`, migración v3→v4 con null para ventanas
  existentes), la validación exacta y la UI están aprobados en §8.6–§8.7
  (D-V1/T3/T6) y se probarán en F6.5.1.1; la posible simplificación visual por
  legibilidad en pantalla/papel se rige por **D-E1/T1** y no cambia la
  semántica geométrica derivada.
- **Alféizar y plano de corte:** el alféizar no se dibuja en planta; se guarda
  como propiedad futura y se muestra en propiedades/listados. Si queda por
  encima del plano de corte convencional, la política se definirá en F6.5.
- **Transformaciones:** el símbolo se deriva de `placement` y de la pared; debe
  permanecer coherente bajo mover, girar, simetría, `reverseWall`, copiar y
  dividir pared (que conservan la posición física del hueco y recalculan
  `placement`/orientación). `referenceFace` es ancla de etiqueta y no altera
  la geometría del marco/vidrio; la etiqueta opcional (`V1`) se coloca fuera
  de las líneas del marco (requiere parámetros futuros).

### 3.6 Pilares y columnas (F6.6) `[FUTURO]`

`[C]` Los elementos estructurales cortados (pilares/columnas) reciben el
mayor grosor de línea y relleno/poché; un pilar es un elemento arquitectónico
con sección y propiedades propias, distinto de una primitiva circular o
rectangular de Dibujar.

`[LP]`:
- Sección real en mm (rectangular o circular; rotación para la rectangular),
  contorno `CUT_HEAVY` y relleno neutro o de material/trama según §3.2.
- Los pilares no se fusionan en RAW_UNION ni modifican paredes; se dibujan por
  encima del relleno de pared y por debajo de cotas/textos. Si un pilar corta
  la continuidad visual de una pared, la pared conserva su geometría derivada
  y el pilar se superpone como objeto independiente.
- Ejes/centro de pilar: solo se dibujan con `AUX_FINE` (línea de puntos/cadena)
  si el usuario crea una línea auxiliar o en overlay de edición/selección; no
  se imponen cruces de ejes sobre todos los pilares.
- `CircleElement`/`RectangleElement` de Dibujar conservan exactamente su
  semántica no topológica, estilo de capa y relleno propio; no se convierten
  automáticamente en pilares.

### 3.7 Suelos y cubiertas (F6.7/F6.8) `[FUTURO]`

`[C]` Los suelos y superficies por debajo del corte se representan con líneas
más finas y rellenos/tramas suaves; no deben competir con el contorno cortado
de las paredes. En planta, los elementos por encima del corte (aleros, vigas,
cubiertas) se muestran discontinuos y finos; en un plano de cubierta dedicado
se dibujan sus líneas de alero, cumbrera, limatesas/limahoyas y pendientes.

`[LP]`:
- **Suelos:** relleno/color/trama del material a baja intensidad recortado al
  contorno derivado; si el suelo deriva de una habitación, no duplica el
  contorno ni el relleno de la habitación ni el contorno de pared; se dibuja
  por debajo de paredes/objetos. El borde propio (si el suelo tiene contorno
  propio) usa línea fina/auxiliar, no `CUT_HEAVY`.
- **Cubiertas:** en planta de nivel, solo huellas por encima del corte (alero)
  en `HIDDEN_ABOVE` discontinuo; en el plano de cubierta, perímetro de alero
  con línea fina/media, cumbreras/limatesas/limahoyas con línea media fina,
  flechas de pendiente con porcentaje y material/trama suave. Datos de
  pendiente/alero/espesor se derivan de parámetros del modelo; no se dibuja 3D.
- Las cotas y etiquetas de cubierta siguen §3.8 y §3.9.

### 3.8 Cotas (dimensiones)

`[C]` ISO 129-1 establece los principios generales de acotación (líneas de
cota y auxiliares continuas finas, terminaciones, valor sobre la línea, cada
medida una vez); en arquitectura se usan habitualmente trazos oblicuos o
puntos como terminaciones y cadenas por niveles. La práctica debe ser coherente
en toda la hoja (un solo tipo de terminación).

`[HECHO]`/`[LP]` Se conserva el contrato F4 existente (no se almacena valor; se
resuelve desde anclas; estados `OK`/`ORPHANED`/`INVALID`) y su render aprobado:

| Tipo | Representación | Estado |
|---|---|---|
| **Lineal horizontal/vertical** | Proyección `|Δx|`/`|Δy|`; línea de cota fina, auxiliares finas, trazos oblicuos a 45° en extremos, texto centrado encima/paralelo legible desde abajo, coma decimal | `[HECHO]` (F4) |
| **Alineada** | Paralela a la dirección entre anclas; mismas reglas de línea/texto/terminación | `[HECHO]` (F4) |
| **Angular** | Arco con centro en el vértice entre dos anclas de dirección, auxiliares radiales, valor en grados con `°` sobre el arco, terminaciones coherentes | `[FUTURO]` (F6.10); anclas tipadas explícitas |
| **Radial** | Línea/líder desde centro o fuera del arco hacia la circunferencia, flecha/trazo en el arco, prefijo `R` + valor | `[FUTURO]` (F6.10); círculos/arcos |
| **Diametral** | Línea por el centro entre dos puntos de la circunferencia o líder exterior, prefijo `Ø` + valor | `[FUTURO]` (F6.10); círculos |

Decisiones visuales `[LP]`:
- Grosor de línea de cota y auxiliares `ANNOTATION_FINE` (0,18 mm de papel);
  texto de cota ~2,5 mm de papel (equivalente actual ~11 sp en pantalla);
  trazos oblicuos ~2–3 mm de papel. En pantalla se aplica la decisión aprobada
  **D-E1/T1**: tokens dp/sp independientes del zoom, con valores concretos
  aprobados en §8.2 que se probarán al implementar; F4 no migra al resolutor
  en F6.5.1.1 (T5). El documento usa los mm de papel de §3.1.
- Valor con precisión de una cifra decimal y separador decimal del locale
  (contrato F4 vigente); **el valor numérico siempre está en mm reales del
  modelo** y no cambia con zoom ni con la escala de documento. Unidad mm
  declarada en leyenda/cajetín, sin sufijo redundante por defecto. No se
  modifican cotas ni anclas existentes.
- Las cotas exteriores generadas mantienen niveles (`tier`), separación
  configurable de producto (600 mm por defecto, **no cifra normativa ISO**) y
  `chainId`; los textos no cruzan la línea de cota.
- Estados: `ORPHANED`/`INVALID` en color de aviso, línea discontinua y texto
  localizado («Ancla perdida»/«Cota degenerada») con marcador; nunca un número
  inventado. Selección/preview usan acento y patrón discontinuo sin cambiar
  el estado de dominio.
- Exclusiones: no se acotan valores derivados de huecos/pilares/suelos hasta
  que existan sus anclas tipadas; cualquier nueva cota deberá declarar anclas
  estables por ID y pasar validación/Undo-Redo.

### 3.9 Textos, etiquetas, símbolos y referencias

`[C]` La rotulación técnica usa alturas normalizadas (ISO 3098: 2,5; 3,5; 5;
7; 10 mm), texto legible, sin decoración; en planta se distinguen número de
habitación, cotas, etiquetas de huecos y notas.

`[HECHO]`/`[LP]`:
- **Tipografía `[HECHO]`:** sans-serif del sistema (offline; sin fuentes
  externas); texto en pantalla respeta `fontScale`/accesibilidad y los límites
  de una línea ya establecidos (p. ej. cuadros de borrador). `[FUTURO]` En
  documento se usan alturas de papel: número de habitación 3,5–5 mm (negrita/
  media), nombre/superficie en listados 2,5–3,5 mm, cotas 2,5 mm, etiquetas de
  huecos y notas 2,5 mm, textos de cajetín/leyenda 2,5–3,5 mm. En pantalla
  rige **D-E1/T1 aprobadas** (tokens dp/sp independientes del zoom con valores
  aprobados en §8.2 y pruebas en implementación).
- **Número de habitación `[HECHO]`:** único, en el punto interior derivado
  (`RoomLabelPlacement`); no se almacena como coordenada. Nombre/área se
  muestran en el listado y anexos, no como texto permanente del lienzo.
- **Etiquetas de huecos/pilares/materiales `[FUTURO]`:** texto corto definido
  por el usuario (p. ej. `P1`, `V1`), junto al objeto en su cara de referencia
  o lado libre, fuera de arcos/marcos; si hay colisión se desplaza con líder
  corto. La colocación global sin solapes es una mejora posterior; el orden y
  el desplazamiento inicial son deterministas.
- **Símbolos de modelo `[FUTURO]`:** puerta/ventana/pilar/escalera/cubierta se
  derivan de geometría y parámetros; no se aceptan símbolos sin dato que los
  respalde. Hoy solo existen las primitivas geométricas independientes y las
  cotas; los símbolos arquitectónicos no están implementados.
- **Símbolos de documento (F6.12):** norte, barra de escala, leyenda, marco y
  cajetín son elementos de composición de hoja, no entidades del modelo ni se
  persisten como geometría del plano.
- **Referencias:** las cotas usan anclas tipadas por ID (vértice, punto/cara
  de pared, borde de hueco); futuras cotas angulares/radiales y mediciones
  persistentes (F6.10) definirán sus anclas explícitas. Las referencias entre
  niveles/elementos usan IDs, nunca coordenadas copiadas.

### 3.10 Escala, legibilidad y composición de planos

`[C]` Un plano arquitectónico se dibuja a escala normalizada (1:20, 1:25,
1:50, 1:100, 1:200 según detalle), con jerarquía de líneas, textos mínimos
legibles (~2,5 mm de altura en papel) y grosores de serie ISO; en papel se
añaden marco, cajetín, leyenda, norte y barra de escala.

`[HECHO]` Situación actual: `Viewport` proyecta modelo→pantalla con
`scalePxPerMm` y Y invertida; no existe proyección a documento ni unidad de
papel. El render usa px/sp constantes y `layerStrokeWidthFactor` sobre
`LayerElement.lineWidthMm`. Las cotas ya muestran valor en mm reales del
modelo con formato F4.

`[FUTURO]`/`[LP]` Contrato de separación:

- **Geometría real:** todo el modelo y los símbolos derivados se expresan en
  **milímetros reales**; las cotas resuelven su valor en mm del modelo. Nada
  de esto se modifica por zoom, tema, capa o escala de documento.
- **Proyección a pantalla `[DECISIÓN APROBADA D-E1]`:** `Viewport` transforma
  puntos del modelo a píxeles (`sx = widthPx/2 + (world.x - center.x) *
  scalePxPerMm`, `sy = heightPx/2 - (world.y - center.y) * scalePxPerMm`). La
  geometría y los símbolos (hoja/arco, marco/vidrio, pilares, etc.) permanecen
  vinculados al modelo y escalan con el zoom como el resto de la geometría.
  Los grosores de línea, textos, trazos de cota, flechas y tramas usan
  **tokens dp/sp independientes del zoom** para presentación, no representan
  distancias del modelo y respetan `fontScale`/accesibilidad. Los valores
  cuantitativos concretos (tamaños dp/sp, límites de legibilidad, paso de
  trama y umbrales de simplificación) están definidos y aprobados en §8.2
  (T1) y se probarán al implementar; invariantes aprobadas: conservar la
  jerarquía de grosores, no alterar el modelo ni las medidas y no simular
  escala de papel en pantalla; sin LOD en F6.5.1.1; cotas F4 y primitivas
  genéricas no migran al resolutor (T5).
- **Escala de documento:** `1:S` con `paperMm = modelMm / S`. Valores
  admitidos iniciales: 1:20, 1:25, 1:50, 1:100 y 1:200; por defecto se
  recomienda 1:50 para vivienda y 1:100 para conjuntos. Los símbolos en mm de
  modelo escalan por `1/S` en papel (p. ej. puerta de 900 mm = 9 mm a 1:100),
  mientras que los tokens de papel (grosores, textos, trazos de cota, paso de
  trama) permanecen constantes en mm de papel y no dependen de `S`. Cambiar de
  escala de impresión no cambia el modelo, los valores de cota ni la semántica
  de los símbolos.
- **Papel (F6.12):** tamaños A4/A3 (y ampliación posterior a A2/A1 si se
  aprueba) en horizontal/vertical; marco y cajetín; cajetín con proyecto,
  nivel, escala, fecha, norte, número de hoja y unidades (mm); leyenda de
  capas/materiales/símbolos; barra de escala calibrada (p. ej. 1000 mm);
  plano ajustado a márgenes con cotas fuera del contorno; anexos de listados
  e informes cuando existan (F6.11). El contenido vectorial se genera desde el
  modelo y las vistas derivadas, nunca desde una captura del Canvas.
- **Tramas y legibilidad `[FUTURO]`:** en documento el paso de trama aprobado
  (T1) es 2,0 mm con trazo 0,13 mm (ver §8.2.2); en pantalla rige **D-E1/T1**
  (paso 8,0 dp a 45°, trazo 0,75 dp, independiente del zoom). No hay LOD en
  F6.5.1.1; la política de LOD para escalas muy reducidas queda para
  F6.12/resto de F6.5 (no se inventa ocultación silenciosa).
- **Exportación coherente `[FUTURO]`: DXF** usa modelo en mm a 1:1, capas por
  capa del proyecto, colores/grosor/linetype básicos y símbolos descompuestos
  en líneas/arcos/polilíneas editables (no objetos BIM propietarios); **SVG**
  usa `viewBox` en mm o escala documentada, grupos por nivel/capa y estilos
  explícitos; **PDF** usa papel a escala 1:S con las mismas vistas derivadas y
  política de estilo. Los tres aplican `printEnabled`, omiten ocultos y
  overlays, y comparten la misma semántica visual (los detalles finos de cada
  formato siguen en §F6.12 de `PLAN_EDITOR_2D.md`).

## 4. Contratos de implementación futura (conceptuales, sin código)

1. **Vista derivada de huecos/recorte (F6.5, `:geometry` puro):** a partir de
   `WallJoinGeometry` + `WallOpeningElement` producir regiones/segmentos de
   pared con huecos interrumpidos, jambas, frontera atribuida por `wallId`,
   planos de colocación de símbolo y diagnósticos, cumpliendo §3.3.1 y las
   decisiones aprobadas **D-H1** (rechazo de solapes/contigüidad irresoluble,
   sin unión booleana) y **D-H2** (visibilidad efectiva del hueco/capa controla
   símbolo y recorte). Debe ser determinista, con caché por revisión/nivel, sin
   mutar RAW_UNION ni el modelo, con fallback explícito si la derivación falla.
2. **Símbolos arquitectónicos derivados (F6.5+, `:geometry` puro):** puertas,
   ventanas, pilares, suelos, cubiertas y escaleras producen primitivas puras
   en mm (líneas, polilíneas, arcos, polígonos, puntos de anclaje de etiqueta)
   etiquetadas por rol gráfico. No se persisten ni se editan directamente; se
   regeneran desde el modelo. El símbolo inicial de puerta usa **D-B1 aprobada**
   (una hoja, `START`/`LEFT`, independiente de `referenceFace`, sin parámetros
   ni migración en el primer corte); las ventanas se rigen por **D-V1 aprobada**
   (existentes sin marco con símbolo simplificado; nuevas con marco válido).
3. **Resolutor de estilo puro (sin Android/Compose):** función determinista
   `elemento/vista derivada + rol + capa + material + estado → estilo
   efectivo` (color de trazo, token de grosor de papel, tipo de línea,
   relleno/trama/opacidad, imprimible, estado de interacción separado). Debe
   poder ejecutarse en pruebas JVM y ser consumido por Compose y por los
   escritores F6.12 sin duplicar reglas. Por **D-L1/T5 aprobadas**, los roles
   arquitectónicos prevalecen sobre `LayerElement.lineWidthMm`, que se aplica a
   geometría genérica o fallback; el resolutor puro vive en `:app`. Por
   **D-E1/T1 aprobadas**, la presentación en pantalla usa tokens dp/sp
   independientes del zoom y la geometría/símbolos quedan ligados a modelo y
   `Viewport`; sus valores están aprobados en §8.2.
4. **Proyección y escala:** contrato separado para pantalla (`Viewport`,
   `scalePxPerMm` + tokens dp/sp) y documento (`Escala 1:S` + unidades de
   papel), con `paperMm = modelMm / S`. La proyección no introduce geometría
   nueva ni cambia el modelo; los futuros exportadores consumen primitivas en
   mm y tokens de papel. Las decisiones **D-E1/T1** están aprobadas con
   valores concretos en §8.2.
5. **Persistencia:** ningún símbolo, estilo derivado, caché, vista o escala se
   persiste como geometría. **En F6.5.1.1 no se añaden parámetros ni migración
   para puertas (D-B1); sí se aprueba el esquema v4 mínimo T3 exclusivamente
   para `frameDepthMm: Double?` de ventana**, con migración v3→v4 que deja
   `null` en las ventanas existentes. Otros parámetros arquitectónicos
   (configuración editable de puertas, alféizar, etiqueta, material de pilar,
   etc.) se añadirán con DTOs/migraciones versionadas en su fase posterior,
   preservando el round-trip y la recuperación segura. Los ajustes de
   impresión/hoja de F6.12 se persistirán aparte y versionados cuando existan.
6. **Rendimiento y offline:** derivaciones y estilos se calculan una vez por
   revisión/ámbito y se reutilizan entre frames; sin librerías externas ni
   red; `:geometry` sigue puro y JTS encapsulado.

## 5. Criterios de aceptación gráfica para fases futuras

- **Paredes:** silueta RAW_UNION sin perfiles crudos superpuestos; fallback
  visible y diagnosticado; **la selección y el hit-test de la vista recortada
  usan la frontera derivada atribuida a la pared** (no `boundarySegmentsForWall`
  de RAW_UNION sin recortar ni perfil crudo); sin modificar contratos de
  unión/huecos/ejes.
- **Huecos (F6.5):** recorte solo con cobertura completa; sin recortes
  parciales ante uniones/límites/fallback; jambas y extremos sin doble
  contorno; slivers descartados según tolerancias; vacío con fondo de
  papel/máscara; diagnóstico visible; por **D-H1 aprobada**, rechazo en
  validación de solapes y contigüidad irresoluble sin unión booleana de
  huecos; por **D-H2 aprobada**, la visibilidad efectiva del hueco y su capa
  controla símbolo y recorte (capa bloqueada visible pero no editable);
  pruebas de uniones L/T/cruz, extremos, hueco junto a unión, fallback,
  contorno con agujeros, solapes rechazados y capas oculta/bloqueada.
- **Puertas/ventanas (F6.5/F6.5.1.1):** el hueco interrumpe relleno y contorno
  entre jambas; puerta inicial determinista de una hoja, bisagra `START` y giro
  `LEFT`, independiente de `referenceFace` (**D-B1 aprobada**), sin parámetros
  nuevos ni migración en el primer corte; ventanas existentes sin marco con
  símbolo simplificado sin inventar dimensiones y ventanas nuevas con marco
  válido (**D-V1 aprobada**); `referenceFace` separado de la orientación de
  apertura; split/reverse/move/rotate/mirror conservan la posición física del
  hueco (y del símbolo según el contrato de cada corte); sin geometrías ni
  etiquetas inventadas; capas ocultas/bloqueadas respetadas.
- **Pilares (F6.6):** sección real con `CUT_HEAVY` y relleno/material;
  independientes de RAW_UNION y de las primitivas de Dibujar.
- **Suelos/cubiertas (F6.7/F6.8):** rellenos/tramas suaves sin tapar muros;
  cubierta en planta de nivel en discontinuo y en plano dedicado con
  alero/cumbrera/pendientes; sin 3D.
- **Cotas (F6.10):** lineales/alineadas existentes sin regresión; angulares/
  radiales/diametrales con anclas explícitas, valor derivado en mm reales,
  estados `OK`/`ORPHANED`/`INVALID` y render coherente con §3.8.
- **Estilo/escala/exportación:** un mismo caso de prueba (paredes, huecos,
  cotas, capas/materiales) produce la misma semántica visual en pantalla,
  DXF, SVG y PDF; verificación de escala con barra de 1000 mm; por **D-E1
  aprobada**, tokens dp/sp independientes del zoom en pantalla y geometría
  ligada al modelo, con valores cuantitativos definidos y probados antes de
  implementar; por **D-L1 aprobada**, los roles prevalecen sobre
  `lineWidthMm` de capa (reservado a geometría genérica/fallback); sin
  capturas de Canvas; sin overlays de edición en la salida; offline y
  determinista.
- **Pruebas:** JVM puras para derivaciones/estilos/escala (sin Android);
  pruebas Compose/Robolectric para interacción y políticas de presentación;
  planos de referencia con casos límite (uniones, huecos junto a unión,
  fallback, capa oculta/bloqueada, selección múltiple); validación física en
  dispositivo cuando aplique. Sin evidencia de capturas como única prueba.

### 5.1 Primer y segundo cortes F6.5.1.1 y F6.5.1.2: cerrados y validados físicamente

> **Estado (2026-12-22):** las decisiones arquitectónicas de §6.0 y las
> decisiones técnicas T1–T7 de §8.10 están **aprobadas, implementadas y
> publicadas en `main` (`bc46f4d`)**, verificadas en CI oficial (run
> `50859480057`, APK `LaserPlan-debug` ID `17463114597`) y **validadas
> físicamente por el usuario; F6.5.1.1 cerrada**. **F6.5.1.2 está completada y
> cerrada**: publicada en `main` (`b7d7526`, documental `69ee2bf`), auditada
> **APTO** con observaciones menores no bloqueantes, CI oficial run
> `50915316938` (APK `LaserPlan-debug` ID `17488655167`) y validación física
> confirmada por el usuario (constancia 2026-12-22); contrato en §9. El resto
> de F6.5 no se inicia; F6.5 no cerrada. Este documento no autoriza por sí solo
> publicación, tags ni releases.

Alcance delimitado en §8.1: tokens/estilos dp/sp con D-E1 y D-L1 (T1/T5);
recorte derivado de huecos con D-H1 (rechazo atómico de solapes/contigüidad
irresoluble, sin unión booleana) y D-H2 (visibilidad efectiva controla símbolo
y recorte) (T2/T4); validación de huecos y rechazo en carga de proyectos
conflictivos; símbolos de `DOOR`/`PASSAGE` con D-B1; ventanas legacy
simplificadas y nuevas con marco válido D-V1 (T6) más v4 mínimo aprobado
(T3); selección/hit-test/vacío; pruebas y criterios de §8.9–§8.11. Las
exclusiones expresas (puertas editables, tipologías/etiquetas/alzados, cotas
F4 y primitivas sin migrar, exportación, listados, resto de F6.5 y cualquier
F6.5.4 futura) están en §8.1. La implementación local se realizó tras
autorización del usuario y se describe en §8 y en `docs/PROJECT_STATUS.md`.

## 6. Decisiones aprobadas, valores pendientes y fuera de alcance

### 6.0 Decisiones arquitectónicas aprobadas (2026-12-20)

Las seis decisiones siguientes sustituyen a los antiguos bloqueos y constituyen
acuerdos arquitectónicos vigentes para la especificación gráfica. **No están
implementadas** y **no autorizan por sí solas el inicio de F6.5.1.1**; los
valores cuantitativos y precisiones operativas se concretan y aprueban en
§8.2–§8.7 y se resumen en §8.10.

#### 6.1 D-B1 — Puertas: símbolo inicial determinista `[DECISIÓN APROBADA]`
- **Decisión aprobada:** el símbolo inicial de puerta del primer corte es una
  puerta batiente de **una hoja, bisagra en `START` y giro hacia `LEFT`**,
  definido en el marco local de la pared e **independiente de `referenceFace`**.
- **Restricciones aprobadas:** no añadir parámetros al modelo ni migración de
  persistencia para puertas en este primer corte; no hay configuración
  editable de bisagra/giro/hojas/tipología todavía. Esa configuración queda
  para una fase posterior. `referenceFace` conserva su uso de anclaje/etiqueta
  y `FlipOpeningFace` solo la invierte.
- **Fundamento:** proporciona un símbolo determinista y reproducible sin
  ampliar el esquema persistido; evita asociar la orientación de apertura a un
  dato que históricamente solo anclaba el hueco.

#### 6.2 D-L1 — Grosor de capa frente a roles `[DECISIÓN APROBADA]`
- **Decisión aprobada:** los **roles arquitectónicos prevalecen** sobre
  `LayerElement.lineWidthMm`. Este último se aplica a geometría genérica
  (segmentos, rectángulos, círculos, puntos) o como fallback cuando no hay rol
  arquitectónico.
- **Restricciones aprobadas:** no se redefine `LayerElement.lineWidthMm` en el
  modelo ni se añade persistencia; la decisión rige la resolución de estilo
  futura. En documento, la geometría genérica/fallback con `lineWidthMm` fuera
  de la serie ISO se cuantiza de forma documentada al exportar.
- **Fundamento:** salvaguarda la jerarquía corte/visto/anotación y evita que
  un ajuste de capa degrade el peso visual de muros, huecos y símbolos, a la
  vez que conserva `lineWidthMm` útil para geometría genérica y fallback.

#### 6.3 D-H1 — Huecos solapados o contiguos `[DECISIÓN APROBADA]`
- **Decisión aprobada:** rechazar los solapes y la contigüidad irresoluble
  durante la validación del primer corte F6.5. **No se introduce unión
  booleana de huecos.**
- **Restricciones aprobadas:** el rechazo será atómico y no alterará el modelo;
  la validación no debe sustituirse por una unión de huellas ni por recortes
  parciales. La definición operativa, tolerancia `1e-4 mm`, diagnóstico y
  rechazo en carga están aprobados en §8.4 (T2) y se probarán en F6.5.1.1 sin
  cambiar esta decisión.
- **Fundamento:** evita ambigüedad geométrica y símbolos solapados sin
  introducir una operación booleana nueva sobre huecos; mantiene la validación
  como frontera de integridad del plano.

#### 6.4 D-H2 — Visibilidad de huecos y capas `[DECISIÓN APROBADA]`
- **Decisión aprobada:** la visibilidad efectiva del hueco y su capa controla
  conjuntamente el símbolo y el recorte de pared. Un hueco o capa ocultos no
  generan ni símbolo ni recorte; una pared oculta no muestra pared, recorte ni
  símbolo. Una capa bloqueada sigue visible/dibujada, pero no es editable ni
  seleccionable.
- **Restricciones aprobadas:** se mantiene el contrato de `ElementStylePolicy`
  (lo oculto no participa en render/hit/RAW_UNION; lo bloqueado se dibuja pero
  no se edita). No se añade una bandera de presentación separada en este
  corte.
- **Fundamento:** coherencia con la política de visibilidad/bloqueo existente
  y ausencia de estados donde un hueco invisible modifique la geometría
  visible.

#### 6.5 D-E1 — Escalas y tokens de presentación `[DECISIÓN APROBADA]`
- **Decisión aprobada:** los **tokens de pantalla** (grosores, textos, trazos,
  flechas y tramas) se expresan en **dp/sp independientes del zoom** para
  presentación; la **geometría y los símbolos** permanecen vinculados al
  modelo y al `Viewport` (escalan con el zoom). En documento se conserva la
  separación `paperMm = modelMm / S` y los tokens de papel de §3.1.
- **Restricciones aprobadas:** los valores cuantitativos concretos (dp/sp,
  papel, trama, tintes, `ScreenMetrics`, sin LOD) están aprobados en §8.2
  (T1) y deberán probarse al implementar. No se simula escala de papel en
  pantalla; zoom y escala de impresión no alteran el modelo, valores de cota
  ni semántica de símbolos.
- **Fundamento:** separa de forma simple y predecible la geometría real de la
  anotación, conserva legibilidad al alejar y encaja con `fontScale` y con el
  render actual basado en px/sp.

#### 6.6 D-V1 — Ventanas sin marco y ventanas nuevas `[DECISIÓN APROBADA]`
- **Decisión aprobada:** las ventanas existentes sin marco conservan un
  símbolo simplificado, **sin inventar dimensiones**: jambas `CUT_HEAVY`, vacío
  de papel y una línea de vidrio centrada `ANNOTATION_FINE`, sin líneas de
  marco. Las ventanas nuevas requieren una definición válida del marco; no se
  inventa un default.
- **Restricciones aprobadas:** no se asignan valores constantes ni
  proporcionales de `frameDepthMm` a ventanas existentes; las ventanas nuevas
  exigen un marco válido `0 < frameDepthMm < wall.thicknessMm / 2` y UI de
  entrada/validación (T6), con esquema v4 mínimo `frameDepthMm: Double?` y
  migración v3→v4 con null para ventanas existentes (T3, §8.6–§8.7). La
  simplificación visual por legibilidad se rige por **D-E1/T1** sin alterar la
  semántica geométrica.
- **Fundamento:** evita inventar dimensiones constructivas en proyectos
  existentes y exige datos válidos solo cuando se crean ventanas nuevas.

### 6.7 Valores cuantitativos y precisiones operativas: decisiones aprobadas en §8

Los antiguos pendientes §6.7 (D-E1 cuantitativo, D-H1 operativo y D-V1 de
marco) quedan resueltos y **aprobados** en §8.3–§8.8 mediante las decisiones
T1–T7 (§8.10). No reabren las decisiones de §6.0; están cubiertos por la
matriz de pruebas de §8.11 y pendientes únicamente de implementación y
autorización posterior del usuario.

### 6.8 Decisiones diferidas (fuera de F6.5.1.1)

- **Preferencias de usuario** (tema, colores, grosor, visibilidad de etiquetas,
  unidades de presentación): diseño posterior; no se añaden ahora pantallas ni
  persistencia de ajustes.
- **SNAP configurable:** el comportamiento del editor heredado dentro de F6.5
  no cambia. La ruta BIM independiente implementó Snap/GRID/ORTO en BIM-2.1
  sobre `BimDocument`; no implica que las primitivas gráficas heredadas se
  conviertan en elementos constructivos ni reabre los contratos F6.5.
- **Línea de ubicación de paredes** (eje/cara izquierda/cara derecha): el
  modelo actual usa eje central y caras derivadas; no se modifica ni se elige
  aquí la futura ubicación de trazado.
- **Configuración editable de puertas y parámetros posteriores F6.5:** bisagra,
  giro, hojas, tipologías adicionales (doble hoja, corredera, plegable,
  vaivén, etc.), etiquetas y sus esquemas de persistencia se concretarán en
  fases posteriores; **no se añaden parámetros de puerta ni migración de
  puertas en F6.5.1.1** (D-B1); el único cambio de esquema aprobado en este
  corte es v4 para `frameDepthMm` de ventana (T3).
- **Alféizar por encima del plano de corte, divisiones/hojas de ventana y
  correderas dobles:** ampliación progresiva en F6.5.
- **Estilos configurables/plantillas de impresión:** estilos por capa/
  material, tramas personalizadas, orden de capas y linetypes ampliados;
  tema oscuro y alto contraste.
- **Cotas angulares/radiales/diametrales:** anclas explícitas y estados se
  implementan en F6.10.
- **Composición de hoja F6.12:** tamaños A2/A1, plantillas de cajetín,
  leyendas automáticas, numeración, norte/barra de escala y paginación se
  detallan en F6.12; aquí solo se fija el contrato visual.
- **LOD/colisión automática de textos** y simplificación de tramas a escalas
  pequeñas: política posterior; no debe ocultar información sin criterio
  explícito.
- **3D, BIM, cálculos de ingeniería, DWG nativo y edición bidireccional CAD:**
  fuera de alcance permanente de F6.

## 7. Referencias consultadas

Referencias de convenciones consolidadas (documentación pública; no se copian
normas ni se reclama certificación):

- **ISO 128-2** (líneas: tipos, grosores y proporciones; p. ej. serie
  0,13–1,00 mm y trazos discontinuos 12d/3d). Consulta de síntesis:
  <https://isogram.design/guides/line-thickness-technical-drawing> y
  <https://draftingaxis.com/line-types>.
- **ISO 129-1:2018** (Technical product documentation — Presentation of
  dimensions and tolerances — General principles; notas sobre dibujo de
  construcción en ISO 6284): <https://www.iso.org/standard/64007.html>.
- **ISO 7519:1991 / ISO 7519:2024** (Technical drawings — Construction
  drawings — General principles of presentation for general arrangement and
  assembly drawings; representación simplificada de puertas y ventanas):
  <https://www.iso.org/standard/14288.html> y
  <https://www.iso.org/obp/ui#iso:std:iso:7519:en>.
- **ISO 3098** (rotulación técnica: alturas normalizadas de caracteres).
- **Práctica arquitectónica de planos** (jerarquía corte/visto/por encima del
  corte, poché de muros y pilares, símbolos de hoja/arco de puerta,
  marco/vidrio de ventana): <https://www.pirros.com/blog/floor-plan-symbols>,
  <https://learnarchitecture.net/articles/39292-architectural-line-weights>.
- **ISO 5457 / práctica de hojas de dibujo:** marco, cajetín, composición de
  pliego (detalle operativo en F6.12).

Las fuentes web y fichas de consulta utilizadas durante el diseño son
referencias de apoyo; los valores concretos de LaserPlan (tokens de grosor,
paleta, paso de trama, separación de niveles, escalas admitidas y flujo
LOD/exportación) son decisiones propias y están definidos/aprobados en §8
(T1–T7). Las decisiones de §6.0 y §8.10 están aprobadas como acuerdos de
diseño, pero **no son implementación ni autorización de F6.5.1.1**; la
ejecución requiere autorización posterior expresa del usuario.

## 8. Diseño técnico cerrado de F6.5.1.1 (Etapa A)

> **Estado:** contrato técnico de diseño **aprobado** (T1–T7) e
> **implementado y publicado en `main` (`bc46f4d`) el 2026-12-21**, con CI
> oficial verde (run `50859480057`, APK `LaserPlan-debug` ID `17463114597`
> verificado) y **validación física del usuario confirmada; F6.5.1.1 cerrada**.
> Los contratos marcados `[DECISIÓN APROBADA]` en este capítulo están
> aprobados por el usuario y se conservan sin cambios de alcance; las
> decisiones de §6.0 (D-B1/D-L1/D-H1/D-H2/D-E1/D-V1) permanecen intactas. La
> subfase siguiente, **F6.5.1.2**, se documenta en §9 y está **completada y
> cerrada**: publicada en `main` (`b7d7526`, documental `69ee2bf`), auditada
> APTO con observaciones menores no bloqueantes, CI oficial run `50915316938` y
> validación física confirmada por el usuario (constancia 2026-12-22).

### 8.1 Alcance de F6.5.1.1, exclusiones y relación con el resto de F6.5

**Incluido en F6.5.1.1:**
- Validación atómica D-H1 de solapes/contigüidad irresoluble de huecos en la
  misma pared/nivel (sin unión booleana de huecos), con compatibilidad definida
  para proyectos existentes (§8.4).
- Vista derivada pura en `:geometry` del recorte de huecos sobre RAW_UNION,
  con cobertura completa, jambas, slivers, fallback/diagnósticos, frontera
  derivada atribuida y caché por revisión/nivel (§8.3).
- Composición de render del vacío, orden de dibujo y actualización coordinada
  de selección/hit-test para consumir la vista recortada (§8.3.4).
- Resolutor de estilo puro y tokens de presentación dp/sp, densidad,
  fontScale, roles D-L1, materiales/tramas y estados de interacción (§8.2).
- Símbolo de puerta `DOOR` D-B1 (una hoja, bisagra `START`, giro `LEFT`,
  independiente de `referenceFace`, sin parámetros nuevos de puerta ni
  migración de puertas) y `PASSAGE` sin hoja/arco/marco (§8.5).
- Símbolo simplificado de ventanas existentes sin marco y definición/validación
  de marco para ventanas nuevas D-V1 (T6); esquema de persistencia v4 mínimo
  aprobado para `frameDepthMm: Double?` y migración v3→v4 con null para
  ventanas existentes (T3, §8.6–§8.7).
- Pruebas y criterios de aceptación de §8.9 y matriz de §8.11; CI oficial y
  validación física en la implementación futura.

**Excluido expresamente de F6.5.1.1 (resto de F6.5 y fases posteriores):**
- Configuración editable de puertas (bisagra, giro, número de hojas, doble
  hoja, corredera, plegable, vaivén, otras tipologías) y cualquier parámetro o
  migración de puertas (D-B1).
- Etiquetas/designaciones de huecos, alféizar, altura de dintel, división de
  hojas/marcos múltiples, correderas de ventana, política de alféizar sobre el
  plano de corte y listado de puertas/ventanas.
- Persistencia de parámetros arquitectónicos distintos de `frameDepthMm` de
  ventana; no se requiere v4 para puertas ni para otras entidades.
- Migración de las cotas F4 y de las **primitivas genéricas** (segmentos,
  rectángulos, círculos, puntos) al resolutor de tokens; conservan su render
  actual y quedan fuera del resolutor en F6.5.1.1 (T5, §8.2.4).
- Suelos, cubiertas, pilares, escaleras, mediciones/BLE, listados/informes,
  exportación DXF/SVG/PDF, preferencias, SNAP configurable, línea de ubicación
  de paredes, tema oscuro y 3D.
- No existe una fase `F6.5.4` definida en `PLAN_EDITOR_2D.md`; cualquier
  subfase futura del resto de F6.5 queda fuera de F6.5.1.1. **La nomenclatura
  definitiva es `F6.5.1.1`** (primer corte de F6.5.1); no se usa
  `F6.5.1.1.1` (T7).

### 8.2 Contratos de tokens gráficos, densidad, zoom, legibilidad y estilos

#### 8.2.1 Separación de espacios y unidades
- **Geometría:** modelos, símbolos y primitivas en **mm reales**; se proyectan
  a pantalla mediante `Viewport` (`px = mm * scalePxPerMm`, con Y invertida).
  El zoom cambia solo la proyección geométrica; no cambia tokens, modelo,
  topología, selección ni medidas.
- **Tokens de pantalla (T1 aprobada):** valores en **dp** (trazos, radios,
  ticks, tramas) o **sp** (textos), independientes del zoom. El resolutor puro
  devuelve valores semánticos en dp/sp; la capa de presentación los convierte
  a px con `ScreenMetrics(densityPxPerDp, fontScale)`:
  - `px = dp * densityPxPerDp`
  - `px = sp * densityPxPerDp * fontScale`
  - densidad/fontScale no finitos o `<= 0` se sanean a `1.0` (determinista).
  - En Compose se obtienen de `LocalDensity.current` (`density` y `fontScale`)
    y se pasan a la política/Canvas; no se persisten. `EditorUiState` ya
    dispone de `densityPxPerDp` para interacción; la implementación futura
    deberá disponer también de `fontScale` sin convertirlo en estado de modelo.
- **Tokens de papel:** valores en mm de papel para documento (F6.12):
  `paperMm = modelMm / S`; los símbolos escalan con `1/S`, mientras los
  tokens de papel (grosor, texto, ticks, trama) son constantes en papel.
  F6.5.1.1 no implementa exportación documental, pero el resolutor de tokens
  debe exponer estos valores y sus pruebas JVM para evitar divergencia futura.
- **Sin LOD en F6.5.1.1 (T1 aprobada):** no se ocultan textos, etiquetas ni
  tramas por zoom; las tramas de pantalla usan paso fijo dp y los textos sp.
  El LOD automático de textos/tramas en escalas reducidas queda para una fase
  posterior (F6.12/resto de F6.5); no se define umbral numérico de LOD porque
  no se aplica en este corte.

#### 8.2.2 Tokens cuantitativos aprobados (T1) `[DECISIÓN APROBADA]`

| Token | Valor en pantalla | Valor en papel (F6.12) | Uso |
|---|---|---|---|
| `CUT_HEAVY` | 2,0 dp continuo | 0,50 mm | Contorno de pared recortada, jambas, pilares cortados |
| `OBJECT_MEDIUM` | 1,5 dp continuo | 0,35 mm | Hoja de puerta, marco de ventana, elementos vistos |
| `ANNOTATION_FINE` | 1,0 dp continuo | 0,18 mm | Arco de giro, vidrio, líneas/auxiliares de cota, líderes |
| `AUX_FINE` | 0,75 dp continuo/cadena | 0,13 mm | Ejes auxiliares, detalles menores |
| `GRID` | 1,0 dp continuo | no se imprime | Rejilla de editor (`grid` #E0E0E0) |
| `HIDDEN_ABOVE` | 1,0 dp discontinuo 4/3 dp | 0,18–0,25 mm discontinuo | Elementos ocultos o por encima del corte |
| `PREVIEW` | 1,5 dp discontinuo 6/4 dp | 0,25 mm discontinuo | Borradores y previsualizaciones |
| `FALLBACK_DIAG` | 2,0 dp discontinuo 6/4 dp | 0,25–0,35 mm discontinuo | Fallback RAW_UNION/recorte y diagnóstico |
| `SELECTION` | 2,5 dp continuo | no se imprime | Halo de selección de pared/hueco/elemento |
| `GRIP` | radio 6,0 dp, trazo 1,5 dp | no se imprime | Grips de selección/arrastre |
| `TEXT_ROOM_LABEL` | 14,0 sp, negrita | 3,5–5,0 mm | Número de habitación |
| `TEXT_LABEL` | 11,0 sp | 2,5–3,5 mm | Etiquetas/notas/labels de borrador |
| `TEXT_DIMENSION` | 11,0 sp (reservado; F4 no migra en F6.5.1.1) | 2,5 mm | Texto de cotas |
| `HATCH_SCREEN` | paso 8,0 dp a 45°, trazo 0,75 dp | paso 2,0 mm, trazo 0,13 mm | Trama de material en pantalla/papel |
| `MATERIAL_NONE_TINT` | color de material con alfa `0x40` (25 %) sobre poché neutro | mismo criterio en papel | Material con `MaterialPattern.NONE` |
| `ROOM_FILL` | `0x148AB4F5` (20 % alpha aprox.) | según F6.12 | Veladura de habitación |
| `WALL_POCHE` | `cutFillNeutral` `0xFFDDE3E6` | idem | Poché de pared sin material |

- **Geometría genérica y `LayerElement.lineWidthMm` (D-L1/T5 aprobadas):**
  el contrato del resolutor para geometría genérica (segmentos, rectángulos,
  círculos, puntos) o fallback sin rol arquitectónico es
  `strokeDp = clamp((lineWidthMm / 0.25) * 1.0, 0.75, 4.0)`. Sin capa, valor
  por defecto `1.0 dp`. Los roles arquitectónicos de la tabla **no** usan
  `lineWidthMm` de capa. **En F6.5.1.1 no se migran las primitivas genéricas
  al resolutor**: conservan su render actual y la fórmula/clamp anteriores
  quedan como contrato aprobado para la migración futura. El color de trazo
  de un elemento es el de su capa si existe, o `ink`/`inkSecondary` del tema
  si no; el material no cambia el color de la silueta de pared, pero sí el
  relleno/trama y la hoja/marco de huecos según §8.2.3.
- **Límites de legibilidad:** los valores de la tabla son los mínimos
  operativos de F6.5.1.1; no hay factor de zoom en su cálculo. Los textos
  respetan `fontScale` y el sistema de accesibilidad ya existente; no se
  reduce tipografía por debajo de `TEXT_LABEL`/`TEXT_DIMENSION` en este corte.
  Los tokens de papel propuestos de §3.1 se mantienen como contrato futuro
  cuantificado para F6.12 y se prueban en el resolutor puro.
- **Trazos/patrones:** los patrones discontinuos se expresan en dp (pantalla)
  y mm de papel (documento); no se derivan del zoom. Un trazo de ancho 0 dp o
  negativo se rechaza en el resolutor; los valores se sanean según contrato.

#### 8.2.3 Rellenos, tramas y materiales (T1 aprobada) `[DECISIÓN APROBADA]`
- Poché base de pared/pilar: `WALL_POCHE`; si hay material:
  - `NONE`: poché neutro + tinte del color de material con alfa `0x40` (sin
    líneas de trama).
  - `SOLID`: relleno sólido del color de material.
  - `DIAGONAL_HATCH` / `CROSS_HATCH` / `DOTS`: poché neutro + líneas/puntos en
    color de material con `HATCH_SCREEN`/`HATCH_PAPER` (45°, paso 8 dp / 2 mm;
    `CROSS_HATCH` añade el giro a −45°; `DOTS` retícula con el mismo paso).
- Las tramas se recortan al polígono derivado de la pared recortada; nunca
  cubren huecos ni el vacío de puerta/ventana. El contorno se dibuja encima.
- Huecos: material del hueco colorea hoja/marco si existe; en ventana
  simplificada sin marco (legacy) el material no inventa marco ni se aplica al
  vidrio: este usa `inkSecondary`. El arco de giro usa `inkSecondary`; hoja de
  puerta usa material si existe, si no color de capa/tinta.
- Habitaciones: `ROOM_FILL`; nunca cubren el vacío de huecos (ver §8.3.4).

#### 8.2.4 Resolutor de estilo puro (contrato aprobado T5) `[DECISIÓN APROBADA]`
- **Ubicación:** capa pura Kotlin/JVM en `:app` (sin imports Android/Compose;
  tampoco se añaden tipos de estilo a `:geometry`). Se aprueba el paquete
  puro `editor/graphics` con tipos conceptuales:
  - `ScreenMetrics(densityPxPerDp: Double, fontScale: Double)` con saneado.
  - `GraphicsRole` (tokens de §8.2.2) y `LinePattern` (CONTINUOUS, DASHED,
    CHAIN, PATTERN).
  - `GraphicStyle` (rol, colorARGB, `strokeDp`/`paperMm`, patrón, relleno/
    patrón/alfa, `printEnabled`, token de texto sp/mm, `overlay` separado).
  - `GraphicStyleResolver.resolve(role, layer, material, state, metrics)`
    determinista y sin estado; `state` normal/selected/preview/fallback/
    locked; la selección/preview/diagnóstico se resuelven como overlay
    posterior y no se persisten ni exportan.
  - Precedencia: visibilidad/bloqueo (`ElementStylePolicy`) → rol
    arquitectónico vs genérico (D-L1) → material en relleno/hoja/marco →
    capa (color/`printEnabled`/`lineWidthMm` genérico) → tema.
- **Integración en F6.5.1.1 (T5 aprobada):** el Canvas Compose consumirá el
  resolutor para muros, recorte, huecos/símbolos, rellenos, rejilla, estados
  de selección/preview/fallback y diagnóstico. **No se migran en F6.5.1.1 las
  cotas F4 ni las primitivas genéricas**: `EditorDimensionRenderPolicy` y
  `EditorPrimitiveRenderPolicy` con su render actual quedan fuera del
  resolutor y conservan sus valores aprobados y pruebas; el clamp
  0,75–4,0 dp y la fórmula de `LayerElement.lineWidthMm` quedan definidos
  como contrato para su migración futura. Las pruebas JVM del resolutor
  cubrirán ambos espacios (pantalla y papel) para que la futura exportación no
  duplique reglas.

### 8.3 Contrato de la vista derivada de recorte de huecos (`:geometry` puro)

#### 8.3.1 Estructura derivada aprobada (T4) `[DECISIÓN APROBADA]`
Contrato conceptual inmutable, nunca persistido, en `:geometry`:
- `WallCutGeometry` con `isFallback`, `outlines: List<WallCutOutline>`,
  `openings: List<OpeningCut>`, `diagnostics` y
  `boundaryLoops: List<BoundaryLoop>` (frontera visible de la unión recortada:
  exteriores y agujeros con `wallIds` propietarios, **sin interfaces internas
  entre regiones propietarias**; en fallback conserva la frontera RAW_UNION o
  los perfiles crudos de respaldo).
- `WallCutOutline(wallId, polygons)` reutilizando `WallPolygon`/`WallOutline`
  (multipolígono con agujeros, propietario único).
- `OpeningCut(wallId, openingId, applied: Boolean, jambSegments: List<Segment>,
  reason: String?)`.
- Consulta de frontera: `cutBoundarySegmentsForWall(wallId): List<Segment>`
  (solo tramos de `boundaryLoops` atribuidos a la pared por la frontera de su
  región recortada, más jambas de huecos aplicados deduplicadas; nunca el
  contorno crudo del propietario ni interfaces internas); `cutOutlineFor(wallId)`.
- Caché por **revisión del modelo + nivel activo/ámbito de snapshot visible**;
  se invalida con cualquier cambio de revisión (incluidos catálogos/capas) y
  nunca asocia geometría antigua a una revisión nueva. La vista se construye
  a partir del `WallJoinResult` y del snapshot visible efectivo; no muta
  `GeometryModel`, `WallOpeningElement`, `WallElement` ni `WallJoinGeometry`.

#### 8.3.2 Algoritmo y reglas de tolerancia (T4 aprobada) `[DECISIÓN APROBADA]`
1. **Entrada:** snapshot efectivamente visible (D-H2), `WallJoinResult` de la
   misma revisión/nivel y huecos visibles. El resolutor puro no conoce los
   catálogos de capas ni de niveles: el llamante debe pre-filtrar con
   `ElementStylePolicy.visibleElements` (precondicionado documentado y probado;
   las capas bloqueadas siguen siendo visibles para recorte/render y solo se
   excluyen de la interacción). Si `WallJoinResult` es `Failure` o
   `isFallback`, la vista conserva el fallback RAW_UNION, no aplica recortes y
   propaga diagnósticos con `isFallback=true`.
2. **Huella común:** compartir la función de huella de
   `WallJoinResolver.openingFootprint` (misma semántica: `placement` ×
   `±thickness/2` normalizado; no duplicar fórmulas). La función podrá
   extraerse a una utilidad interna/pública compartida en la implementación
   futura, sin cambiar RAW_UNION.
3. **Cobertura completa:** para cada hueco visible y válido, con
   `JOIN_OPENING_COVERAGE_EPSILON = 1e-6`:
   - calcular área de intersección entre huella y regiones propietarias de su
     pared (misma lógica de cobertura que RAW_UNION);
   - recortar solo si `coverage >= 1 - JOIN_OPENING_COVERAGE_EPSILON` y la
     huella no intersecta regiones propietarias de otra pared;
   - si `OPENING_NEAR_JOIN` por cobertura está presente, o si el hueco es
     inválido/fuera de pared/ambiguo, **no se recorta parcialmente**: se
     conserva la región RAW_UNION de esa pared, `applied=false`, con
     diagnóstico y banner; otros huecos válidos y disjuntos pueden recortarse
     de forma independiente.
   - **Criterio de núcleo de unión:** `WallJoinGeometry` no expone el núcleo
     como entidad separada; en F6.5.1.1 la condición operativa es cobertura
     completa en la región propietaria (que incluye el núcleo) y ausencia de
     diagnóstico de cobertura. No se inventa una segunda comprobación de
     núcleo; si en el futuro se expone esa entidad, podrá añadirse. Se
     mantiene `minimumOpeningClearanceMm = 0` por defecto (sin nuevo umbral de
     holgura en F6.5.1.1); si se configura `> 0` y se emite
     `OPENING_NEAR_JOIN`, el hueco no se recorta.
   - Los huecos solapados/contiguos irresolubles ya fueron rechazados por
     D-H1 (§8.4). Si una snapshot sintética no validada contiene conflicto, la
     vista no aplica unión booleana: marca `applied=false`/diagnóstico de
     conflicto y fallback determinista, sin mutar el modelo.
4. **Sustracción:** para cada pared, restar las huellas válidas disjuntas de
   sus regiones propietarias mediante una operación de **diferencia booleana
   pared–huella** interna en el adaptador JTS encapsulado (sin exponer tipos
   JTS fuera de `:geometry`), o implementación pura equivalente si se decide;
   validar salida con `isValid`, normalizar orientación CCW/CW y devolver
   `WallPolygon`s. Esta diferencia pared–huella es la única operación booleana
   permitida en el recorte: **queda prohibida la unión booleana de huellas
   entre huecos** (D-H1). No se altera `WallJoinGeometry` almacenado en caché.
5. **Slivers y degenerados (T4 aprobada):** eliminar aristas/anillos
   con longitud `<= GeometryTolerances.JOIN_BOUNDARY_MATCH_MM` (1e-4 mm) y
   polígonos con área `<= CUTOUT_SLIVER_AREA_MM2 = 1e-4 mm²` (nueva constante
   centralizada aprobada en `GeometryTolerances` para la implementación
   futura); descartar anillos nulos tras normalizar. Los umbrales deben
   probarse en casos borde; no se permiten polígonos inválidos ni loops de
   área cero.
6. **Extremos y jambas:** con `offset = 0` o `offset + width = length`
   (permitido por `isWithinWall`), la jamba coincide con el extremo de pared y
   se dibuja una sola línea; deduplicar segmentos coincidentes dentro de
   `JOIN_BOUNDARY_MATCH_MM`. Si el recorte deja la pared sin región visible,
   `WallCutOutline` conserva la pared con `polygons=[]` y diagnóstico
   `EMPTY_WALL_REGION`/`CUTOUT_EMPTY_REGION`; no se dibuja perfil crudo y
   `cutBoundarySegmentsForWall` devuelve lista vacía (las jambas del hueco que
   la vació permanecen en `OpeningCut.jambSegments` para selección/resaltado
   del hueco).
7. **Fallback:** si la diferencia falla, produce geometría inválida o la
   salida no supera validación, devolver para esa pared/ámbito la geometría
   RAW_UNION sin recorte, `isFallback=true`, diagnóstico determinista y
   visualización roja discontinua + banner; nunca parcial ni silenciosa. El
   relleno de diagnóstico del fallback usa regla `NON_ZERO` para que los
   perfiles crudos solapados en uniones L/T no dejen huecos (la vista recortada
   normal conserva `EVEN_ODD` para multipolígonos con agujeros). El modelo y el
   historial no cambian.
8. **Sin boolean union de huecos:** cualquier solape/contigüidad queda
   rechazado por D-H1; la vista de recorte no implementa unión booleana de
   huellas. La frontera visible de la **unión recortada** se deriva en el
   adaptador JTS encapsulado (`cutUnionBoundaryRings`) solo cuando hay recortes
   aplicados; sin recortes se reutiliza `baseGeometry.boundaryLoops`. Si la
   derivación falla o deja segmentos sin propietario se degrada a fallback
   determinista con diagnóstico (`CUTOUT_FAILED`/`UNATTRIBUTED_BOUNDARY`) sin
   mutar el modelo ni RAW_UNION.

#### 8.3.3 Diagnósticos aprobados
Se conservan todos los diagnósticos RAW_UNION existentes y se añadirán en la
implementación futura los específicos de recorte con códigos deterministas
aprobados: `CUTOUT_OPENING_NOT_CONTAINED` (cobertura insuficiente),
`CUTOUT_CONFLICT` (snapshot sintética con solape/contigüidad),
`CUTOUT_FAILED` (diferencia/validación fallida), `CUTOUT_EMPTY_REGION` (pared
sin región tras recorte). Los mensajes visibles se localizan vía
`EditorMessage`/`strings.xml`; el banner de error/aviso mantiene accesibilidad
`liveRegion` existente y conserva detalle técnico expandible. No se eliminan
diagnósticos RAW_UNION ni se oculta el fallback.

#### 8.3.4 Selección, hit-test, composición del vacío y visibilidad
- **Frontera derivada:** `WallCutGeometry.cutBoundarySegmentsForWall` es la
  fuente única para render (normal y fallback), selección/resaltado de pared y
  referencias de snapping/previsualización; `boundarySegmentsForWall` de
  `WallJoinGeometry` permanece como contrato RAW_UNION sin recortar. La
  frontera recortada excluye expresamente las interfaces internas entre
  regiones propietarias (uniones L/T/cruz/oblicuas), conserva exteriores y
  agujeros visibles y atribuye cada tramo a sus `wallId`; las jambas de huecos
  aplicados se incluyen deduplicadas. La selección de pared resalta solo esa
  frontera recortada atribuida (sin tramos eliminados ni perfil crudo).
- **Hit-test:** `HitTester` dispondrá de variante/overload que consume la
  vista recortada para `hitWall` (misma prioridad y desempate actuales:
  vértice > hueco > dimensión > pared > círculo > rectángulo > segmento >
  habitación). `hitOpening` mantiene el criterio actual sobre `placement`
  (distancia al segmento de eje con tolerancia de interacción); el resaltado
  de hueco seleccionado dibuja el símbolo derivado (hoja/arco o marco/vidrio)
  y las jambas de su recorte, sin inventar hit areas fuera de `placement`.
  Si el mueble/símbolo se dibuja fuera de la pared (hoja/arco), no amplía el
  área de golpe en F6.5.1.1; se revisará en fase posterior si producto lo
  requiere.
- **Visibilidad D-H2:** la vista derivada y el hit-test consumen snapshots
  coherentes con la visibilidad efectiva (`planSnapshot`/`interactiveSnapshot`
  según `ElementStylePolicy`): hueco/capa ocultos no generan recorte ni
  símbolo; pared oculta no muestra pared/recorte/símbolo; capa bloqueada
  genera recorte y símbolo visibles pero excluidos de hit/selección/edición.
  El resolutor puro filtra `visible` de pared/hueco pero no conoce capas: el
  precondicionado de snapshot efectivamente visible se documenta y prueba en
  `:geometry`. La caché se invalida por revisión (incluye cambios de
  catálogos/capas); bajo contención sostenida devuelve un cómputo no cacheado
  sin asociar geometría a una revisión distinta.
- **Composición del vacío:** dentro del hueco válido no debe verse el relleno
  de habitación/suelo ni la trama de pared. Orden visual contrato:
  1) fondo de papel; 2) rellenos de habitaciones/suelos; 3) máscara de vacío
  de huecos con color de fondo (tapa rellenos inferiores); 4) rejilla de
  pantalla (visible también dentro del vacío si está activada); 5) relleno y
  contorno de pared recortada (fallback con relleno `NON_ZERO` sobre perfiles
  crudos solapados); 6) símbolos de puerta/ventana; 7) primitivas
  genéricas; 8) cotas/textos/etiquetas; 9) overlays de interacción. El orden
  exacto de implementación debe conservar estas invariantes y probarse; la
  máscara y la rejilla no se exportan como geometría ni se persisten.

### 8.4 D-H1: validación de huecos solapados/contiguos (T2 aprobada) `[DECISIÓN APROBADA]`

- **Ámbito:** huecos de la misma pared y mismo nivel; se validan todos los
  huecos del modelo con independencia de visibilidad/capa bloqueada (la
  integridad del modelo no depende de la presentación). Dos huecos en paredes
  distintas no se comparan por intervalos; las uniones se rigen por RAW_UNION.
- **Definición operativa aprobada:** ordenar los huecos por
  `offsetFromStartMm`; para cada par consecutivo en la misma pared, considerar
  conflicto si
  `siguiente.offsetFromStartMm - (anterior.offset + anterior.widthMm) <=
  JOIN_BOUNDARY_MATCH_MM` (`1e-4 mm`). Esto cubre solapes (diferencia
  negativa), contacto exacto (0) y separación irresoluble menor o igual a la
  tolerancia de coincidencia de frontera. Un hueco que contiene a otro también
  queda rechazado. Huecos separados por `> 1e-4 mm` se admiten (el hueco de
  pared resultante podrá ser descartado como sliver por §8.3.2 si procede).
- **Momento de validación:** en `FloorPlan.validatePlan` (ruta autoritativa de
  transacciones y carga), con comprobación temprana en `addOpening` y en los
  casos de uso de edición/transformación para mensaje claro; toda operación
  rechazada es atómica, no muta modelo ni historial y no deja cambios
  parciales. Se añadirá un error localizado (p. ej.
  `error_overlapping_openings`) con detalle técnico de IDs/intervalos.
- **Sin unión booleana:** no se fusionan, recortan ni desplazan huecos
  automáticamente; la operación se rechaza. El umbral de 1e-4 mm (1 µm) es
  deliberadamente estricto; incluye coincidencia exacta y error numérico, de
  modo que una separación `= 1e-4 mm` se rechaza y solo `> 1e-4 mm` se admite.
- **Compatibilidad de proyectos existentes (T2 aprobada):** al cargar un
  proyecto v1/v2/v3/v4 se aplica la misma validación. Un proyecto legado con
  huecos solapados/contiguos irresolubles se rechaza en carga con
  `PlanValidationException` y mensaje comprensible, sin modificar ni borrar el
  archivo ni el proyecto activo. No hay reparación automática ni modo de
  compatibilidad alternativo.
- **Pruebas:** creación/edición de ancho/offset, movimiento/dividido/inversión
  de pared, transformación/copia, huecos ocultos/en capa bloqueada, diferentes
  paredes/niveles, límites `gap = 1e-4 mm` y `gap = 1e-4 + ε`, atomicidad y
  rollback, carga de proyecto persistido conflictivo sin alterar archivos.

### 8.5 Puertas: contrato geométrico D-B1 `[DECISIÓN APROBADA]`

- **Marco local:** `u = PlanGeometry.direction(wall)` (start→end),
  `n = PlanGeometry.leftNormal(wall)` (normal izquierda, cara `LEFT`
  positiva). `S = placement.start`, `E = placement.end`, `W = widthMm`
  (distancia entre jambas; sin marco en este corte).
- **Jambas:** planos perpendiculares a `u` en `S` y `E`, atravesando
  `±thickness/2`; se dibujan como parte de la frontera recortada
  (`CUT_HEAVY`).
- **Puerta `DOOR` (una hoja, `START`/`LEFT`):**
  - pivote `P = S + n * (wall.thicknessMm / 2)` (intersección del plano de
    jamba `START` con la cara `LEFT`; `PlanGeometry.facePoint(wall, S, LEFT)`);
  - hoja cerrada: segmento `P → P + u * W` (sobre la cara `LEFT`, hacia la
    jamba `END`);
  - hoja abierta a 90°: segmento `P → P + n * W` (hacia el lado `LEFT`);
  - arco de giro: cuarto de círculo centrado en `P`, radio `W`, desde
    `P + u * W` (hoja cerrada) hasta `P + n * W` (hoja abierta), en sentido
    antihorario `u→n`;
  - hoja `OBJECT_MEDIUM` (color de material del hueco si existe, si no color
    de capa/tinta); arco `ANNOTATION_FINE` color `inkSecondary`; vacío de
    hueco con fondo de papel/máscara;
  - `referenceFace` no interviene: `DOOR` con `referenceFace=LEFT` o `RIGHT`,
    o tras `FlipOpeningFace`, produce el mismo símbolo; no se añaden campos ni
    migración de puertas.
- **`PASSAGE`:** sin hoja, arco ni marco; solo hueco recortado con jambas
  `CUT_HEAVY` y vacío de papel.
- **Transformaciones:** el símbolo se deriva del marco local actual de la
  pared. `reverseWall` invierte `u`, recomputa offset y `referenceFace`; como
  no hay parámetros persistidos de bisagra/giro, el símbolo resultante aplica
  de nuevo `START`/`LEFT` sobre la pared invertida (consecuencia documentada
  del primer corte). Mover/girar/copiar transforman la geometría y el símbolo
  se regenera; `splitWall` reasigna el hueco al tramo que contiene su posición
  física; simetría refleja la pared y el símbolo se regenera. La conservación
  física configurable de bisagra/giro queda para la fase editable posterior.
- **Alcance:** no se implementan doble hoja, corredera, otras tipologías,
  etiquetas, marcos de puerta ni listados en F6.5.1.1.
- **Hit/selección:** `hitOpening` sobre `placement` (sin ampliar a hoja/arco);
  la selección resalta el símbolo derivado y las jambas; el overlay de selección
  no es geometría persistente.

### 8.6 Ventanas: contrato de símbolo, marco y validación D-V1 `[DECISIÓN APROBADA]`

- **Marco local y vacío:** mismo `(u, n)` y `placement` que las puertas. El
  hueco es el rectángulo entre jambas y todo el espesor; jambas `CUT_HEAVY`;
  recorte y vacío según §8.3; sin duplicar contorno/relleno de pared.
- **Ventana existente sin marco (`WINDOW` con `frameDepthMm == null`):**
  símbolo simplificado sin inventar dimensiones: jambas `CUT_HEAVY`, vacío de
  papel y una línea de vidrio centrada en el eje (`n = 0`) de `S` a `E`,
  `ANNOTATION_FINE` color `inkSecondary`. No se dibujan líneas de marco; el
  material del hueco no inventa marco ni dimensión (el vidrio mantiene
  `inkSecondary`).
- **Ventana nueva con marco (`WINDOW` con `frameDepthMm != null`):**
  `frameDepthMm` es un parámetro del hueco en mm (profundidad medida desde
  cada cara de pared hacia el eje). Validación obligatoria:
  `frameDepthMm` finito y `0 < frameDepthMm < wall.thicknessMm / 2`; si no se
  cumple, la creación/edición se rechaza atómicamente y no se persiste. No se
  asigna valor por defecto ni se deriva proporcionalmente. Líneas de marco
  paralelas a `u` a distancia `wall.thicknessMm/2 - frameDepthMm` desde el eje
  (una por lado), de `S` a `E`, con `OBJECT_MEDIUM` (color de material si
  existe, si no capa/tinta); vidrio centrado en el eje `n=0`,
  `ANNOTATION_FINE`/`inkSecondary`; sin líneas fuera del hueco. Material del
  hueco se aplica al marco, no al vacío.
- **Nuevas ventanas y UI:** la creación de una `WINDOW` nueva exige introducir
  una definición de marco válida antes de confirmar la creación; no se crea
  con marco nulo por el flujo automático actual. Se documentará el campo de
  marco en panel/entrada de creación y en propiedades de la ventana; la
  edición de marco aplica la misma validación. Las ventanas existentes
  migradas con null conservan símbolo simplificado y no se convierten
  automáticamente en ventanas con marco.
- **Transformaciones:** mover/girar/simetría/copiar/reverseWall/splitWall
  conservan `frameDepthMm` y recalculan geometría/placement; la simetría es
  coherente por ser el marco simétrico respecto al eje; `referenceFace` solo
  ancla etiqueta (no altera marco/vidrio). Un cambio de espesor de pared
  (`SetWallThicknessUseCase`) que deje inválido un marco no nulo debe ser
  rechazado atómicamente por `validatePlan`; ventanas legacy null no se ven
  afectadas.
- **Exclusiones:** alféizar, división de hojas, correderas, doble vidrio,
  etiquetas y política de plano de corte quedan para el resto de F6.5.

### 8.7 Persistencia, compatibilidad y esquema v4 mínimo (T3 aprobada) `[DECISIÓN APROBADA]`

> **Nota de vigencia:** el esquema v4 descrito en esta sección fue el mínimo
> aprobado para F6.5.1.1; F6.5.1.2 (§9) evoluciona a **esquema v5** añadiendo
> `doorHinge`/`doorSwing` y migración v4→v5. Este contrato histórico se
> conserva sin cambios.

- **Necesidad de v4:** la regla D-V1 exige marco válido para ventanas nuevas,
  pero `WallOpeningElement` y `OpeningDto` v3 no tienen campo de marco y el
  códec v3 es estricto. Sin persistir `frameDepthMm` no puede mantenerse
  `GeometryModel` como fuente única ni sobrevivir la recarga.
- **Esquema v4 mínimo aprobado (T3):**
  - añadir `frameDepthMm: Double? = null` a `WallOpeningElement` y a
    `OpeningDto` (solo para `WINDOW`; `DOOR`/`PASSAGE` deben tener `null`);
  - `PlanPersistence.CURRENT_SCHEMA_VERSION = 4`; cadena de migraciones
    contigua v1→v2→v3→v4; la migración **v3→v4** añade `frameDepthMm: null`
    a los huecos existentes, de modo que **las ventanas existentes quedan con
    `null`** y conservan el símbolo simplificado;
  - validación de carga: `WINDOW` con `frameDepthMm=null` es válido como
    legacy; `WINDOW` con valor no nulo exige finito y
    `0 < frameDepthMm < wall.thicknessMm/2`; `DOOR`/`PASSAGE` con valor no
    nulo se rechazan; round-trip exacto en v4, rechazo de campos
    desconocidos/corrupción/truncado/versión futura, migraciones probadas;
  - **no se añade ningún parámetro de puerta** (D-B1): solo el campo nullable
    de ventana y la migración v3→v4; no hay alternativa de «sin v4» en
    F6.5.1.1.
- **Compatibilidad de proyectos:** v1/v2/v3 siguen cargando mediante
  migraciones; ventanas antiguas quedan con `null` y símbolo simplificado.
  Los proyectos con huecos solapados/contiguos se rechazan en carga según
  §8.4/T2; no se modifica el archivo ni el proyecto activo.
  Guardado/copia/autoguardado/recuperación v4 verifican campo y validación.
- **Nada derivado se persiste:** recorte, símbolos, estilos, tokens, cachés y
  escalas no se guardan.

### 8.8 Estructura de implementación (implementada localmente)

La implementación de F6.5.1.1 (2026-12-21, publicada en `main` `bc46f4d`, CI
oficial verde) respeta estos límites de módulo:
- `:geometry` puro: tolerancias aprobadas (`CUTOUT_SLIVER_AREA_MM2`),
  validación D-H1/T2 en `FloorPlan`/`TopologyValidation`, vista derivada de
  recorte con `boundaryLoops` visibles atribuidos (sin interfaces internas),
  símbolos geométricos puros en mm (`WallCutGeometry`/primitivas de
  puerta/ventana), cálculos de cobertura/slivers, frontera de unión recortada
  en el adaptador JTS encapsulado, sin Android/Compose/JTS expuesto.
- `:app` puro: `ScreenMetrics`, tokens, `GraphicStyleResolver` (T5),
  `WallFillPolicy` (regla `NON_ZERO` en fallback) y políticas de presentación
  testables en JVM; `:app` Android/Compose: Canvas, textos, gestión de
  densidad/fontScale, selección/hit-test, banner/diagnósticos, flujo de
  creación/edición de ventana (T6) y strings accesibles. Las cotas F4 y
  primitivas genéricas conservan su render actual (T5).
- Persistencia (`:geometry/persistence`): campo `OpeningDto.frameDepthMm`,
  migración v3→v4 (T3), validación y mapeadores; sin cambios en
  `GeometryModel` salvo el campo nullable de ventana y sin campos de puerta.
- Sin nuevas dependencias ni módulos Gradle; JTS sigue encapsulado.

### 8.9 Criterios de aceptación de F6.5.1.1

Los criterios se contrastaron en la implementación local, en CI oficial
(2026-12-21, run `50859480057` y APK `LaserPlan-debug` ID `17463114597`
verificado) y en la validación física del usuario; **F6.5.1.1 se declara
implementada y cerrada** al cumplirse simultáneamente:
1. **Huecos y recorte:** vista derivada determinista en `:geometry` puro;
   recorte solo con cobertura completa; sin recorte parcial ante uniones,
   límites, fallback o conflictos; jambas/extremos/slivers correctos; RAW_UNION
   y modelo sin mutar; diagnósticos y fallback visualizados; frontera derivada
   atribuida usada por render, selección, hit-test y contrato de exportación
   futura; vacío sin relleno de habitación y con rejilla coherente.
2. **D-H1:** validación atómica de solapes/contigüidad irresoluble en todas las
   rutas; sin unión booleana; error localizado; política de carga de legados
   aprobada y probada; sin cambios de modelo/historial en rechazos.
3. **D-H2:** hueco/capa ocultos no generan recorte ni símbolo; pared oculta no
   muestra nada; capa bloqueada dibuja recorte/símbolo pero no permite
   selección/edición; pruebas de snapshots y caché.
4. **Puertas D-B1:** `DOOR` de una hoja, bisagra `START`, giro `LEFT`,
   independiente de `referenceFace`/`FlipOpeningFace`, sin parámetros de
   puerta ni migración; `PASSAGE` limpio; geometría exacta de hoja/arco probada;
   transformaciones documentadas y probadas.
5. **Ventanas D-V1/T3/T6:** legacy `frameDepthMm=null` simplificada sin
   inventar dimensiones; nuevas exigen `frameDepthMm` válido y UI/validación;
   esquema v4 mínimo con `frameDepthMm: Double?`, migración v3→v4 con `null`
   para ventanas existentes y round-trip; cambio de espesor valida; sin
   geometría duplicada.
6. **Tokens/estilos T1/T5:** resolutor `GraphicStyleResolver` puro en `:app`
   con valores dp/sp/paper, `ScreenMetrics` (densidad/fontScale) y saneado,
   zoom independiente de tokens, geometría ligada a viewport, precedencia
   D-L1, clamp 0,75–4 dp, materiales/tramas y estados, sin LOD; **cotas F4 y
   primitivas genéricas no se migran** y conservan su render actual sin
   regresión; UI accesible y textos localizados.
7. **Pruebas y CI:** suite JVM/Compose/Robolectric de §8.11 en verde; sin
   regresiones en `:geometry:test` ni `:app:testDebugUnitTest`; `:app:lintDebug`
   y `:app:assembleDebug` correctos en CI oficial; APK Debug `LaserPlan-debug`
   verificado; validación física en dispositivo cuando aplique. No se aceptan
   capturas de Canvas como única prueba.

### 8.10 Decisiones técnicas aprobadas (T1–T7) `[DECISIÓN APROBADA]`

Las siete decisiones siguientes están **aprobadas por el usuario** (2026-12-20)
como contrato técnico de F6.5.1.1 y **se implementaron y publicaron en `main`
(`bc46f4d`) el 2026-12-21, con CI oficial verde y validación física del usuario
confirmada; F6.5.1.1 cerrada**. No reabren las decisiones de §6.0.

| ID | Acuerdo aprobado | Restricciones y alcance |
|---|---|---|
| **T1 (D-E1)** | Tokens dp/sp y papel de §8.2.2–§8.2.3; `ScreenMetrics` con densidad/fontScale y saneado; sin LOD en F6.5.1.1 | Tokens independientes del zoom; geometría ligada a `Viewport`; valores de papel cuantificados; sin umbral LOD en este corte |
| **T2 (D-H1)** | Tolerancia `1e-4 mm` (`<= JOIN_BOUNDARY_MATCH_MM` es conflicto); rechazo atómico de conflictos; rechazo en carga de proyectos conflictivos con `PlanValidationException` | Sin unión booleana de huecos; ámbito misma pared/nivel; sin reparación automática; archivo/proyecto activo intactos |
| **T3 (D-V1)** | Esquema v4 mínimo: `WallOpeningElement`/`OpeningDto.frameDepthMm: Double?`; `CURRENT_SCHEMA_VERSION=4`; migración v3→v4 con `null` para ventanas existentes | Sin campos de puerta (D-B1 intacto); validación de marco no nulo `0<frameDepthMm<thickness/2`; round-trip y rechazo de corrupción/versión futura; sin alternativa «sin v4» en F6.5.1.1 |
| **T4 (recorte)** | Recorte pared–huella con cobertura completa (`>=1-JOIN_OPENING_COVERAGE_EPSILON`), sin recortes parciales y fallback determinista; slivers `JOIN_BOUNDARY_MATCH_MM`/`CUTOUT_SLIVER_AREA_MM2=1e-4`; diagnósticos §8.3 | Diferencia pared–huella permitida; prohibida unión booleana de huellas; núcleo cubierto por cobertura propietaria; `minimumOpeningClearanceMm=0` por defecto; modelo/RAW_UNION inmutables |
| **T5 (estilo)** | `GraphicStyleResolver` puro en `:app` (`editor/graphics`); clamp 0,75–4,0 dp para capa genérica; material/trama §8.2.3; **sin migrar cotas F4 ni primitivas genéricas** | Cotas F4 y primitivas conservan su render actual y pruebas; el contrato/clamp queda definido para migración futura |
| **T6 (ventanas)** | Ventanas nuevas con marco válido explícito antes de crear/editar; ventanas existentes sin marco conservan símbolo simplificado | Sin defaults inventados; UI de creación/edición con validación; cambio de espesor que invalide marco se rechaza; legacy `null` no se convierte automáticamente |
| **T7 (alcance)** | Mantener alcance y nomenclatura `F6.5.1.1` de §8.1; resto de F6.5/F6.5.4 futura excluido | No se usa `F6.5.1.1.1`; sin puertas editables, listados, exportación, suelos/cubiertas/pilares/escaleras ni otros elementos excluidos |

### 8.11 Matriz de pruebas necesaria (implementada y ejecutada localmente; evidencia oficial pendiente)

| Ámbito | Pruebas mínimas | Capa |
|---|---|---|
| **Tokens/estilos** | Conversión dp/sp→px con densidades 1,0/2,0/2,75/3,0 y fontScale 0,85/1,0/1,3/2,0; métricas inválidas saneadas; tokens independientes de `scalePxPerMm` mientras geometría escala; precedencia D-L1 (rol vs capa genérica); clamp 0,75–4,0 dp; colores/materiales/tramas/alpha; selección/preview/fallback; tokens de papel `paperMm=modelMm/S`; **cotas F4 y primitivas sin cambios/migración** | JVM pura `:app` |
| **Recorte de huecos** | Huella compartida con RAW_UNION; un hueco normal; múltiples disjuntos; extremos coincidentes (una jamba); hueco que vacía pared; uniones L/T/cruz/oblicuas con cobertura insuficiente → sin corte parcial y diagnóstico; **frontera recortada visible en L/T/cruz/oblicuas con y sin huecos, sin interfaces internas, con `wallIds` atribuidos y anillo con agujero**; `OpeningJoinPolicy.FAIL`/fallback; **fallback específico `CUTOUT_FAILED` (región inválida y fallo del adaptador) sin mutar modelo/RAW_UNION**; `minimumOpeningClearanceMm=0` y configurado; slivers en umbral 1e-4/1e-4 mm² y colapso de aristas cortas; multipolígonos/agujeros (habitaciones/paredes compartidas); conflicto sintético sin unión booleana; modelo/RAW_UNION inmutables; caché por revisión, cambio de capas y **contención sostenida determinista sin asociar revisión inestable**; **precondicionado de visibilidad efectiva por capa (oculta/bloqueada)**; **rendimiento con 200 paredes + 50 huecos**; fallback visual/diagnóstico con relleno `NON_ZERO` | JVM `:geometry` + política `:app` |
| **D-H1 validación** | Solape parcial/total/contención; contacto exacto; gap `=1e-4` rechazado y `1e-4+ε` aceptado; misma pared/nivel vs pared/nivel distinto; huecos ocultos/en capa bloqueada; `addOpening`, ancho/offset, mover vértice, dividir/invertir/transformar/copiar; rechazo atómico y rollback/historial; mensaje/error localizado; carga v1-v4 con conflicto rechazada sin modificar archivo/estado | JVM `:geometry` y `:app`/persistencia |
| **Puertas D-B1** | Coordenadas exactas de pivote/hoja/arco en pared horizontal/vertical/girada; `referenceFace=LEFT/RIGHT` y `FlipOpeningFace` no cambian el símbolo; `reverseWall`/simetría/giro/copia/split; `PASSAGE` sin hoja; sin campos/migración de puerta; hit sobre placement; resaltado de símbolo/jambas; oculto/bloqueado | JVM `:geometry` + UI/JVM `:app` |
| **Ventanas D-V1/T3/T6** | Legacy `frameDepthMm=null` símbolo jambas+vidrio sin marco/material; nueva con marcos válidos e inválidos (`<=0`, `>=t/2`, no finito); cambio de espesor que invalida/rechaza; transformaciones conservan marco; material solo marco; hit/selección; creación/edición UI exige marco válido; **diálogo Compose real `WindowFrameCreationDialog` probado en campo vacío, confirmación deshabilitada, valor inválido con error `liveRegion`, valor válido, cancelación y confirmación accesible**; v4 `frameDepthMm: Double?` round-trip/migración v1→v4 (v3→v4 null para ventanas existentes)/campos desconocidos/corrupción/versión futura; proyectos v3 legacy cargan sin cambios | JVM `:geometry`/persistencia + UI `:app` |
| **Render/UI** | Orden de dibujo con vacío sin relleno de habitación y rejilla visible; **una sola frontera recortada visible en render, selección y referencias (sin interfaces internas ni perfil crudo)**; **relleno fallback de perfiles L/T solapados sin huecos (`NON_ZERO`)**; `HitTester` recortado; pared/hueco oculto/bloqueado; zoom no cambia tokens y sí geometría; `fontScale`; banners/fallback accesibles; previews/borradores; sin overlays en exportación | Compose/Robolectric `:app` + JVM políticas |
| **Regresión/CI** | Suites existentes `:geometry:test` y `:app:testDebugUnitTest`; `:app:lintDebug`; `:app:assembleDebug`; APK Debug verificado; validación física en dispositivo cuando se implemente; sin capturas como única prueba | CI oficial |

### 8.12 Riesgos residuales

- La diferencia booleana con JTS puede sufrir no-asociatividad/snap-rounding en
  geometrías oblicuas; por equilibrio se mantiene el overlay flotante por
  defecto (`precisionGridMm = null`) y fallback determinista ante salida
  inválida. La unión recortada para derivar la frontera visible añade un overlay
  JTS cuando hay recortes aplicados (medición local diagnóstica ~1,4 s para 200
  paredes + 50 huecos; no es evidencia oficial de CI ni de dispositivo) y su
  fallo degrada a `CUTOUT_FAILED` determinista; debe reverificarse rendimiento
  en CI/dispositivo de gama media.
- El rechazo en carga de proyectos legados con huecos solapados es un riesgo
  asumido y aprobado en T2; debe comunicarse con mensaje claro y sin modificar
  archivos ni proyecto activo.
- La migración v3→v4 con `null` para ventanas existentes es un riesgo de
  compatibilidad de persistencia aprobado en T3; requiere pruebas exhaustivas
  de migración, round-trip, corrupción y versión futura.
- El cambio de orden de dibujo de rejilla/vacío puede alterar capturas/UX
  existentes; debe verificarse con pruebas de política y validación visual sin
  depender de capturas como única evidencia.
- La exclusión de la migración de cotas F4 y primitivas genéricas (T5) deja
  dos políticas de tokens coexistiendo temporalmente; debe documentarse en la
  UI de desarrollo y cerrarse en la fase de migración gráfica posterior.
- Sin LOD en F6.5.1.1 (T1), zooms muy alejados pueden mostrar textos/tramas
  densos; es una limitación conocida hasta F6.12/resto de F6.5, no un fallo de
  aceptación de este corte.
- Los contratos T1–T7 están implementados, corregidos (B-1/I-1/I-2 y
  seguimientos de auditoría), publicados en `main` (`bc46f4d`) el 2026-12-21,
  verificados en CI oficial (run `50859480057`, APK `LaserPlan-debug` ID
  `17463114597`) y validados físicamente por el usuario; **F6.5.1.1 cerrada**.
  El commit documental posterior `cec2521` no está probado por la ejecución CI
  de `bc46f4d`. El diseño por sí solo no autoriza publicación adicional, tags
  ni releases.

## 9. F6.5.1.2 — Puertas batientes configurables (cerrada y validada físicamente, 2026-12-21/22)

> **Estado:** **completada y cerrada**. Implementación publicada en `main` en
> el commit `b7d75260e0bb8586e6f5c51a72dd5587cfdad497`, sobre la base
> `cec2521`; commit documental de auditoría
> `69ee2bf52af0a3dc8e4eacc56990e10447cfc655`; sin merge, tag, release, ramas ni
> worktrees nuevos. Auditada como **APTO** para publicar con observaciones
> menores no bloqueantes; verificada por CI oficial (run `50915316938`, job
> `157170151331`, artefacto `LaserPlan-debug` ID `17488655167`) y **validada
> físicamente por el usuario** (constancia registrada 2026-12-22). No modifica
> RAW_UNION, `WallCutGeometry`, recortes, cotas ni contratos de F6.5.1.1; sin
> dependencias ni módulos nuevos.

### 9.1 Contrato de modelo y símbolo

- `DoorConfig(hinge: DoorHinge, swing: DoorSwing)` con `DoorHinge {START, END}`
  y `DoorSwing {LEFT, RIGHT}` en `WallOpeningElement.doorConfig: DoorConfig?`;
  obligatorio en `DOOR` y prohibido (`null`) en `WINDOW`/`PASSAGE` (invariante
  de construcción, `OpeningValidation`, `addOpening` y mapeador).
- `DoorConfig.DEFAULT = START/LEFT` para puertas nuevas; reproduce exactamente
  la geometría D-B1 previa.
- Semántica local: `u = direction(wall)` (inicio→fin), `n = leftNormal(wall)`
  (`LEFT` = +normal izquierda). Jamba de bisagra según `hinge`; lado de giro
  según `swing`. Pivote en la cara de pared del lado de giro sobre la jamba de
  bisagra; hoja cerrada hacia la jamba opuesta; hoja abierta perpendicular de
  longitud `widthMm`; arco de cuarto de círculo de radio `widthMm` con sentido
  antihorario u horario derivado del cruce `closedDir × sideDir`.
  `referenceFace`/`FlipOpeningFace` no alteran el símbolo.
- `OpeningSymbolResolver` resuelve las cuatro combinaciones; el render, la
  selección y el resaltado consumen el mismo símbolo derivado sin cambios en
  roles (`OBJECT_MEDIUM` hoja, `ANNOTATION_FINE` arco) ni en `WallCutGeometry`.

### 9.2 Transformaciones

- `reverseWall`: intercambia `hinge` (`START↔END`) y `swing` (`LEFT↔RIGHT`)
  conservando físicamente pivote, hoja y arco (demostrado con pruebas para las
  cuatro combinaciones en pared horizontal y diagonal).
- Simetría (`CadTransformPlan.mirror`): en paredes realmente reflejadas
  conserva la bisagra (los vértices inicio/fin mantienen identidad) e invierte
  el giro; la copia reflejada sigue la misma regla.
- Mover, girar, copiar, dividir, recortar y alargar conservan `DoorConfig` y la
  posición física del símbolo. `FlipOpeningFace` solo invierte `referenceFace`.

### 9.3 Persistencia v5

- `OpeningDto.doorHinge`/`doorSwing: String?`; `CURRENT_SCHEMA_VERSION = 5`.
- Migración explícita v4→v5: rechaza `doorHinge`/`doorSwing` ya presentes en
  v4; asigna `START`/`LEFT` a puertas existentes y `null` a ventanas y pasos.
  Cadena estricta v1→v2→v3→v4→v5; round-trip exacto; rechazo de campos
  desconocidos/faltantes, corrupción, truncado y versión futura.
- Validación: ambos campos nulos o ambos no nulos; enums válidos; obligatoria
  en `DOOR` y prohibida en `WINDOW`/`PASSAGE`. El esquema v5 no es legible por
  builds anteriores (avance de esquema documentado).

### 9.4 Edición y UI

- `SetOpeningDoorHingeUseCase` y `SetOpeningDoorSwingUseCase` transaccionales
  con `EditRecorder`/Undo-Redo; intents `SetOpeningDoorHinge` y
  `SetOpeningDoorSwing`; ViewModel con estado/errores localizados; rechazo
  atómico en no-puertas y capas bloqueadas.
- Propiedades Completo: controles accesibles de bisagra (`Inicio`/`Fin`) y giro
  (`Izquierda`/`Derecha`), 48 dp, `Role.RadioButton`, descripción y estado
  seleccionado, solo para puertas; textos en `strings.xml`.
- Sin cambios en hit-test (sigue sobre `placement`) ni en RAW_UNION/recorte.

### 9.5 Pruebas locales diagnósticas (histórico, no oficiales)

- `./gradlew :geometry:test :app:testDebugUnitTest :app:lintDebug
  :app:assembleDebug --offline`: `:geometry:test` **447/447**,
  `:app:testDebugUnitTest` **424/424**, 0 fallos/errores/omisiones;
  `:app:lintDebug` sin errores (11 advertencias preexistentes) y
  `:app:assembleDebug` correcto (APK Debug local 15.569.813 bytes).
- Nuevas pruebas: `DoorConfigTest` (9: cuatro combinaciones en paredes
  horizontal/vertical/diagonal, invariancia física en `reverseWall` y simetría,
  mover/girar/copiar, dividir/recortar/alargar, defaults/rechazo,
  `FlipOpeningFace`, lado de giro), `PlanPersistenceV5Test` (6), `EditorF6512Test`
  (6), `EditorF6512UiTest` (1 Compose/Robolectric) y
  `F6512ProjectPersistenceTest` (2). Regresión completa de las suites existentes
  en verde local.
- No sustituyen CI oficial, APK `LaserPlan-debug` ni validación física. La
  evidencia oficial es la CI de `b7d7526` (run `50915316938`, artefacto
  `LaserPlan-debug` ID `17488655167`, 14.250.281 bytes, metadatos verificados
  por API, sin descargar/descomprimir el APK en la actualización documental
  v1.1; base de `main` actualizada en las revisiones documentales v1.2/v1.3/v1.4/v1.5).

### 9.6 Limitaciones y deuda técnica

- Solo puerta batiente de una hoja. Quedan pendientes: doble hoja, corredera,
  plegable, vaivén, marco de puerta, etiquetas/designaciones, alféizar,
  divisiones/correderas de ventana, listado de puertas y ventanas, creación de
  `PASSAGE` en UI y ampliación del área de golpe a hoja/arco.
- Esquema v5 no legible por builds anteriores.
- **Auditoría independiente (Nemotron 3.5 Super VL 120B, solo lectura):**
  dictamen final **APTO para publicar**, sin bloqueantes ni importantes; los
  hallazgos importantes propuestos (capa bloqueada en casos de uso,
  `splitWall`/`extendWall` y `DoorConfig`, `SetOpeningFrameDepthUseCase`) se
  contrastaron con el código como falsos positivos. Observaciones menores no
  bloqueantes conservadas como deuda: mensaje de estado impreciso al pulsar
  la opción de bisagra/giro ya seleccionada; KDoc «esquema v3» obsoleto en
  `PlanPersistence.encode` (preexistente); huecos de cobertura (pared vertical
  en `reverseWall`, `splitWall`/`extendWall` con `hinge=START`, autosave con
  puerta no-default y riesgo parcial de oráculo correlacionado en
  `DoorConfigTest`).
- **Cierre:** implementación y documentación publicadas, CI oficial y APK Debug
  verificados por metadatos, y validación física confirmada por el usuario
  (constancia 2026-12-22); **F6.5.1.2 cerrada**. Resto de F6.5 y F6.6–F6.12
  pendientes.
