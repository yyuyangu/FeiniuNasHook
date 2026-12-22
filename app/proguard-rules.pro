# Keep the Xposed entry point and its callbacks when minification is enabled.
-keep class com.example.feiniunas.FeiniuNasHook { *; }
-keepclassmembers class * implements de.robv.android.xposed.IXposedHookLoadPackage {
    public void handleLoadPackage(...);
}
