# YAMRAJ REAL v1.0 (Phase 6) — R8 / ProGuard Keep Rules
# Safe to keep present in debug builds; applied automatically if release minify is enabled.

-keep class com.yamraj.real.core.design.** { *; }
-keep class com.yamraj.real.core.db.** { *; }
-keep class com.yamraj.real.core.security.** { *; }
-keep class com.yamraj.real.core.hardware.** { *; }
-keep class com.yamraj.real.core.system.** { *; }

# Preserve line numbers for SafeBootGuard crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Ignore optional API 33+ AGSL warnings on older compile toolchains
-dontwarn android.graphics.RuntimeShader
-dontwarn android.graphics.RenderEffect
