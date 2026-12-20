# Keep app and shared studio classes used by Hilt, Firestore, and Compose.
-keep class studio.manjupets.** { *; }
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class androidx.credentials.** { *; }
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
