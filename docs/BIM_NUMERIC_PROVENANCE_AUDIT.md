# Auditoría de procedencia numérica y resolución de entrada

**Estado:** hallazgo de auditoría y propuesta pendiente de decisión. No cambia G0.1/D3 ni autoriza implementación.

## 1. Contrato G0.1 que debe respetarse

G0.1 exige distinguir:
- valor de modelo utilizado por el dominio BIM;
- representación de cálculo (`Double` en mm);
- valor/representación de origen, cuando sea necesario conservar lo recibido;
- resolución declarada por la fuente;
- exactitud/incertidumbre, solo cuando la fuente la proporciona;
- procedencia del dato.

No se ha decidido que toda entrada deba conservar su texto literal ni que los ceros finales sean siempre semánticos. Sí debe preservarse cualquier valor de origen, resolución o contexto que la fuente declare y que el contrato de entrada necesite conservar.

No se infiere exactitud a partir de resolución, no se redondea el valor de modelo y la resolución de entrada no se convierte en tolerancia geométrica. El dominio manual admite incremento habitual de 1 mm y valores explícitos con décimas de milímetro; importación/BLE debe conservar lo realmente suministrado.

La forma técnica de conservar el dato de origen y sus metadatos quedó expresamente pendiente en `BIM_0_GEOMETRY_CONTRACTS.md` §2.5.1. No se debe fingir que esta parte está implementada.

## 2. Evidencia del código actual

Inspección de `main`:
- `BimLevel`, `BimWall`, `BimOpening` y `BimSpace` guardan parámetros numéricos como `Double`/variantes que contienen `Double`; `BimPoint2` también usa coordenadas numéricas.
- `BimNativeCodec` serializa esos valores como números JSON. No guarda texto decimal original, resolución declarada, incertidumbre ni procedencia por parámetro.
- `BimWallEditorCommands.updateProperties` recibe `lengthMm`, `thicknessMm` y `heightMm` como `Double`; el comando pierde la representación textual de entrada.
- `BimEditorScreen` convierte los campos a `Double` con `toDoubleOrNull` tras normalizar coma/punto. Al presentar el valor usa `DecimalFormat("0.###")`, que elimina ceros finales y no puede recuperar si el usuario introdujo, por ejemplo, `200`, `200.0` o `200.00`.
- No se encontró metadato de resolución/procedencia en el modelo, codec ni contrato paramétrico actual.

Esto no invalida BIM-1/BIM-2 para sus alcances cerrados, pero no demuestra cumplimiento completo del contrato numérico G0.1. La pérdida de ceros finales solo es relevante si la política de entrada los utiliza para declarar resolución; esa relación aún debe especificarse.

## 3. Riesgo

El valor numérico puede conservarse en un round-trip de `Double` sin conservar el valor/representación de origen cuando esta sea distinta o más precisa, la resolución declarada ni el contexto de la fuente. La UI también normaliza la entrada al convertirla a `Double`; por ello, si la política define la resolución manual a partir de la escala decimal introducida, esa información se pierde al confirmar.

No se debe intentar reconstruir un valor de origen, resolución o incertidumbre desde el `Double`, desde el número de decimales presentado después de formatear ni desde la precisión del instrumento supuesta.

## 4. Contrato recomendado

Mantener el valor geométrico canónico tipado como `Double` en mm y separar metadatos de origen, sin duplicar el valor ni convertir toda la geometría a aritmética decimal:

- **Valor de modelo:** único valor numérico autoritativo consumido por el núcleo.
- **Representación de origen:** cadena decimal exacta o representación cruda que la fuente realmente entrega, si existe.
- **Resolución declarada:** incremento/unidad mínima reportada o declarada por la fuente; opcional.
- **Exactitud/incertidumbre:** opcional y solo si la fuente la proporciona.
- **Procedencia:** manual, importación o instrumento, más identificador/contexto de origen cuando exista y sea útil.
- **Transformación:** si un comando cambia el valor, la procedencia se actualiza con el nuevo origen; no se conserva metadato antiguo como si describiera el valor nuevo.
- **Derivados:** no heredan resolución ni exactitud de origen como si fueran mediciones; registran versión de regla/kernel y dependencias.

