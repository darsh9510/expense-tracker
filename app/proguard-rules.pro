# Rules for R8, which shrinks the app (D-13). Libraries such as Room, Hilt and Compose
# bring their own rules, so only special cases go here.

# SQLCipher (database encryption) calls into these classes from native code by name.
-keep class net.zetetic.database.** { *; }
-keepclassmembers class net.zetetic.database.** { native <methods>; }

# Google sign-in (spec 7.2): Credential Manager finds its Play services part by name.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** {
  *;
}
