# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
    <fields>;
}
-keep,allowobfuscation,allowshrinking interface kotlinx.serialization.KSerializer
-keepclassmembers class **$$serializer {
    <fields>;
    <methods>;
}

# Room entities, DAOs & database
-keep class com.kerala.roadguard.data.local.** { *; }
-keep class com.kerala.roadguard.data.seed.CameraSeedDto { *; }

# Android Auto Car App Library services & screens
-keep class com.kerala.roadguard.car.** extends androidx.car.app.CarAppService { *; }
-keep class androidx.car.app.** { *; }

# WorkManager worker constructor (direct flavor only)
-dontwarn androidx.work.**
-keep class com.kerala.roadguard.update.UpdateNotificationWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
