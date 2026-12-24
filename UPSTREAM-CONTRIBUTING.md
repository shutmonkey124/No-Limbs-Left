# Contributing to Limb by Limb

Thanks for wanting to help. Contributions go through pull requests, and I review each one before
merging. I'd rather take a few careful changes than many rushed ones, and sometimes I'll turn down a
good change because it doesn't fit where the mod is going.

You can work on it with an AI agent or entirely by hand. If you use an agent, start with the next
section. Otherwise you can skip to [Before you start](#before-you-start).

## Using an agent

Pick a strong, recent model. You don't need the most expensive one, but something like Claude Opus, or
the best model from OpenAI or Google, copes much better with this codebase: seven builds from a single
source tree, two generations of Minecraft rendering, and mixins on three loaders. Use a cheaper model
if that's what you have access to. I'm asking because I care about clean, readable code that's easy to
maintain.

Make sure the agent reads [AGENTS.md](AGENTS.md), which explains the architecture, the commands, the
tests and the usual pitfalls. Codex, Cursor and most other agents read `AGENTS.md` on their own. Claude
Code reads `CLAUDE.md` instead: create one (it is ignored by git) whose first line is `@AGENTS.md`.

You are responsible for the code you submit, even if an agent wrote it. Before opening a pull request,
read the whole diff, run the tests, look at the screenshots, and remove anything the agent added that
the change doesn't need.

## Before you start

If you want to add a feature or change how the mod plays, open an issue first so we can agree on it. Bug
fixes can go straight to a pull request.

Things I'm happy to see:

- bug fixes;
- compatibility with other mods;
- support for more mobs;
- ports to other Minecraft versions or loaders (see [Ports](#ports));
- translations (see [Translations](#translations)).

I won't merge a change that adds a required dependency on another mod, or one that breaks any of the
seven builds.

### Pull request, add-on or fork?

If your change would help everyone who plays the mod, please send it here as a pull request rather than
publishing it as a fork or an add-on. Players then get it with the official mod, from a single page, and
it keeps working when the mod is updated. Everyone whose pull request is merged is credited in the
changelog of the release that ships it.

An add-on built on the API in `fr.limbbylimb.api` is the better choice for something that only suits
some games: the rules of a minigame, new weapons, effects not every player would want. An add-on
declares Limb by Limb as a dependency; it can use any license.

If you do publish a fork, the license allows it, but the name and the logo stay with this project: give
it a name, a mod id and an icon of its own, and say it is not the official mod (see [NOTICE](NOTICE)).

### Ports

Every Minecraft version and loader is a Stonecutter node built from the same source tree, so a port to a
new version is a new node in this repository, not a separate project. Add it to `settings.gradle.kts`
and `stonecutter.properties.toml`, then handle what differs with Stonecutter comments, string
replacements or `mc1`/`mc26` classes, as explained in [AGENTS.md](AGENTS.md#versions-and-loaders).
Please open an issue first, so we can agree on the version and on who keeps it working.

### Translations

Copy `src/main/resources/assets/limbbylimb/lang/en_us.json` to the file of your language (`fr_fr.json`,
`de_de.json`, `pt_br.json`...) and translate the values, keeping the keys and the placeholders (`%s`,
`%1$s`, `%2$s`). Check it in game with your language selected.

## Building and testing

Gradle needs JDK 25. The older Minecraft versions also need JDK 21 and 17, which Gradle can download for
you.

```powershell
.\gradlew.bat build                    # build every jar
.\gradlew.bat :<node>:runClient        # play on one node, for example :1.21.1-fabric:runClient
.\gradlew.bat :<node>:runAutotest      # run the automated test
```

When the test passes, the game's `logs/latest.log` ends with `RESULT: OK`, and its `screenshots/` folder
has the captures. [AGENTS.md](AGENTS.md#automated-test) explains how to run only part of the test, and
how to run the tests that need two clients.

Test at least the node you changed. If your change touches rendering or mixins, also test a node from
the other generation: one of the 1.x nodes if you worked on 26.3, or 26.3 if you worked on 1.x.

## Pull requests

- Keep each pull request to one subject.
- List the nodes you built and tested (the pull request template asks for them).
- The **Build** check builds the seven nodes on GitHub for every pull request; it must pass before a
  merge. It doesn't run the visual test, which stays yours to run.
- Add a line for your change under "Unreleased" in [CHANGELOG.md](CHANGELOG.md), with your name: that
  is where you are credited.
- If the change is visible in game, add screenshots from before and after.
- Leave build output, worlds and `run*/` folders out of the diff.
- Write commit messages in English, starting with a verb in the present tense ("Fix ...", "Add ...").
- Follow the style of the code around your change ([AGENTS.md](AGENTS.md#writing-code) has the details).

## Repository rules

Everything in the repository is written in English. Text displayed in game is a translation key in
`en_us.json`, never a string in the code.

Don't add Mojang's assets (textures, sounds, models) to the repository. The mod's own textures are
generated by the scripts in `tools/`.

## License

Limb by Limb is released under the GNU Lesser General Public License, version 3 only (see
[LICENSE](LICENSE), [COPYING](COPYING) and [NOTICE](NOTICE)). By opening a pull request, you agree that
your contribution is published under that license. You keep the copyright on what you wrote. Only submit
code you have the right to share: no code copied from projects under an incompatible license, and no
Mojang assets.

## Reporting bugs

Open an issue with the **Bug report** form. It asks for:

- the Minecraft version, and the loader with its version;
- your mod list, or the name and version of the modpack;
- `logs/latest.log`, and the crash report if the game crashed;
- what you did, what you expected, and what happened instead.

## Releasing a version

For the maintainer. Versions follow `MAJOR.MINOR.PATCH`: a fix bumps the last number, a new feature the
middle one; a version with a suffix (`0.2.0-beta.1`) is published as a pre-release.

1. Set `mod.version` in `stonecutter.properties.toml`.
2. In `CHANGELOG.md`, rename "Unreleased" to the version (`## 0.1.1`) and start a new, empty
   "Unreleased" above it.
3. Commit, then tag the commit and push the tag:

   ```powershell
   git tag v0.1.1
   git push origin v0.1.1
   ```

The **Release** workflow then checks that the tag matches `mod.version` and that the changelog has a
section for it, builds the seven jars and publishes a GitHub release with that section as its notes and
a link to CurseForge. The jars are not attached to the release, so that every download goes through the
official page: they are kept for 30 days as the workflow run's artifact (`limbbylimb-<version>-jars`),
from which they are uploaded to CurseForge.
