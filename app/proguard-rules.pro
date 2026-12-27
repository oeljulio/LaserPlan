# Reglas R8 mínimas para JTS 1.20.0 usado por :geometry.
# Uso estático y directo: sin reflexión, ServiceLoader ni carga dinámica.
-keep class org.locationtech.jts.geom.** { *; }
-keep class org.locationtech.jts.operation.overlayng.** { *; }
-keep class org.locationtech.jts.operation.valid.IsValidOp { *; }
-dontwarn org.locationtech.jts.**

# Filament se llama desde código nativo.
-keep class com.google.android.filament.** { *; }
