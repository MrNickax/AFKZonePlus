# AFKZonePlus

Reward players for staying AFK in designated worlds with a fully customizable currency —
per-player languages, multiple storage backends and a configurable, named currency command.

Players standing in an AFK world earn currency on a timer, with an action-bar countdown and
a reward sound; VIPs can keep earning anywhere.

## Features

- **AFK currency rewards by world** — players earn a configurable amount on a configurable
  interval while inside any listed AFK world.
- **VIP earning** — a permission lets ranked players keep earning outside AFK worlds.
- **Action-bar feedback** — live countdown to the next reward and a reward notification,
  plus an optional reward sound.
- **Named currency** — the currency id is also its command (e.g. `rune` → `/rune`).
- **Per-player languages** — messages are shown in each player's own client language
  (`lang/<locale>.yml`; English & Spanish included).
- **Modern formatting** with MiniMessage (gradients, HEX), plus Legacy and Mixed modes.
- **Pluggable storage** — file, MongoDB or SQL backend, with an in-memory or Redis cache and
  an optional write-behind policy.
- **PlaceholderAPI** support: `%afkzoneplus_balance%`.
- **Folia-safe** per-player reward loop.
- Reload-safe (PlugMan-friendly) and a built-in debug mode.

## Requirements

- Java 21+
- Spigot, Paper or Folia 1.21+
- **[Nexus](https://github.com/MrNickax/Nexus/releases/latest)** core plugin (install it
  alongside AFKZonePlus)
- *(optional)* PlaceholderAPI for the `%afkzoneplus_balance%` placeholder

## Installation

1. Download the latest [Nexus](https://github.com/MrNickax/Nexus/releases/latest) and drop
   it into your server's `plugins/` folder.
2. Drop `AFKZonePlus.jar` into `plugins/` as well.
3. Start the server, then edit `plugins/AFKZonePlus/config.yml` and the
   `plugins/AFKZonePlus/lang/` files to taste.
4. Run `/afkzoneplus reload`.

## Configuration

- `config.yml` — AFK worlds and VIP permission, reward interval & amount, currency id,
  formatting mode, reward sound, storage backend/cache, write-behind and debug.
- `lang/<locale>.yml` — all player-facing messages (one file per language). Add a language by
  copying `en.yml` to `lang/<id>.yml` and translating it.

## Commands

The currency command name is the configured currency id (default `rune`).

| Command | Description |
| --- | --- |
| `/<currency> balance [player]` | Show your balance, or another player's |
| `/<currency> add <player> <amount>` | Add currency to a player |
| `/<currency> take <player> <amount>` | Take currency from a player |
| `/afkzoneplus reload` | Reload the configuration and language files |

## Permissions

| Permission | Description |
| --- | --- |
| `afkzoneplus.vip` | Keep earning currency outside AFK worlds (configurable node) |
| `afkzoneplus.currency.balance.others` | Check another player's balance |
| `afkzoneplus.currency.add` | Use `add` |
| `afkzoneplus.currency.take` | Use `take` |
| `afkzoneplus.reload` | Reload the plugin |

## Placeholders

| Placeholder | Description |
| --- | --- |
| `%afkzoneplus_balance%` | The player's current currency balance |

## Building

Requires JDK 21 and Maven. AFKZonePlus depends on Nexus, so install Nexus first.

```bash
mvn clean package
```

The plugin jar is written to `target/AFKZonePlus-<version>.jar`.

## License

See the repository for license details.
