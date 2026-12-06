# FGFootBall ProGuard / R8 Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Firestore @Keep & POJO data models
-keep class com.example.data.remote.Cloud* { *; }

# Room entities & DAOs
-keep class com.example.data.local.*Entity { *; }

# Credential Manager & Google Sign-In
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# OkHttp / Coil / TLS optional platform classes
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**

# Firebase AI Logic, App Check & reCAPTCHA Enterprise
-keep class com.google.firebase.appcheck.** { *; }
-keep class com.google.android.recaptcha.** { *; }
-keep class com.google.firebase.ai.** { *; }
-dontwarn com.google.android.recaptcha.**
