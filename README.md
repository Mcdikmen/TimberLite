# TimberLite

**Modern, smart and visual tree felling for Spigot, Paper and Folia servers.**
Break the bottom log of a tree and watch the whole tree fall over, without ever touching your players' log houses.

![Minecraft 1.21–26.x](https://img.shields.io/badge/Minecraft-1.21%E2%80%9326.x-blue) ![Spigot | Paper | Folia](https://img.shields.io/badge/Spigot%20%7C%20Paper%20%7C%20Folia-supported-green) ![Java 21+](https://img.shields.io/badge/Java-21%2B-orange) ![License: MIT](https://img.shields.io/badge/License-MIT-yellow)

## Features

- 🌳 **Falls like a real tree.** The tree tips over away from you with a smooth animation, and the items drop where it lands. Instant and log-by-log modes are also available.
- 👁️ **Tree preview.** Look at a tree with an axe to see a glowing outline of exactly what will fall. Green means fellable, yellow means heavy, red means blocked. Only you see it.
- 🏠 **Builds stay safe.** A tree needs natural leaves, and logs placed by players are remembered, so log houses and builds are never felled.
- ⚖️ **Balanced.** Every log costs durability (Unbreaking applies) and hunger, and an axe that is about to break is not wasted. Big trees take several hits, shown with a progress bar.
- 🍃 **Leaves and saplings.** Leaves decay fast or break with the tree, saplings are replanted on the stump, and auto-pickup is available.
- 🛡️ **Protection-plugin friendly.** WorldGuard, GriefPrevention, Lands and Towny can block logs in protected areas, and CoreProtect logs every block, with no extra setup.
- 🌲 **All tree types.** Oak, spruce, birch, jungle, acacia, dark oak, mangrove (with roots), cherry, pale oak, crimson and warped fungi, and huge mushrooms.
- ⚙️ **Everything is configurable.** Modes, limits, sounds, particles, colors and messages can all be changed, and `/tl reload` applies them without a restart.
- 🌍 **Languages.** English and Turkish are included, and you can add your own. Players can optionally see their client language.
- ⚡ **Folia support** and no NMS code, so it keeps working after updates.

## Requirements

- Spigot, Paper or a fork such as Purpur or Folia, Minecraft **1.21 to 26.x**
- Java 21 or newer (whatever your server version needs)
- Pale oak trees are felled on 1.21.4 and newer, where they exist

## Installation

1. Download `TimberLite-x.y.z.jar` from the [Releases](../../releases) page.
2. Put it in your server's `plugins/` folder.
3. Restart the server. You can edit `plugins/TimberLite/config.yml` afterwards and run `/tl reload`.

## Usage

By default you **sneak and break a log with an axe** to fell the whole tree. You can change this with `activation.mode`.

| Command | Permission | Default | Description |
|---|---|---|---|
| `/tl` | `timberlite.use` | everyone | Help and your current status |
| `/tl toggle` | `timberlite.toggle` | everyone | Turn tree felling on or off for yourself |
| `/tl preview <always\|sneak\|off>` | `timberlite.preview` | everyone | Change your outline mode |
| `/tl info` | `timberlite.admin` | op | Inspect the tree you are looking at |
| `/tl reload` | `timberlite.admin` | op | Reload the config and language files |

Additional permissions:

- `timberlite.bypass.heavy`: fell big trees with one hit (default op)
- `timberlite.bypass.cooldown`: ignore the felling cooldown (default op)

## Configuration

Every option is documented in [`config.yml`](src/main/resources/config.yml). The most important ones are:

| Option | Default | What it does |
|---|---|---|
| `activation.mode` | `SNEAK` | `ALWAYS`, `SNEAK` or `STAND` |
| `felling.mode` | `ANIMATED` | `INSTANT`, `SEQUENTIAL` or `ANIMATED` |
| `detection.max-logs` | `256` | The biggest tree that can be felled |
| `balance.heavy-trees.logs-per-hit` | `24` | Bigger trees need more hits |
| `leaves.mode` | `FAST_DECAY` | `NONE`, `FAST_DECAY` or `BREAK` |
| `replant.enabled` | `true` | Plant a sapling on the stump |
| `general.language` | `en` | `en`, `tr` or your own file in `lang/` |

When you update TimberLite, new options are added to your config automatically and your values are kept.

## Building from source

```bash
./gradlew build        # jar in build/libs/
./gradlew test         # unit tests
./gradlew runServer    # local Paper test server with the plugin
```

You need JDK 25. Gradle is downloaded by the wrapper.

## Contributing

Bug reports, ideas and pull requests are welcome. Translations are especially appreciated: copy
`src/main/resources/lang/en.yml` to a file named after your language code and open a pull request.

## Support

TimberLite is free. If it is useful on your server, you can support its development on
[GitHub Sponsors](https://github.com/sponsors/Mcdikmen). Thank you!

## License

[MIT](LICENSE)
