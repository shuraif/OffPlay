# NextLib FFmpeg renderers are called from native code (JNI) by class and method name.
-keep class io.github.anilbeesetti.nextlib.** { *; }
-keep class androidx.media3.decoder.VideoDecoderOutputBuffer { *; }
-dontwarn androidx.media3.**
