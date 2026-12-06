# Add project specific ProGuard rules here.
-keep class com.example.strikeforce.model.** { *; }
-keep class com.example.strikeforce.engine.** { *; }
-keep class com.example.strikeforce.viewmodel.** { *; }
-keep class com.example.strikeforce.renderer.** { *; }
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
  public <init>(android.app.Application);
}
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
  <fields>;
}
-dontwarn javax.annotation.**
