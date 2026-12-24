<p align="center"><img src="src/main/resources/assets/limbbylimb/icon.png" alt="Limb by Limb" width="160"></p>

# Limb by Limb

Realistic dismemberment for Minecraft. Grab a player or a mob, lift them off the ground, pick a limb on
a wheel and tear it off. The head comes last, spine and all.

**Download** on [CurseForge](https://www.curseforge.com/minecraft/mc-mods/limb-by-limb), the only
official page. This repository holds the source code, the issues and the
[changelog](CHANGELOG.md). Status: in development (0.4.0).

## Features

- **Grab** (G) a player or a humanoid mob and hold them in front of you, legs kicking.
- **Tear off** the limb you pick on a wheel (right click while holding): the hand grips it and
  pulls, the joint holds, then skin, muscle and tendons give one after another, leaving a torn stump of
  skin, flesh and bone, in the body's own skin.
- **Decapitation**: the neck stretches and rips, the head comes off with the whole spine, and it kills. The victim's camera films the
  scene from the side. The body falls and stays on the ground for a minute, as it was dressed.
- **Split in half** (the button in the corner of the wheel): the body is set down, both hands take the
  skull, and it is torn in two down the middle, spine and all, each half bending away as the tear runs
  down; the halves fall to either side and lie there, the cut showing.
- **Blood** that spurts, runs down walls and pools on the ground (can be turned off).
- **Ragdolls**: torn-off limbs and heads, beheaded bodies and split halves fall, fold over edges and tumble down steps. Walk
  into a head to kick it, into a body to shove it along, or strike them (left click): they fly off away from the blow, further
  at a run, and to the side they were not struck on. They lie there for a minute.
- **Missing limbs matter**: hop on one leg, crawl without legs, no move at all without limbs; a mob
  without arms cannot hit, and drops its bow.
- **Mobs** built like a player: zombies, skeletons (bone, no blood), piglins, illagers, endermen, villagers, wandering
  traders, witches, and armour stands (wood).
- **Iron golems**, too heavy to lift: climb on their back (G) and tear them apart from there, before they throw you off.
- **Spiders**: their legs come off two by two, one after the other, and their blood is green.
- **Creepers**: grabbed, one lights its fuse, which burns slowly in your hands. Tear its head off to defuse it, or else.
- **Your own body** in first person (B), a **settings screen** (K), and a `/limb` command for operators.

The mod works client and server side; its networking is optional, so a client with the mod can join a
server without it, and the other way around. Limbs and grabbing need it on the server, in the same
version as the players'.

## Versions

One jar per Minecraft version and loader, each doing the same:

| Minecraft | NeoForge | Forge | Fabric |
|---|---|---|---|
| 26.3 | 26.3 or newer | | Loader 0.19.3+, Fabric API |
| 1.21.1 | 21.1 or newer | 52 or newer | Loader 0.16.10+, Fabric API |
| 1.20.1 | 47 or newer | the NeoForge jar (Forge 47) | Loader 0.16.10+, Fabric API |

Take the jar whose name ends with your version and loader (`limbbylimb-0.4.0+1.21.1-neoforge.jar`) and
put it in the `mods` folder, on the server too. On Fabric, [Mod Menu](https://modrinth.com/mod/modmenu)
is optional and opens the settings screen. Shaders: tried with Iris, Sodium and Complementary
Reimagined on 26.3 and 1.21.1 NeoForge.

## Keys and command

| Key | |
|---|---|
| **G** | Grab the player or mob in front of you; again to let go. |
| **Right click** while holding | Open the limb wheel and tear off the part you pick, or press **Split in half**. |
| **B** | Show or hide your own body in first person. |
| **K** | Open the settings screen. |

Keys can be changed in Options > Controls, category Limb by Limb. On 26.3, vanilla also binds G (quick
actions): rebind one of them.

```
/limb <targets> <right_arm|left_arm|right_leg|left_leg|head|all> <remove|restore>
```

Permission level 2. `all remove` takes the four limbs but not the head; `all restore` gives everything
back.

## Settings

Changed from the settings screen (K, or the mod list's Config button), or by hand in the game's `config`
folder; changes apply at once. On another server, the server's settings are greyed out.

| Setting | File | Default | |
|---|---|---|---|
| `gore` | client | `true` | Blood, flesh and bone. `false`: same torn shapes in the skin's colours, no red. |
| `first_person_body` | client | `true` | See your own body when looking down (B switches it for the session). |
| `severed_limb_seconds` | server | `60` | How long a torn-off limb lies on the ground (1 to 3600). |
| `allow_grabbing` | server | `true` | Whether players can grab each other and mobs. |
| `grab_long_arms` | server | `true` | A grabber's arms grow long, so the one held is seen whole. |
| `decapitation_kills` | server | `true` | Whether losing the head kills. |

The files are `config/limbbylimb-client.properties` and `config/limbbylimb-server.properties`.

## For other mods

Depend on Limb by Limb and use `fr.limbbylimb.api` only:

- `LimbRules` (server): decide who may grab whom among players, react to a decapitation and decide
  whether it kills;
- `client.ClientLimbHooks`: take over the local player's movement (the mod's movement handicaps then
  stand aside).

Everything outside `fr.limbbylimb.api` may change without notice.

## Building

Gradle needs a Java 25 runtime; the toolchains for Java 21 and 17 are downloaded by Gradle. One source
tree builds every target with [Stonecutter](https://stonecutter.kikugie.dev/): `26.3-neoforge`,
`26.3-fabric`, `1.21.1-neoforge`, `1.21.1-forge`, `1.21.1-fabric`, `1.20.1-neoforge`, `1.20.1-fabric`.

```
gradlew build                       # every jar, in versions/<target>/build/libs/
gradlew :1.21.1-fabric:build        # one target
gradlew :1.21.1-fabric:runClient    # development client
gradlew :1.21.1-fabric:runAutotest  # automated visual test, with screenshots
```

On `1.21.1-forge`, the jar to install is the one without a classifier (`-slim` lacks MixinExtras).
GitHub Actions builds every target for each pull request; [AGENTS.md](AGENTS.md) explains the layout,
the tests and the pitfalls.

## Contributing

Bug fixes, compatibility with other mods, more mobs, translations and ports to other versions are
welcome. When a change would help every player, please send it as a pull request rather than a fork or
an add-on: it then ships in the official mod, and you are credited in the changelog. See
[CONTRIBUTING.md](CONTRIBUTING.md).

## License

[LGPL-3.0-only](LICENSE) (with the [GPL-3.0](COPYING) it builds on). You can play the mod, put it in any
modpack, and depend on it from a mod under any license; a modified version you distribute, or code taken
from this one, stays under the LGPL with its source available. The name "Limb by Limb" and its logo are
not covered: a fork needs a name, a mod id and an icon of its own (see [NOTICE](NOTICE)).

Limb by Limb is not an official Minecraft product and is not associated with Mojang or Microsoft.
