<!-- Modrinth project description. Paste into Modrinth > Settings > Description. Images load from the public CitizensScale repo while LockChest is private. -->

**Put a sign on a chest and it is yours. Share it with friends, keep everyone else out.**

![Folia](https://raw.githubusercontent.com/Derthworks/CitizensScale/main/docs/images/badges/folia.png) ![Paper](https://raw.githubusercontent.com/Derthworks/CitizensScale/main/docs/images/badges/paper.png) ![Purpur](https://raw.githubusercontent.com/Derthworks/CitizensScale/main/docs/images/badges/purpur.png) ![Spigot](https://raw.githubusercontent.com/Derthworks/CitizensScale/main/docs/images/badges/spigot.png)

Hold a sign, right-click a chest. Done. No command to learn first.

## Why LockChest

- **Folia ready.** One jar for Folia, Paper, Spigot and Purpur.
- **Minecraft 1.20 to 26.4.** It checks what your server can do instead of reading the version name.
- **Locks more than chests:** barrels, shulker boxes, furnaces, hoppers, doors, trapdoors, fence gates. Add any block by its id.
- **One sign, whole thing:** double chests and double doors are locked together, and double doors open together.
- **Safe:** locked blocks survive explosions, fire, pistons and zombies. Other players' hoppers cannot pull items out.
- **Plays fair with other plugins:** nobody can lock where they cannot build. Works with WorldGuard, GriefPrevention, Lands, Towny and PlotSquared.
- **SQLite or MySQL.** Locks are kept in memory, so opening a chest never waits on the database.
- **Cleans up by itself:** locks whose block is gone are removed when the chunk loads. Optional expiry for players who stopped playing.
- **No dupes:** the lock sign is waxed and cannot be edited, and you only ever get back the one sign you used.
- **Your look, your language:** change what the sign says. English and Turkish included, every message can be edited.

## Commands

| Command | What it does |
| --- | --- |
| `/lock add <player>` | Let someone open the lock |
| `/lock remove <player>` | Take that back |
| `/lock info` | Owner and members |
| `/lock unlock` | Remove the lock, the sign comes back |
| `/lock transfer <player>` | Give the lock to someone |
| `/lock list` | Your locks and your limit |

Permissions: `lockchest.use` (everyone), `lockchest.admin`, `lockchest.bypass` (op), `lockchest.limit.<number>` for a lock limit per rank.

## Requirements

- Java 17 or newer
- Nothing else. The SQLite and MySQL drivers come with your server.

## Data

- Checks `api.modrinth.com` for updates at start and every 6 hours (`update-checker: false` turns it off).
- Sends anonymous usage numbers to [bStats](https://bstats.org/) (`metrics: false` turns it off).

## Links

[![Join our Discord](https://raw.githubusercontent.com/Derthworks/CitizensScale/main/docs/images/discord-modrinth.webp)](https://discord.derthworks.com)

<p align="center">Made by <a href="https://derthworks.com">Derthworks</a>. Free under the MIT license.</p>
