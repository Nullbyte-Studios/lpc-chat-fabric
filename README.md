# LPC (Fabric)

Unofficial Fabric port of [LPC (LuckPerms Chat Formatter)](https://github.com/Ayont/LPC-with-minimessage) by **Ayont** and **Veylor-Development** ([Modrinth](https://modrinth.com/plugin/lpc-chat)).

Server-side MiniMessage chat formatter with LuckPerms group/track/meta formatting, `@mention` pings, emoji shortcuts, clickable links, `[item]` tooltips, moderation filters, mutes, and join/quit/death templates. Vanilla clients can join without installing the mod.

## Supported Versions

- **Minecraft:** `1.21 – 1.21.1`, `1.21.11`, `26.3`
- **Loader:** Fabric (`>=0.20`)
- **Environment:** Server-side (`*` — works on dedicated servers and integrated singleplayer/LAN; not required on clients)

## Requirements

- [Fabric API](https://modrinth.com/mod/fabric-api) *(Required)*
- [LuckPerms for Fabric](https://modrinth.com/mod/luckperms) *(Recommended/Required for rank prefixes, suffixes, groups, tracks, and meta; falls back to `default` group with empty metadata if absent)*
- Bundled inside the mod jar: `fabric-permissions-api`, `adventure-platform-fabric`, and Patbox `placeholder-api` (`%player:name%`, `%server:tps%`, etc.)

## Commands

| Command | Permission | Description |
|---|---|---|
| `/lpc` / `/lpc help` | — | List available commands |
| `/lpc version` | — | Show the installed mod and Minecraft version |
| `/lpc reload` | `lpc.reload` (op) | Reload `config/lpc.json` |
| `/lpc mute <player> [duration]` | `lpc.mute` (op) | Mute a player (`30s`, `10m`, `2h`, `1d`; omit for permanent) |
| `/lpc unmute <player>` | `lpc.mute` (op) | Unmute a player |

## Permissions

| Permission | Default | Description |
|---|---|---|
| `lpc.reload` | op | Reload the configuration |
| `lpc.chatcolor` | false | Use legacy color codes (`&a`/`§a`) and cosmetic MiniMessage tags in chat |
| `lpc.itemplaceholder` | op | Use the `[item]` placeholder in chat |
| `lpc.update` | op | Receive Modrinth update notices on join |
| `lpc.emoji` | true | Use emoji shortcuts (when `emoji.require-permission` is `true`) |
| `lpc.chatlinks` | true | Turn URLs in messages into clickable `open_url` links |
| `lpc.mention.exempt` | false | Opt out of receiving `@mention` sound and action bar pings |
| `lpc.mute` | op | Use `/lpc mute` and `/lpc unmute` |
| `lpc.muted` | false | Marks a player as muted |
| `lpc.bypass.spam` / `.repeat` / `.caps` / `.profanity` / `.advert` | op | Bypass the matching moderation filter |

## Differences from the plugin

- `{world}` and `disabled-worlds` use dimension IDs (`minecraft:overworld`) instead of Bukkit world names.
- PlaceholderAPI is replaced by Fabric [Text Placeholder API](https://placeholders.pb4.eu/user/default-placeholders/): use `%player:name%` instead of `%player_name%`.
- Formatted chat is sent as a system message. Players whose chat setting is "Hidden" or "Commands Only" don't receive it, and chat reporting/signing doesn't apply to it.
- `/lpc reload` with a broken `config/lpc.json` keeps the previous config and logs the error.
- `/lpc mute <player> <duration>` rejects invalid durations (e.g. `5x`) instead of muting permanently.

## Placeholders

Use these placeholders in `chat-format`, `group-formats`, `track-formats`, `join-messages`, `quit-messages`, and `death-messages`:

- `{message}` — the player's chat message (inserted safely as a pre-built component, never re-parsed)
- `{name}` — player username
- `{displayname}` — player display name
- `{gradient-name}` — player username wrapped in their rank/meta gradient
- `{world}` — current dimension ID (e.g. `minecraft:overworld`)
- `{prefix}` / `{suffix}` — highest-priority LuckPerms prefix / suffix
- `{prefixes}` / `{suffixes}` — all LuckPerms prefixes / suffixes
- `{username-color}` / `{message-color}` — LuckPerms meta values
- `<death-message>` — vanilla death cause (in `death-messages.format`)
- Fabric Text Placeholder API tokens (e.g. `%player:name%`, `%server:tps%`)

## Configuration (`config/lpc.json`)

Generated automatically at `config/lpc.json` on first startup with all upstream keys preserved in JSON format:

- **Core:** `chat-format`, `group-formats`, `track-formats`, `use-item-placeholder`, `allow-gradient-tags`, `disabled-worlds`, `update-checker`, `reload-message`
- **Social:** `mentions` (`enabled`, `require-at-symbol`, `highlight-format`, `max-mentions-per-message`, `actionbar-text`, `ping-sound`, `ping-volume`, `ping-pitch`), `emoji` (`enabled`, `require-permission`, `replacements`), `link-urls` (`enabled`, `style`, `hover-text`, `allowed-schemes`, `max-length`)
- **Styling:** `message-styles` (`enabled`), `group-message-styles`, `track-message-styles`, `default-message-style`, `gradient-names` (`enabled`, `default-meta-key`), `group-name-gradients`
- **Server messages:** `join-messages` (`enabled`, `format`, `first-join.enabled`, `first-join.format`), `quit-messages` (`enabled`, `format`), `death-messages` (`enabled`, `format`, `show-vanilla-cause`)
- **Moderation:** `moderation.enabled`, `anti-spam`, `repeat-filter`, `caps-filter`, `profanity-filter`, `anti-advert`, `mute`

## Building & Testing

Requires Java 25:

```bash
./gradlew build
./gradlew :1.21.11:runGameTest :26.3:runGameTest
```

Outputs are written to `versions/<mc>/build/libs/`.

## License

Released under the [MIT License](LICENSE). Please report Fabric-port issues to this repository rather than the upstream plugin author.
