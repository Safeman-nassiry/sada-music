# Keep kotlinx.serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.sadamusic.player.model.**$$serializer { *; }
-keepclassmembers class com.sadamusic.player.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.sadamusic.player.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep AppWidget receivers, audio service & Media3 session/notification internals
-keep class com.sadamusic.player.widget.** { *; }
-keep class com.sadamusic.player.audio.** { *; }
-keep class androidx.media3.session.** { *; }
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.common.** { *; }
