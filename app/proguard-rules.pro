# ProGuard / R8 rules for doit.sh
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

# Keep kotlinx.serialization serializers
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class id.doitsh.app.**$$serializer { *; }
-keepclassmembers class id.doitsh.app.** {
    *** Companion;
}
-keepclasseswithmembers class id.doitsh.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
