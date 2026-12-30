# Sprout release rules. R8 removes unused libraries and resources so the APK is small.
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions

# Keep Sprout data, pack and sync classes: they are small and include JSON models and Room helpers.
-keep class com.dirtymangotini.babybook.** { *; }

# kotlinx.serialization generated serializers and companions.
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class ** {
    public static ** Companion;
}
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# BouncyCastle is only used for Argon2 backup key derivation. Its optional provider and
# certificate classes are not used, and its large test resource files are excluded.
-dontwarn org.bouncycastle.**
-dontwarn javax.naming.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
