# YAMRAJ REAL v1.2.0 — Tight R8 / ProGuard Keep Rules
# Allows R8 to shrink and obfuscate core.security, core.db, and UI layers safely.

-keepclassmembers enum com.yamraj.real.core.design.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve line numbers for SafeBootGuard crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Suppress optional API 31+/33+ runtime graphics warnings on older lint checks
-dontwarn android.graphics.RuntimeShader
-dontwarn android.graphics.RenderEffect

# Fix R8 missing class error from snakeyaml
-dontwarn java.beans.**
-dontwarn org.yaml.snakeyaml.**

-dontwarn org.mozilla.geckoview.**
