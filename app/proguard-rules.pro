# Reglas R8 de Nexus Library.
# kotlinx.serialization, Room, Hilt, Navigation, Coil y Ktor traen sus propias reglas (consumer rules).

# Conservar nombres de línea en los informes de fallos (sin exponer código fuente).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Glance crea las acciones de los widgets (ActionCallback) por reflexión con su constructor vacío. R8 en modo
# completo lo borra porque nadie lo llama en el código, y entonces tocar el widget no hacía nada.
-keepclassmembers class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}
