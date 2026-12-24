package app.template.patches.twitter

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.patch
import app.template.patches.shared.Constants.COMPATIBILITY_TWITTER
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction

@Suppress("unused")
val xForceHideSensitiveMediaPatch = patch(
    name = "Force hide sensitive media",
    description = "Forces 'Display sensitive media' OFF and DM NSFW media filtering ON, overriding your X account settings.",
    default = true
) {
    compatibleWith(COMPATIBILITY_TWITTER)

    execute {
        // Always return Boolean.FALSE for getDisplay_sensitive_media()
        DisplaySensitiveMediaGetterFingerprint.method.addInstructions(
            0,
            """
                sget-object v0, Ljava/lang/Boolean;->FALSE:Ljava/lang/Boolean;
                return-object v0
            """.trimIndent()
        )

        // Always return Boolean.TRUE for getExt_dm_nsfw_media_filter()
        DmNsfwMediaFilterGetterFingerprint.method.addInstructions(
            0,
            """
                sget-object v0, Ljava/lang/Boolean;->TRUE:Ljava/lang/Boolean;
                return-object v0
            """.trimIndent()
        )
    }
}

@Suppress("unused")
val xHideSensitiveMediaSettingsPatch = patch(
    name = "Hide sensitive media settings",
    description = "Removes the Sensitive media settings entry from X Settings search and the 'Content you see' menu so the toggle cannot be turned on.",
    default = true
) {
    compatibleWith(COMPATIBILITY_TWITTER)

    execute {
        // 1. Return empty list from SensitiveMediaSettingsProvider (Settings search)
        SensitiveMediaSettingsListFingerprint.method.addInstructions(
            0,
            """
                invoke-static {}, Lkotlin/collections/CollectionsKt;->emptyList()Ljava/util/List;
                move-result-object v0
                return-object v0
            """.trimIndent()
        )

        // 2. Skip adding the Sensitive media row in ContentYouSeeSettingsList
        ContentYouSeeSettingsListFingerprint.method.apply {
            val insns = implementation!!.instructions.toList()
            val literalIdx = insns.indexOfFirst {
                it is NarrowLiteralInstruction && it.narrowLiteral == 0x7f133af6
            }
            if (literalIdx != -1) {
                for (i in (literalIdx + 1) until insns.size) {
                    if (insns[i].opcode == Opcode.INVOKE_INTERFACE) {
                        replaceInstruction(i, "nop")
                        if (i + 1 < insns.size && insns[i + 1].opcode == Opcode.MOVE_RESULT) {
                            replaceInstruction(i + 1, "nop")
                        }
                        break
                    }
                }
            }
        }
    }
}

@Suppress("unused")
val xForceSearchSafeModePatch = patch(
    name = "Force search safe mode",
    description = "Forces SearchSafetySettings.hideSensitiveContent to TRUE so X Search always hides sensitive content.",
    default = true
) {
    compatibleWith(COMPATIBILITY_TWITTER)

    execute {
        SearchSafetySettingsInitFingerprint.method.addInstructions(
            0,
            """
                sget-object p1, Ljava/lang/Boolean;->TRUE:Ljava/lang/Boolean;
            """.trimIndent()
        )
    }
}

@Suppress("unused")
val xForceSensitiveMediaInterstitialPatch = patch(
    name = "Force sensitive media blur (no VPN)",
    description = "Forces sensitive-flagged media (adultContent / graphicViolence) to stay blurred even when X's server omits the interstitial (e.g. without a VPN).",
    default = true
) {
    compatibleWith(COMPATIBILITY_TWITTER)

    extendWith("extensions/extension.mpe")

    execute {
        SensitiveMediaPresenterFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, Lapp/template/extension/XSensitiveMediaHelper;->ensureInterstitial(Ljava/lang/Object;)V
            """.trimIndent()
        )
    }
}

@Suppress("unused")
val xTextOnlyModePatch = patch(
    name = "Text-only mode",
    description = "Optional mode: removes all images, GIFs, and videos from X posts so only text posts are shown.",
    default = false
) {
    compatibleWith(COMPATIBILITY_TWITTER)

    execute {
        PostContentMediaListFingerprint.method.addInstructions(
            0,
            """
                invoke-static {}, Lkotlin/collections/CollectionsKt;->emptyList()Ljava/util/List;
                move-result-object v0
                invoke-static { v0 }, Lkotlinx/collections/immutable/a;->N(Ljava/lang/Iterable;)Lkotlinx/collections/immutable/d;
                move-result-object v0
                return-object v0
            """.trimIndent()
        )
    }
}

@Suppress("unused")
val xFollowingOnlyMediaPatch = patch(
    name = "Following-only media",
    description = "Optional mode: shows images and videos only from accounts you follow. Posts from other accounts render as text-only.",
    default = false
) {
    compatibleWith(COMPATIBILITY_TWITTER)

    execute {
        PostContentMediaListFingerprint.method.addInstructions(
            0,
            """
                invoke-virtual { p0 }, Lcom/x/models/v0;->c()Lcom/x/models/rh;
                move-result-object v0
                if-eqz v0, :hide_media
                invoke-interface { v0 }, Lcom/x/models/rh;->p()Lcom/x/models/j3;
                move-result-object v0
                if-eqz v0, :hide_media
                iget-boolean v0, v0, Lcom/x/models/j3;->a:Z
                if-nez v0, :allow_media
                :hide_media
                invoke-static {}, Lkotlin/collections/CollectionsKt;->emptyList()Ljava/util/List;
                move-result-object v0
                invoke-static { v0 }, Lkotlinx/collections/immutable/a;->N(Ljava/lang/Iterable;)Lkotlinx/collections/immutable/d;
                move-result-object v0
                return-object v0
                :allow_media
                nop
            """.trimIndent()
        )
    }
}

@Suppress("unused")
val xLockSensitiveMediaBlurPatch = patch(
    name = "Lock NSFW blur overlay",
    description = "Hides the 'Show' button on blurred sensitive media overlays so adult/sensitive content stays permanently blurred.",
    default = true
) {
    compatibleWith(COMPATIBILITY_TWITTER)

    execute {
        // Force parameter p8 (showActionButton) = false in the sensitive media interstitial overlay.
        SensitiveMediaInterstitialOverlayFingerprint.method.addInstructions(
            0,
            """
                const/16 p8, 0x0
            """.trimIndent()
        )
    }
}
