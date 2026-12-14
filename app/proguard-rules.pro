# kotlinx.serialization ships its own consumer rules; keep the saved-profile model explicitly anyway.
-keep,includedescriptorclasses class com.herorush.game.progression.**$$serializer { *; }
-keepclassmembers class com.herorush.game.progression.** {
    *** Companion;
}
