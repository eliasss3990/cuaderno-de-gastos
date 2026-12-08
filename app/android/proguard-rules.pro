# Reglas de R8 para la versión publicada. Cada regla dice por qué existe.

# ML Kit (el lector de QR de «Unirse») descubre sus componentes por reflexión al arrancar:
# sin esto R8 les quita el constructor y el lector falla al iniciar.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
-keep class * implements com.google.firebase.components.ComponentRegistrar
-keep class com.google.mlkit.common.internal.** { *; }
-keep class com.google.mlkit.vision.common.internal.** { *; }
