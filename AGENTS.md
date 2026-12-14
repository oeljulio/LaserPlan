# LaserPlan — AGENTS

## Objetivo
Aplicación Android profesional de dibujo técnico y medición,
100 % offline, sin cuentas ni servidores externos.

Funciones previstas:
- Editor técnico 2D con paredes, puertas, ventanas, objetos y geometría libre.
- Selección, movimiento, rotación, redimensionado, capas, cuadrícula,
  zoom y desplazamiento.
- Mediciones manuales y mediante medidor láser Bluetooth BLE.
- Historial y trazabilidad de mediciones.
- Acotación y exportación técnica PDF.
- Futuro entorno 3D derivado del mismo modelo geométrico.
- Hardware láser BLE propio como evolución futura.

## Tecnología
- Kotlin y Jetpack Compose.
- Material 3.
- Clean Architecture y MVVM.
- Android Gradle Plugin y Gradle Kotlin DSL.
- JDK 17.
- compileSdk 37.2 (API 37.2), minSdk 26, targetSdk 36 inicialmente.
- applicationId: com.personal.laserplan.

## Arquitectura
- app: interfaz, navegación e integración Android.
- geometry: motor geométrico Kotlin/JVM independiente de Android.
- Modelo geométrico único como fuente de verdad.
- Unidades internas en milímetros.
- BLE desacoplado del motor geométrico.
- Persistencia local.
- El futuro 3D se genera desde el modelo geométrico compartido.
- No introducir módulos hasta que exista una necesidad real.

## Reglas geométricas
- No modificar silenciosamente medidas ni geometrías contradictorias.
- Mantener precisión y coherencia dimensional.
- Separar cálculos geométricos de interfaz y persistencia.
- Cubrir el motor geométrico con pruebas automatizadas.
- Evitar duplicar la fuente de verdad entre 2D y 3D.

## Grafo de vivienda (Fase 7)
- Los vértices (`VertexElement`) tienen identidad propia y se comparten entre
  paredes; la coincidencia geométrica dentro de una tolerancia solo se usa para
  reutilizar identidad al dibujar, nunca para fusionar identidades existentes.
- Cada pared (`WallElement`) tiene id único, vértices inicio/fin y espesor. Su
  eje es una representación derivada validada contra las posiciones de los
  vértices; no es una segunda fuente de verdad.
- Las caras LEFT/RIGHT se derivan del sentido del eje (LEFT = +normal izquierda
  de start→end). Invertir el eje intercambia las caras.
- Los huecos (`WallOpeningElement`) atraviesan todo el espesor y se definen por
  pared, tipo, offset desde el vértice inicial, ancho, alto y cara de referencia.
  El anclaje es estable ante cambios de espesor; al invertir el eje debe
  reinterpretarse el offset para conservar la posición física.
- Las habitaciones (`RoomElement`) referencian paredes ordenadas y guardan un
  contorno derivado validado. Se permite recorrer cada pared en sentido inverso,
  de modo que dos habitaciones adyacentes comparten la misma pared.
- El área se calcula por la fórmula del cordelero sobre el contorno, en mm².
- Los cuadrados y rectángulos son rectángulos; no existe una entidad Square.
- Las operaciones de creación, movimiento y edición son atómicas: transacción,
  validación de dominio (`FloorPlan.validatePlan`) y commit con revisión.
- El editor no duplica geometría: dibuja y consulta siempre el modelo único.

## Restricciones
- Funcionamiento completamente offline.
- No incorporar dependencias sin justificar necesidad,
  compatibilidad, mantenimiento y licencia.
- No depender de servicios externos.
- El repositorio GitHub debe permanecer privado.
- APK y pruebas oficiales mediante GitHub Actions.
- Las compilaciones locales no constituyen evidencia oficial.
- No realizar operaciones destructivas en GitHub sin autorización expresa.
- No exponer credenciales ni secretos.

## Metodología
1. Inspeccionar código, documentación y Git.
2. Investigar documentación oficial y alternativas.
3. Identificar causa raíz y planificar.
4. Implementar la solución mínima y mantenible.
5. Verificar con pruebas pertinentes.
6. Actualizar docs/PROJECT_STATUS.md.

Documentar únicamente hechos comprobados.
Diferenciar implementado, pendiente y verificado.
No avanzar de fase con defectos importantes.

## Versiones fijadas inicialmente
- AGP 9.4.1.
- Gradle Wrapper 9.6.0.
- Kotlin Gradle Plugin 2.5.0.
- Compose Compiler Plugin 2.5.0.
- Compose BOM 2026.12.00.
- Activity Compose 1.13.0.
- JDK 17.
- Versiones centralizadas en gradle/libs.versions.toml.

AGP 9 incorpora Kotlin integrado. No aplicar kotlin-android
en el módulo Android. La versión KGP declarada debe mantenerse
compatible con AGP y Compose Compiler.

## Documentación de continuidad
- AGENTS.md: arquitectura, restricciones y decisiones permanentes.
- docs/PROJECT_STATUS.md: estado real, tareas y verificaciones.
Actualizar ambos cuando corresponda.
