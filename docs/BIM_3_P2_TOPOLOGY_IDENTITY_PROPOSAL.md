# BIM-3 P2 — identidad topológica explícita de la B-rep

**Estado: CONTRATO ARQUITECTÓNICO APROBADO (2026-12-24).** Este documento registra el hallazgo de auditoría y el contrato aprobado por el usuario el 2026-12-24. Autoriza la implementación del contrato dentro de BIM-3 P2; no certifica por sí mismo la validez de ningún sólido.

## Hallazgo comprobado

> Descripción del estado anterior a la implementación. El kernel vigente decide
> la conectividad por IDs; véase `BIM_3_P2_WALL_KERNEL.md`.

La representación actual usa `Bim3Point3(xMm, yMm, zMm)` tanto como coordenada geométrica como identidad topológica:

- `Bim3SolidFace` almacena puntos en los bucles, no IDs de vértices/aristas.
- `validateManifold` construye `EdgeKey` a partir de pares de coordenadas.
- `validateVertexLinks` indexa los enlaces por `Bim3Point3`.
- `Bim3SelfIntersectionValidator` determina la característica compartida con igualdad de puntos.
- `conformFaceEdges` inserta en cada arista cualquier punto global que sea colineal y esté dentro del segmento.

Por tanto, una coincidencia de coordenadas puede convertirse implícitamente en vértice/arista compartido. El validador no puede distinguir hoy entre identidad topológica explícita y contacto geométrico coincidente. Esto contradice el principio del proyecto: la proximidad o coincidencia geométrica no crea conectividad.

## Contrato propuesto

1. **Separar identidad y geometría.** Introducir IDs tipados para vértices y aristas de la B-rep. La posición en mm es un atributo del vértice, no su identidad.
2. **Registro canónico de vértices.** Dentro de una derivación/revisión, cada `Bim3VertexId` resuelve a una única coordenada. Reutilizar un ID con coordenadas diferentes invalida la derivación.
3. **No soldar por coordenadas.** Dos IDs distintos pueden ocupar la misma coordenada; permanecen topológicamente distintos. La coincidencia se diagnostica y, cuando implique contacto/intersección no permitido, invalida el cuerpo. No se fusionan automáticamente.
4. **Aristas con identidad y uso orientado.** Cada arista tiene `Bim3EdgeId`, vértices extremos y geometría. Los bucles de caras contienen usos orientados de aristas. La incidencia manifold se comprueba por ID de arista, con exactamente dos usos opuestos, no por igualdad de extremos geométricos.
5. **Compartición de características.** La excepción de contacto permitido en autointersecciones se decide por IDs de vértice/arista compartidos. Coordenadas iguales sin ID compartido no constituyen una característica topológica común.
6. **Subdivisión explícita.** Dividir una arista crea vértices/aristas con identidad nueva y actualiza todos sus usos incidentes mediante una operación topológica común. Se elimina la inserción global de cualquier punto colineal basada solo en coordenadas.
7. **Proveniencia determinista.** Los vértices generados deben tener procedencia reproducible: nodos BIM fuente, intersección de entidades/segmentos fuente, frontera de banda Z o resultado de una operación topológica identificada. La reutilización entre caras se establece en el registro/topology builder mediante esa procedencia y reglas explícitas, no por redondeo, epsilon o hash de coordenadas.
8. **Predicados geométricos separados.** Las coordenadas siguen alimentando los predicados geométricos exactos sobre los valores almacenados. Los IDs solo determinan conectividad y características compartidas; no sustituyen los tests de intersección.

## Implementación obligatoria

- Modelo B-rep con vértices/aristas tipados y bucles de usos orientados.
- Constructor/registro topológico determinista ligado al documento, revisión y versión de algoritmo.
- Actualización de `conformFaceEdges` para subdivisión explícita de aristas incidentes.
- `validateManifold`, enlaces de vértice y autointersecciones basados en IDs; coordenadas usadas únicamente para geometría.
- Diagnósticos separados para identidad inconsistente, aristas coincidentes no compartidas, contacto geométrico sin relación topológica e intersección real.
- Pruebas adversariales: mismo ID/coordenada válida; mismo ID/coordenadas distintas rechazado; IDs distintos en misma coordenada no soldados; aristas con extremos coincidentes pero IDs distintos; arista compartida con usos opuestos; subdivisión propagada a todas las caras; contacto puntual/lineal no compartido rechazado.

## Compatibilidad y alcance

- El cambio pertenece al kernel derivado BIM-3 P2; no requiere alterar el formato nativo persistido v2 si los IDs de la B-rep se regeneran determinísticamente y no se persisten.
- Los IDs derivados deben estar ligados a `documentId`, revisión y versión del algoritmo, para impedir reutilización accidental de resultados obsoletos.
- No se permite habilitar `isClosedManifold`, cantidades, picking o snapping por el mero hecho de completar esta refactorización; todas las puertas geométricas y volumétricas siguen siendo obligatorias.
- El alcance inicial puede limitarse a cuerpos de muros, pero el contrato debe poder extenderse a otras categorías constructivas.

## Decisión aprobada

El usuario aprobó expresamente este contrato el 2026-12-24. Es vinculante para BIM-3 P2. La implementación debe conservar las puertas de seguridad: completar la identidad topológica no habilita por sí sola `isClosedManifold`, cantidades, picking, snapping ni edición geométrica. Hasta verificar toda la cadena no se habilitan esas capacidades.
