# Release builds are not minified today; these keep the reflection-loaded ADB stack safe if that changes.
-keep class org.conscrypt.** { *; }
-keep class io.github.muntashirakon.adb.** { *; }
-keep class org.bouncycastle.** { *; }
-keep class android.sun.** { *; }
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
