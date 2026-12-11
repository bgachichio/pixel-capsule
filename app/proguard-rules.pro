# Services are referenced from the manifest; R8 keeps them automatically.
# Strip verbose logging from release builds.
-assumenosideeffects class android.util.Log { public static int v(...); public static int d(...); }
