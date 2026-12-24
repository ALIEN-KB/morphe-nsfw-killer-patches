package app.template.patches.reddit

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch
import app.template.patches.shared.Constants.COMPATIBILITY_REDDIT

@Suppress("unused")
val redditForceHideNsfwPatch = patch(
    name = "Force hide NSFW content",
    description = "Forces 'Show NSFW (18+)' OFF and 'Blur NSFW images' ON for both logged-in and Anonymous/Incognito sessions.",
    default = true
) {
    compatibleWith(COMPATIBILITY_REDDIT)

    execute {
        AccountPrefsOver18Fingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """.trimIndent()
        )

        AccountPrefsSearchOver18Fingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """.trimIndent()
        )

        AccountPrefsNoProfanityFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x1
                return v0
            """.trimIndent()
        )

        AccountPrefsHideProfileNsfwFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x1
                return v0
            """.trimIndent()
        )

        PrefRepoIsOver18Fingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """.trimIndent()
        )

        PrefRepoIsBlurNsfwFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x1
                return v0
            """.trimIndent()
        )
    }
}

@Suppress("unused")
val redditLockNsfwSettingsPatch = patch(
    name = "Lock NSFW settings toggles",
    description = "Disables the 'Show NSFW (18+)' and 'Blur NSFW images' switches in Reddit Settings so they cannot be turned off.",
    default = true
) {
    compatibleWith(COMPATIBILITY_REDDIT)

    execute {
        // Ignore all toggle events on the "Show NSFW (18+)" settings screen.
        Over18SettingsEventHandlerFingerprint.method.addInstructions(
            0,
            """
                return-void
            """.trimIndent()
        )

        // Lock the "Blur NSFW images" switch: over18=false, blurNsfw=true, enabled=false.
        BlurNsfwSettingsSwitchFingerprint.method.addInstructions(
            0,
            """
                const/4 p1, 0x0
                const/4 p2, 0x1
                const/4 p3, 0x0
            """.trimIndent()
        )
    }
}

@Suppress("unused")
val redditTextOnlyModePatch = patch(
    name = "Text-only mode",
    description = "Optional mode: removes all images, videos, and media previews from Reddit posts so only text posts are shown.",
    default = false
) {
    compatibleWith(COMPATIBILITY_REDDIT)

    execute {
        LinkGetMediaFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return-object v0
            """.trimIndent()
        )

        LinkGetPreviewFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return-object v0
            """.trimIndent()
        )

        LinkGetMediaMetadataFingerprint.method.addInstructions(
            0,
            """
                invoke-static {}, Lkotlin/collections/MapsKt;->emptyMap()Ljava/util/Map;
                move-result-object v0
                return-object v0
            """.trimIndent()
        )

        LinkIsVideoFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """.trimIndent()
        )
    }
}

@Suppress("unused")
val redditFollowingOnlyMediaPatch = patch(
    name = "Following-only media",
    description = "Optional mode: shows images and videos only from subreddits you are subscribed to. Unjoined subreddits render as text-only.",
    default = false
) {
    compatibleWith(COMPATIBILITY_REDDIT)

    execute {
        LinkGetMediaFingerprint.method.addInstructions(
            0,
            """
                iget-boolean v0, p0, Lcom/reddit/domain/model/Link;->subscribed:Z
                if-nez v0, :allow
                const/4 v0, 0x0
                return-object v0
                :allow
                nop
            """.trimIndent()
        )

        LinkGetPreviewFingerprint.method.addInstructions(
            0,
            """
                iget-boolean v0, p0, Lcom/reddit/domain/model/Link;->subscribed:Z
                if-nez v0, :allow
                const/4 v0, 0x0
                return-object v0
                :allow
                nop
            """.trimIndent()
        )

        LinkGetMediaMetadataFingerprint.method.addInstructions(
            0,
            """
                iget-boolean v0, p0, Lcom/reddit/domain/model/Link;->subscribed:Z
                if-nez v0, :allow
                invoke-static {}, Lkotlin/collections/MapsKt;->emptyMap()Ljava/util/Map;
                move-result-object v0
                return-object v0
                :allow
                nop
            """.trimIndent()
        )

        LinkIsVideoFingerprint.method.addInstructions(
            0,
            """
                iget-boolean v0, p0, Lcom/reddit/domain/model/Link;->subscribed:Z
                if-nez v0, :allow
                const/4 v0, 0x0
                return v0
                :allow
                nop
            """.trimIndent()
        )
    }
}
