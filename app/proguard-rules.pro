# Reguły ProGuard/R8 dla MIKR.US Manager.
#
# W release włączamy R8 (minify) + shrinkResources: mniejszy APK, szybszy start, mniej pamięci.
# Poniżej reguły dla bibliotek korzystających z refleksji (serializacja, Retrofit, Glance, WorkManager)
# oraz dla typów, których nazwy są używane dynamicznie (enumy).

# --- Ogólne ---------------------------------------------------------------------------------
# Sygnatury/atrybuty wymagane przez Retrofit i kotlinx.serialization.
-keepattributes Signature, InnerClasses, EnclosingMethod, Exceptions
-keepattributes *Annotation*, RuntimeVisibleAnnotations, AnnotationDefault

# Czytelniejsze ślady stosu z R8.
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

# --- kotlinx.serialization -------------------------------------------------------------------
# Serializery generowane przez plugin kompilatora muszą przetrwać.
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    public static ** INSTANCE;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keep,includedescriptorclasses class dev.kkucharski.mikrusmanager.**$$serializer { *; }
-keepclassmembers class dev.kkucharski.mikrusmanager.** {
    *** Companion;
}
-keepclasseswithmembers class dev.kkucharski.mikrusmanager.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# --- Retrofit / OkHttp -----------------------------------------------------------------------
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
# Tink (z androidx.security-crypto) odwołuje się do adnotacji Error Prone obecnych tylko w kompilacji.
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# --- Glance: akcje widgetów (ActionCallback powstaje po nazwie klasy) -------------------------
-keep class * implements androidx.glance.appwidget.action.ActionCallback { public <init>(); }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }

# --- WorkManager: workery tworzone po nazwie klasy --------------------------------------------
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# --- Enumy: nazwy stałych używane przez name()/valueOf() (np. WidgetAmfetaminaState) ----------
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# --- Aplikacja -------------------------------------------------------------------------------
-keep class dev.kkucharski.mikrusmanager.MikrusApp { *; }
