
-keepattributes Signature,*Annotation*
-keep class kotlin.Metadata { *; }

-keep class androidx.compose.** { *; }
-keep class com.anonymousbeta.echor.** { *; }

-dontwarn javax.annotation.**
