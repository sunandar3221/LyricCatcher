-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

-keep class com.lyriccatcher.app.**$$serializer { *; }
-keepclassmembers class com.lyriccatcher.app.** {
    *** Companion;
}
-keepclassmembers class com.lyriccatcher.app.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}

-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn io.ktor.**
-dontwarn org.slf4j.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
