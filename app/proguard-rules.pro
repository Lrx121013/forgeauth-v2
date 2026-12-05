# keep 规则仅作防线（spec D-24）；release 实际 minify=false，见 app/build.gradle.kts
-keep class androidx.startup.** { *; }
-keep class com.google.android.gms.profileinstall.** { *; }
-keepclassmembers class * implements java.io.Externalizable {
    public void writeExternal(java.io.ObjectOutput);
    public void readExternal(java.io.ObjectInput);
}
-dontwarn org.bouncycastle.**
-dontwarn javax.naming.**
