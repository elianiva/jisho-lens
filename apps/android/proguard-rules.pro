# The core registers its methods on Native and calls Progress.step by name over JNI.
-keep class com.elianiva.jisholens.core.Native { native <methods>; }
-keep class com.elianiva.jisholens.core.Progress { *; }
-keepclassmembers class * implements com.elianiva.jisholens.core.Progress { boolean step(byte[]); }