El valor de origen y sus metadatos se asocian a una referencia tipada y estable del parámetro (objeto + parámetro), no a un nombre traducible ni a la posición en una lista. Debe decidirse si el valor de modelo conserva una representación decimal independiente y `Double` es solo cálculo, o si el `Double` sigue siendo el valor de modelo y se guarda únicamente la información de origen necesaria. La representación concreta (wrapper tipado por campo, descriptor tipado más metadatos tipados, o DTO específico por categoría) requiere comparar complejidad, tamaño, compatibilidad y ergonomía Kotlin antes de elegir. No usar `String → Any`.

Para entrada manual, conservar el valor decimal de origen y la resolución que la UI declare conforme a una regla explícita; conservar también el texto literal solo si forma parte de esa declaración. Para BLE/importación, conservar únicamente el valor y metadatos efectivamente reportados por el adaptador; ausencia significa desconocido, nunca valor inventado.

## 5. Persistencia y compatibilidad

El codec v1 actual no tiene un lugar para estos metadatos y rechaza claves desconocidas. No modificar v1 de forma retroactiva ni introducir campos ocultos incompatibles.

Si se decide persistir procedencia numérica en el documento:
1. definir identificadores estables de parámetros y el DTO tipado de metadatos;
2. definir qué parámetros requieren metadatos y qué campos pueden estar ausentes;
3. diseñar nueva versión del formato nativo y migración explícita desde v1;
4. conservar IDs y valores numéricos existentes sin inventar procedencia histórica;
5. migrar valores existentes con metadatos de origen desconocido/ausente;
6. verificar round-trip, digest, canonicalización, undo/redo y recuperación;
7. mantener exclusión legacy de D3.

No asignar retrospectivamente `MANUAL`, resolución 1 mm ni exactitud a valores antiguos si no existe evidencia.

## 6. Relación con BIM-3

El kernel geométrico puede calcular con los valores `Double` ya persistidos, pero no debe declarar cerrado todo G0.1 ni el flujo de edición paramétrica mientras la política de procedencia siga sin resolver.

Antes de BIM-3 debe tomarse una decisión explícita:
- **Opción recomendada:** cerrar el contrato de metadatos ahora y añadir persistencia versionada antes de que las nuevas operaciones dependan de entradas que deban conservar origen; esto puede hacer necesaria una evolución nativa previa a la implementación de la edición geométrica.
- **Alternativa:** limitar formalmente qué clases de entrada requieren procedencia en BIM-3 y posponer otras (p. ej. BLE/importación) a su entregable; solo aceptable si el contrato G0.1 se mantiene y no se pierde información ya suministrada.

La elección impacta P0/P1 de `BIM_PARAMETRIC_ROADMAP.md`; no se debe asumir una migración ni posponer el requisito sin decisión.

## 7. Pruebas necesarias

- Entradas manuales `200`, `200.0`, `200.00`, `0.1`, `0,1`: mismo valor numérico cuando corresponda; comprobar la política explícita sobre escala/resolución y preservar solo la representación de origen que el contrato declare significativa.
- Guardar/cargar conserva metadatos exactamente sin alterar valor geométrico.
- Fuente sin resolución o incertidumbre: campos ausentes, sin inferencia.
- Fuente instrumental/importada: conservar solo precisión/contexto reportados.
- Edición de parámetro cambia procedencia; Undo/Redo restaura ambos.
- Parámetros derivados no se etiquetan como mediciones.
- Migración v1: valores preservados, procedencia histórica desconocida, sin datos inventados.
- Canonicalización y digest deterministas.

## 8. Dictamen

**Bloqueo de decisión documental antes de declarar P0 completo:** resolver el alcance y la persistencia de procedencia numérica. No es un fallo del kernel (todavía no existe); es una laguna entre el contrato G0.1 ratificado y el modelo/codec actuales. No implementar ni cambiar el formato hasta cerrar este contrato.

## Addendum — evidencia de pruebas existente

- `Bim0CorpusTest` conserva coordenadas de fixtures como cadenas decimales (`BigDecimal`) y comprueba que la resolución desconocida permanece `null`; también verifica límites de dominio y declaraciones exactas de los fixtures.
- `BimModelTest` cubre reglas semánticas del documento y `BimNativeCodecTest` cubre round-trip numérico/determinismo.
- Estas pruebas no demuestran que un `BimDocument` persistido conserve el texto decimal introducido por el usuario, la resolución de cada parámetro ni su procedencia. La evidencia de fixtures es independiente del modelo/codec de producción.
