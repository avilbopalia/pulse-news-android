# Keep reflection-used classes if R8 is ever enabled.
-keep class com.pulsenews.reader.data.** { *; }
-dontwarn org.jsoup.**
