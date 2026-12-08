# Fold Atlas v17 reference migration
This branch copies all 1000 exact v14 HTML maps, original chapter art and reference title panels, with measured locale-specific HUD and control positions from the actual browser layout. The APK executes Kotlin Canvas, Kotlin physics, native audio, native controls and Android Keystore save protection; no HTML or JS runtime. Original HTML is used only in the build pipeline to extract assets/data and measure the reference. Dynamic title/menu and rendering differences remain; this is not a verified pixel-identical port. The campaign replay must pass before packaging. Existing v15/v16 branches are unchanged.

## v18 Android interface update
The startup screen uses the exact same verified original orb and charge-portal frames as the live game. The loader runs only during actual preparation. Atlas tiles are 60 logical pixels high in portrait (5 columns) and 65 in landscape (10 columns); the main menu is compact and uses live native controls for all settings states. No campaign, physics or integrity-check changes. Test APK is signed with a temporary CI key.

## v19
Removed unused v17 baked title panels and redundant tile atlases. Pixel-exact lossless WebP packing of remaining atlases with decoded RGBA equality check. Darkness uses the original 32px/cell radial fog, explored-area memory and separate alpha compositing buffer. No changes to level maps or physics.

## v20
All 20 original Codex illustrations exported from drawMech, per theme, validated nonempty and unique. Intro cards reuse the same icons and original intro data. Continuous Kotlin animations for portal rings, traps, sentinel eyes, key/bonus, gravity, laser warning and doors; eased mirrors, particles, score floaters, animated target marker, fading trail and initial chamber reveal. No change to puzzle physics, compact menu, fog or protected saves. No additional frame sequences for these continuous effects.

## v21 certified progressive campaign
Preserves the first nine authored chambers. New maps combine mandatory mirror, timed pulse/laser, portal and key gates; protected charge/prism dependencies; growing-tree room graphs and optional trap side alcoves. Candidate filtering uses the actual Kotlin physics, five game modes and shifted starting phase; the campaign is sorted by measured action/rotation/wait cost within chapters. Original textures are baked for exactly the certified maps. Includes per-level CSV report. Restart always restores the chamber; requesting a blocked hint removes user barriers. Not a proof that every possible arbitrary player sequence can be completed without a restart.
