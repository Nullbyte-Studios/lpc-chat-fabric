# Changelog

## 4.4.0-fabric.1

Initial Fabric port of LPC 4.4.0 for Minecraft `1.21.1`, `1.21.11`, and `26.3` (Stonecutter).

### Added

- Full MiniMessage chat formatting (`chat-format`, `group-formats`, `track-formats`, `message-styles`, `gradient-names`) via bundled `adventure-platform-fabric`.
- LuckPerms metadata integration (`{prefix}`, `{suffix}`, `{prefixes}`, `{suffixes}`, `{username-color}`, `{message-color}`, group/track resolution) with graceful fallback if LuckPerms is absent.
- Bundled Patbox Text Placeholder API (`%...%`) and `fabric-permissions-api` support preserving all upstream `lpc.*` permission nodes.
- `[item]` held-item display with `ShowItem` hover tooltip, sanitized custom item names, and `lpc.itemplaceholder` hint.
- `@Mention` highlighting, sound ping, and action bar notifications (`lpc.mention.exempt`).
- Emoji shortcut replacement, clickable `open_url` linkification, and `disabled-worlds` bypass.
- Integrated moderation toolkit (`anti-spam`, `repeat-filter`, `caps-filter`, `profanity-filter`, `anti-advert`) and `/lpc mute` / `/lpc unmute` + `lpc.muted`.
- Mixin-backed `join-messages` (including `first-join`), `quit-messages`, and `death-messages` replacement and suppression.
- Gson config at `config/lpc.json`, `/lpc <reload|version|help|mute|unmute>` Brigadier command, and Modrinth Fabric update checker.
- JUnit 5 unit test suite (`1.21.1`, `1.21.11`, `26.3`) and Fabric GameTest integration suite (`1.21.11`, `26.3`).
