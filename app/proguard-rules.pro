-dontskipnonpubliclibraryclasses

# 优化配置 - 激进优化，最大化DEX压缩
-optimizations !code/simplification/arithmetic,!code/simplification/cast,!field/*,!class/merging/*
-optimizationpasses 7
-allowaccessmodification
-repackageclasses ''
-allowaccessmodification
-mergeinterfacesaggressively

# R8全模式优化
-android

# Shizuku 框架保留
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-keep class org.lsposed.hiddenapibypass.** { *; }

# ==========================================================================
# 反射和注解保护
# ==========================================================================
-keepattributes *Annotation*,InnerClasses,Signature,EnclosingMethod

# 保留反射使用的类
-keep class java.lang.reflect.** { *; }

# ==========================================================================
# JNI 保护
# ==========================================================================
-keepclasseswithmembernames class * {
    native <methods>;
}

# 移除日志输出（生产环境）
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int i(...);
    public static int w(...);
    public static int d(...);
    public static int e(...);
}

# 移除 System.out.print 调试输出
-assumenosideeffects class java.io.PrintStream {
    public void println(%);
    public void println(**);
}

# ==========================================================================
# 警告抑制
# ==========================================================================
-dontwarn javax.annotation.**
-dontwarn javax.inject.**
-dontwarn sun.misc.Unsafe
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# ==========================================================================
# 适度的字符串混淆（避免过度混淆导致错误）
# ==========================================================================

-obfuscationdictionary proguard-dict-lite.txt
-classobfuscationdictionary proguard-dict-lite.txt
-packageobfuscationdictionary proguard-dict-lite.txt

