# NextLib FFmpeg renderers are called from native code (JNI) by class and method name.
-keep class io.github.anilbeesetti.nextlib.** { *; }
-keep class androidx.media3.decoder.VideoDecoderOutputBuffer { *; }
-dontwarn androidx.media3.**

# Google Play In-App Review (review-ktx) references a compile-time-only annotation that is not shipped.
-dontwarn com.google.android.gms.common.annotation.NoNullnessRewrite
