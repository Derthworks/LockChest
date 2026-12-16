# LockChest

Lock chests, doors and other blocks by putting a sign on them. No commands needed to start.

<p align="center"><img src="docs/images/banner.webp" width="720" alt="Derthworks, plugins that keep ticking" /></p>

<!-- Screenshots go in docs/images/. -->

<p align="center">
  <a href="https://modrinth.com/plugin/lockchest"><img src="docs/images/badges/modrinth.png" height="56" alt="Download on Modrinth" /></a>
  <a href="https://docs.derthworks.com/lockchest/"><img src="docs/images/badges/docs.png" height="56" alt="Read the docs" /></a>
</p>

<p align="center">
  <img src="docs/images/badges/folia.png" height="56" alt="Folia" />
  <img src="docs/images/badges/paper.png" height="56" alt="Paper" />
  <img src="docs/images/badges/purpur.png" height="56" alt="Purpur" />
  <img src="docs/images/badges/spigot.png" height="56" alt="Spigot" />
</p>

## Features

- **Right-click a chest with a sign** and it is locked. Hold shift to place a normal sign.
- Chests, barrels, shulker boxes, furnaces, hoppers, doors, trapdoors, fence gates and more. Add any block by its id in the config.
- One sign locks both halves of a double chest and both doors of a double door. Double doors open together.
- Add friends, transfer a lock, set a lock limit per rank.
- Locked blocks are safe from explosions, fire, pistons, zombies and hoppers of other players.
- The lock sign is waxed, so nobody can edit its text. You choose what it says.
- Works with WorldGuard, GriefPrevention, Lands and any other protection plugin: you cannot lock where you cannot build. Extra rules for Towny and PlotSquared.
- **SQLite** by default, **MySQL** for networks. Locks are kept in memory, so checks never wait on the database.
- Cleans up by itself: locks whose block is gone are removed when the chunk loads. Optional expiry for players who stopped playing.
- **Folia support** in the same jar. Also Paper, Spigot and Purpur.
- **Minecraft 1.20 to 26.4.** The plugin checks what the server can do, not its version name.
- English and Turkish included, every message can be changed.
- Free and open source under MIT.

## Quick start

Hold a sign, right-click a chest. Done.

| Command | What it does |
| --- | --- |
| `/lock add <player>` | Let someone open the lock |
| `/lock remove <player>` | Take that back |
| `/lock info` | Owner and members |
| `/lock unlock` | Remove the lock, the sign comes back |
| `/lock transfer <player>` | Give the lock to someone |
| `/lock list` | How many locks you have and your limit |
| `/lock reload` | Reload settings and messages |
| `/lock cleanup` | Remove locks in worlds that no longer exist |

Commands work on the lock you are looking at. `/lock` is short for `/lockchest`.

| Permission | Default | Allows |
| --- | --- | --- |
| `lockchest.use` | everyone | Lock blocks and manage your own locks |
| `lockchest.admin` | op | Manage every lock, reload, cleanup |
| `lockchest.bypass` | op | Open every locked block |
| `lockchest.limit.<number>` | none | At most this many locks. No limit permission means no limit |
| `lockchest.update` | op | Update message on join |

Settings, languages and troubleshooting: [docs.derthworks.com/lockchest](https://docs.derthworks.com/lockchest/)

## Requirements

- Minecraft 1.20 to 26.4, Java 17 or newer
- Paper, Spigot, Purpur or Folia

## Data and privacy

- Locks are saved in `plugins/LockChest/locks.db`, or in your MySQL database.
- Update check: asks `api.modrinth.com` for new versions at start and every 6 hours. Turn off with `update-checker: false`.
- [bStats](https://bstats.org/): anonymous usage numbers. Turn off with `metrics: false`.

## Building

Java 17 and Maven:

```
mvn package
```

The jar is in `target/`. Releases are only published on [Modrinth](https://modrinth.com/plugin/lockchest).

<p align="center">
  <a href="https://discord.derthworks.com"><img src="docs/images/discord.webp" width="560" alt="Join our Discord" /></a>
</p>

## License

[MIT](LICENSE). Made by [Derthworks](https://derthworks.com).
