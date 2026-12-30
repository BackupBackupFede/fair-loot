# Fair Loot

[Download the latest release](https://github.com/BackupBackupFede/fair-loot/releases/latest) · [All projects](https://github.com/BackupBackupFede)

**Everyone gets their own loot.**

Every chest, barrel and shulker box that the world generated with loot holds a separate copy for
each player. The first one there no longer takes everything. Nobody opens a dungeon chest to find
someone else's leftovers.

Nothing to install on the client. Fabric and NeoForge, Minecraft 1.21.1, 26.2, 26.3 and 26.4.
No dependencies.

## Your chests stay vanilla

No block is replaced. A loot chest stays a vanilla chest that simply keeps its loot table, and
each player's copy is rolled from it on their first look.

- **Remove the mod and nothing breaks.** Every container still has its loot table; the world goes
  back to first-come-first-served. Nothing was converted, so nothing is lost.
- No clash with mods that move, drill, or rebuild chests.
- Trapped chests stay trapped. Double chests stay double.

## What players see

- A normal chest screen, with their own items in it.
- A line above the hotbar: *this loot is yours alone*, or *you have opened this before*.
- The lid opens and closes, with the usual sound.
- Everyone finds the same roll the first player would have found. Fair.

## Rules

- Breaking a loot container takes a sneak, so nobody wipes everyone's loot by accident. The
  breaker's own copy drops; the others' go with the block.
- Hoppers, hopper minecarts and droppers ignore loot containers.
- Spectators cannot open them (as in vanilla).
- Containers opened before Fair Loot was installed have already lost their loot table: they stay
  as they are.

## Chest menu

`/fairloot settings` (operators) opens a chest. Green: on. Red: off. Click to switch.

| Switch | Default | |
|---|---|---|
| Loot per player | on | off = vanilla, first come first served |
| Sneak to break | on | breaking a loot container takes a sneak |
| Hotbar message | on | *yours alone* / *opened before* above the hotbar |

## Commands

Without coordinates, `check` and `reset` act on the container you are looking at.

| Command | |
|---|---|
| `/fairloot check [pos]` | is this container shared out, and how many players opened it |
| `/fairloot reset [pos]` | everyone rolls this container again, with new loot (operators) |
| `/fairloot settings` | the switches (operators) |
| `/fairloot reload` | reload the config (operators) |

## Config

`config/fairloot.json`:

| Key | Default | |
|---|---|---|
| `enabled` | `true` | off = vanilla |
| `protectBreaking` | `true` | breaking needs a sneak |
| `refreshMinutes` | `0` | loot rolls again for a player this long after they first saw it; 0 = never |
| `openedMessage` | `true` | the line above the hotbar |
| `excludedLootTables` | `[]` | `"minecraft:chests/end_city_treasure"` or a whole namespace `"somemod:*"` |
| `excludedDimensions` | `[]` | `"minecraft:the_nether"` |

Players' copies are saved in the world folder, `data/fairloot.dat`, with every world save.

## Building

The Gradle process needs JDK 25, even for the 1.21.1 line (its toolchain, Java 21, is downloaded
automatically).

```bash
./gradlew build                             # default line
./gradlew build -Pminecraft_version=1.21.1  # any line of MATRIX in build.gradle
```

Jars land in `fabric/build/libs/` and `neoforge/build/libs/`.

`.\selftest.ps1` starts a real server per loader and Minecraft line, plays the story with fake
players (Alice empties a chest, Bob still finds his loot, a double chest, a barrel, a hopper, a
break, a save and reload), then replays it with the mod off as a witness.

## License

MIT

---

See also: [fair-death](https://github.com/BackupBackupFede/fair-death) · [fair-sleep](https://github.com/BackupBackupFede/fair-sleep)
