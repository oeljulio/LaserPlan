# Reglas R8 mínimas para JTS 1.20.0 usado por RAW_UNION en :geometry.
# El adaptador JtsOverlayAdapter usa las clases de forma estática y directa;
# no hay reflexión, ServiceLoader ni carga dinámica en el camino de ejecución.
# Se acotan las reglas a los paquetes/clases realmente usados por el overlay,
# sin reglas keep globales.

-keep class org.locationtech.jts.geom.** { *; }
-keep class org.locationtech.jts.operation.overlayng.** { *; }
-keep class org.locationtech.jts.operation.valid.IsValidOp { *; }
-dontwarn org.locationtech.jts.**

# Filament se llama desde código nativo.
-keep class com.google.android.filament.** { *; }
