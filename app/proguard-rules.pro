# Keep Shizuku UserService
-keep class com.olegsvs.screenoffonphonecall.service.ScreenOffUserService {
    public <init>();
    public <init>(android.content.Context);
}

# Keep AIDL interfaces
-keep class com.olegsvs.screenoffonphonecall.IScreenOffService { *; }
-keep class com.olegsvs.screenoffonphonecall.IScreenOffService$* { *; }

# Keep hidden API stub
-keep class com.olegsvs.screenoffonphonecall.stub.** { *; }

# Keep annotations
-keepattributes *Annotation*
