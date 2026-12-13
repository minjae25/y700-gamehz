# Shizuku instantiates UserService via reflection by class name (UID 2000 process)
-keep class com.y700.gamehz.RefreshRateUserService { *; }

# Keep AIDL IPC interfaces, Stubs, and Proxies
-keep interface com.y700.gamehz.IRefreshRateService { *; }
-keep class com.y700.gamehz.IRefreshRateService$** { *; }

# Keep Shizuku API/Provider classes used for binder & UserService lifecycle
-keep class rikka.shizuku.** { *; }

# Preserve Enum names/values used in SharedPreferences & rememberSaveable state
-keepclassmembers enum com.y700.gamehz.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Hidden/system framework APIs accessed dynamically inside privileged UserService
-dontwarn rikka.shizuku.**
-dontwarn zui.lsr.**
-dontwarn android.os.ServiceManager
-dontwarn android.os.SystemProperties
