# R8 rules for AKRPlay release builds.
# Compose, Firebase, Credentials, Coroutines and OkHttp ship their own consumer rules.
# The app parses JSON with org.json (no reflection) and runs Stockfish as a native
# process from libstockfish.so, so almost nothing needs to be kept by hand.

# Readable crash traces (obfuscated names, original file/line numbers kept)
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# OkHttp optional TLS providers that are not on Android
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**

# Google Sign-In / Credentials parse their own token classes
-keep class com.google.android.libraries.identity.googleid.** { *; }
