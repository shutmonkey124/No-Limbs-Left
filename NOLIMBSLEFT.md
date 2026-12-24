# No Limbs Left 0.4.0

Unofficial Forge 1.20.1 fork of [Limb by Limb v0.4.0](https://github.com/sh4de0/limb-by-limb/tree/v0.4.0). See LICENSE, COPYING and NOTICE. 

## Install

Close the game. Keep one No Limbs Left JAR in the Forge profile. Move the original Limb by Limb and any previous Warden Rend or Marrowrift builds out of mods first. The new Forge ID is nolimbsleft. Back up existing worlds first. Old severed entities and saved state may disappear. Move custom settings over manually from limbbylimb-client.properties and limbbylimb-server.properties to nolimbsleft-client.properties and nolimbsleft-server.properties. Use Java 17 and Forge 47.4.32 as in the azet profile. Hollow Steve 4.1.0 specifies Forge 47.4.27 or newer and GeckoLib 4.8.4 through 4.x. Match the mod set on the server and participating clients.

Install [GeckoLib 4.8.6](https://modrinth.com/mod/geckolib/version/l8N3pwg6) with any of the following optional mods. Each link points to the Forge 1.20.1 build inspected for this release.

- [The Man From The Fog 1.4](https://modrinth.com/mod/the-man-from-the-fog/version/iAoDHcJv)
- [Hollow Steve 4.1.0](https://modrinth.com/mod/hollowsteve/version/pg7VM75o)
- [Born in Chaos 1.7.5](https://modrinth.com/mod/borninchaos/version/8wmEhUSt)

Warden support is included. [The Knocker 1.5.2](https://modrinth.com/mod/the-knocker/version/WDUdi6LI) remains optional. No third-party mob mods, models or textures are bundled.

## Quick check in a spare world

Use Normal difficulty with cheats. Try one of these at a time. Press G while facing the mob at close range and right-click to use the limb wheel. Try removing an arm, then release with G. Check the original arm and glow disappear, the detached part has the matching skin and a second mob remains intact. Use a fresh target for each fatal action.

    /summon man:managgresive ~ ~ ~2
    /summon born_in_chaos_v1:nightmare_stalker ~ ~ ~2
    /summon born_in_chaos_v1:zombie_bruiser ~ ~ ~2
    /summon born_in_chaos_v1:skeleton_thrasher ~ ~ ~2
    /summon born_in_chaos_v1:seared_spirit ~ ~ ~2
    /summon born_in_chaos_v1:zombie_clown ~ ~ ~2

Test Hollow Steve (hollowreborn:stalker) through its normal encounter. Its encounter director can discard an unowned summon. The Man's two stalking variants are included alongside the aggressive variant. The hanging prop is excluded. The Thrasher, Spirit and Clown also have non-despawning variants with the same models. No other Born in Chaos IDs were added.

## Implementation and limits

HostileRig defines the allowlist and attachment points. GeoRenderMixin skips missing bone subtrees during ordinary animation. GeoBodies reads baked bone hierarchies, rotations, cubes and texture coordinates at runtime for grabs, head removal, drops and the existing split renderer. The Thrasher uses bone effects. Custom encounter behavior pauses during holds for Hollow Steve, the Man and Nightmare Stalker's chase procedure. Other mod events, immunities, rewards and state changes remain under those mods' control.

The predecessor passed a headless bone grouping check. This renamed build needs gameplay verification. The Forge annotation processor warns about EnergySwirlLayer's generic signature. The release guard verifies both mapped selectors against the expected 1.20.1 names. No in-game testing was performed for this build. Grabs, split physics, death scripts, skins, shader interactions, resource packs and multiplayer need in-game verification. Held poses use rest geometry and the base texture, so animated glow overlays are omitted while held and on detached parts. Hand reach, wound bounds and collisions are approximate for oversized or bent limbs. If another mod replaces an entity with a new UUID it may regain limbs. Severed pieces rely on the client having seen the source entity.

## Build locally

Use JDK 25 for Gradle, JDK 17 for the Minecraft toolchain. In the NoLimbsLeft project directory, create libs and place the linked GeckoLib file there as geckolib-forge-1.20.1-4.8.6.jar (compile only). Set JAVA_HOME to JDK 25 and JDK17_HOME to JDK 17, then run in PowerShell

    .\gradlew.bat "-Porg.gradle.java.installations.paths=$env:JDK17_HOME" :1.20.1-neoforge:build --configure-on-demand --no-configuration-cache --max-workers=4

The upstream legacy 1.20.1-neoforge target uses Forge 47 mappings. Use its reobfuscated JAR from versions/1.20.1-neoforge/build/libs. The delivered JAR was renamed for clarity. This fork targets only the Forge 1.20.1 build.
