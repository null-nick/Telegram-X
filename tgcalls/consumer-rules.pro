# WebRTC

# Keep items annotated with @CalledByNative
-keep @org.webrtc.CalledByNative public class *
-keepclassmembers class * {
    @org.webrtc.CalledByNative *;
}

# Keep items annotated with @CalledByNativeUnchecked
-keep @org.webrtc.CalledByNativeUnchecked public class *
-keepclassmembers class * {
    @org.webrtc.CalledByNativeUnchecked *;
}

-keep class org.webrtc.** { *; }
-keepclassmembers class org.webrtc.** { *; }
# jni_zero
-keepclasseswithmembers,includedescriptorclasses,allowaccessmodification class ** {
  @org.jni_zero.AccessedByNative <fields>;
}
-keepclasseswithmembers,includedescriptorclasses,allowaccessmodification class ** {
  @org.jni_zero.CalledByNative <methods>;
}
-keepclasseswithmembers,includedescriptorclasses,allowaccessmodification class ** {
  @org.jni_zero.CalledByNativeUnchecked <methods>;
}
-keepclasseswithmembernames,includedescriptorclasses,allowaccessmodification class org.jni_zero.GEN_JNI {
  native <methods>;
}

# NTgCalls
-keep class io.github.pytgcalls.** { *; }
-keepclassmembers class io.github.pytgcalls.** { *; }
-dontwarn org.jni_zero.JniZeroJni
-keep class org.jni_zero.JniZeroJni { *; }
