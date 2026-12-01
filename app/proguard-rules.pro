# SCP Online Database ProGuard / R8 rules
-keepattributes *Annotation*
-keepattributes Signature, InnerClasses, EnclosingMethod

# kotlinx.serialization
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-dontwarn kotlinx.serialization.json.**
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.scponlinedb.android.**$$serializer { *; }
-keepclassmembers class com.scponlinedb.android.** {
    *** Companion;
}
-keepclasseswithmembers class com.scponlinedb.android.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# WebView JS Bridge
-keepclassmembers class com.scponlinedb.android.ui.reader.** {
    @android.webkit.JavascriptInterface <methods>;
}

# OkHttp / Jsoup
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.jsoup.**
