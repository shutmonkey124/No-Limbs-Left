No Limbs Left — unofficial fork, modified 2026-12-24
Based on Limb by Limb 0.4.0 by sh4de0 and contributors. Changes include Warden and horror mob support, Forge rendering fixes and a separate mod ID, resource namespace and configuration. Distributed under LGPL-3.0-only.

# Changelog

Every release of Limb by Limb, newest first. Changes waiting for the next release go under
"Unreleased"; contributors are credited next to their change.

## Unreleased

- Forge 1.20.1 adds The Man From The Fog, Hollow Steve and five selected Born in Chaos monsters.

- Fix Forge 1.20.1 renderer registration by mapping the full EnergySwirlLayer.render signature.

- Warden Rend for Forge 1.20.1 adds optional support for all four forms of The Knocker 1.5.2.

- Warden Rend adds Warden limb loss and torso splitting for Fabric 1.20.1.

## 0.4.0

The server and every player must have the same version. NeoForge and Forge refuse to connect 0.4.0 with an older
version; Fabric does not check.

### Added
- **Ragdolls**: whatever the mod leaves behind falls, folds and slides with the ground, bent at the waist, the elbows and
  the knees: a body without its head, the halves of a split body, torn-off arms, legs and heads. Nothing floats
  over an edge any more, and it falls on when the block under it goes.
- Players move them by walking into them: a head, an arm or a leg is kicked away, further at a run, a whole body
  or half of one is shoved along. They never block nor slow anyone.
- **Striking them** (left click) sends them further than walking into them: away from the blow, off to one side if struck on the
  other, harder at a run, weaker if struck again too soon.
- **Villagers, wandering traders and witches** can be grabbed and torn apart like anyone: their arms uncross when they are
  held. Without arms they no longer trade, nor drink or throw potions. Villagers remember who did it.
- **Iron golems**: the grab key has you climb on their back. They stagger about and throw you off after a few
  seconds, and are after you then, unless a player built them. Arms, legs and head come off in bent plates and sparks. A golem
  hits half as hard with one arm, not at all without; without legs, it hauls itself along.
- **Spiders and cave spiders**: the wheel picks two neighbouring legs, torn off one after the other. They sink, limp and stop
  leaping as they lose legs. Their blood is green.
- **Creepers**: held, their fuse burns much slower than usual. Only the head comes off; starting to tear it off defuses them.
  Too late, and they explode in your hands.

### Fixed
- Split in half: the tear starts from the very top of the head, hat included, and no longer before the hands pull.
- The body no longer jumps back up when its head has been torn off and it is not let go at once.

## 0.3.0

The server and every player must have the same version: tearing takes longer than in 0.2.1, and each
side counts the time itself. NeoForge and Forge refuse to connect 0.3.0 with an older version; Fabric does
not check.

### Added
- **A body stays when it loses its head**: a player or a mob dead of it topples, with its armour, its stumps and its
  bleeding neck, and lies there for a minute instead of vanishing. A respawned player finds their old body
  where it fell.

### Changed
- **Tearing off an arm or a leg** happens little by little: the joint holds, pops out, the clothes and the
  skin split, the muscle rips and the last tendons snap one by one. An arm goes after 1.3 seconds and a
  leg after 1.55 (0.85 before).
- **Tearing off a head** too: the neck stretches, cracks and rips open before the head comes up (1.5 seconds,
  0.95 before), then the spine comes out in heaves, threads of flesh still tying it to the body. The head
  keeps its helmet, and no longer fills the grabber's view.
- **Split in half**: the tear creeps down in jerks, with far more tissue stretching and snapping between the
  halves, darker insides, and the helmet, the chestplate and the outer clothes cut with the body.
- Wounds are redrawn: fat, muscle bundles, broken bone or a joint come apart, hanging shreds. Skeletons and
  armour stands break in their own way. Torn-off limbs are limp.
- Blood runs down walls, gathers in pools, dries darker and fades.
- Stumps and torn limbs are drawn more simply from afar, which is faster with many of them in view.

### Fixed
- With Sodium, Iris and a shader pack (Minecraft 1.21.1 and 26.3), parts of bodies drawn by the mod no longer turn
  black or flicker.
- Skeletons: the neck and the spine show when the head is torn off.
- An enderman split in half keeps its legs with its hips.
- The grabber's arms no longer jump when they let go, nor when a split begins.
- A thrown head's spine no longer flips over.
- Illagers keep their arms uncrossed while held, and their torn-off limbs are drawn at the right size.

## 0.2.1

### Fixed
- Fabric: the mod no longer asks for a newer Fabric Loader than Fabric API does. It now loads on Fabric
  Loader 0.19.3 or newer on Minecraft 26.3 (0.20.1 before), and 0.16.10 or newer on 1.21.1 and 1.20.1
  (0.16.14 before).

## 0.2.0

### Added
- **Split in half**: a button in the bottom left corner of the limb wheel. The grabber sets the body down,
  takes its skull in both hands and tears it in two down the middle, the spine split along its length;
  each half bends away like a ruler pushed at its tip, then they fall to either side and lie on the
  ground for a minute, the cut facing up. It kills, the grabber credited. Players and humanoid mobs
  (grown ones), both hands needed.
- Blood splatters and bits of flesh fall when the block under them is broken.

### Fixed
- Minecraft 1.20.1 and 1.21.1: after a grab tore off a limb or the head, the next body of the same kind
  could be drawn with a stretched limb or its head off its neck.
- NeoForge 26.3: no more warning screen at launch about the mod's icon (`iconFile` instead of the
  deprecated `logoFile`).

## 0.1.1

### Changed
- Limb by Limb is now free software, under the GNU Lesser General Public License, version 3 only
  (`LICENSE`, `COPYING`, `NOTICE`). The name and the logo stay with the official project.
- The mod has its icon in the mod lists (NeoForge, Forge, Mod Menu), with links to its official page,
  its source code and its issue tracker.

## 0.1.0

First public release (beta).

### Features
- **Grab** (G): lift a player or a humanoid mob and hold them in front of you.
- **Limb wheel** (right click while holding): pick an arm, a leg or the head; your hand grips it, pulls
  and tears it off.
- **Stumps and severed limbs**: torn skin, flesh and bone in the body's own skin; severed limbs fly off,
  bounce and stay on the ground for a minute.
- **Blood**: spurts, drips and splatters on the ground and walls. Can be turned off (Gore setting).
- **Decapitation**: the head comes off with the whole spine, and it kills. The victim's camera films the
  scene.
- **Handicaps**: hop on one leg, crawl without legs, no movement without limbs.
- **Mobs**: zombies, skeletons, piglins, illagers, endermen and armor stands, each with its own stumps;
  skeletons crack, armor stands splinter.
- **First-person body** (B) and a **settings screen** (K, Config button, Mod Menu on Fabric).
- `/limb` command for operators.

### Known issues
- On 26.3, G clashes with vanilla's quick actions key: rebind one.
- Nothing is saved: limbs come back on reconnect, and unloaded mobs come back whole.
