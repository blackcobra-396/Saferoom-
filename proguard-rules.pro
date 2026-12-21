# SafeRoom release obfuscation (R8): shrink, optimize, rename to unreadable names.
-optimizationpasses 5
-allowaccessmodification
-dontpreverify
-repackageclasses ''
-keepattributes Signature
-keep class fr.reda.detecteurcamera.MainActivity
-keepclassmembers class fr.reda.detecteurcamera.MainActivity {
    protected void onCreate(...);
    protected void attachBaseContext(...);
}
-keep class fr.reda.detecteurcamera.R { *; }
-keep class fr.reda.detecteurcamera.R$* { *; }
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
    public static *** w(...);
    public static *** e(...);
}
