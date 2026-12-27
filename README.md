# DeluxeBazaar

A fully configurable bazaar/shop plugin for Spigot, Paper and Folia
servers, inspired by the bazaar found on popular skyblock servers.
Players sell items into orders, buy from existing offers, and view
their progress across categories and items.

## Features

- Buy / sell flow with order books per item
- Category and item GUIs, fully configurable
- Player limits, taxes and per-item caps
- Folia support
- Vault economy support, with optional alternative economies
  (CoinsEngine, RoyaleEconomy, PlayerPoints, TokenManager, EcoBits, etc.)
- PlaceholderAPI support
- HeadDatabase, MMOItems, ExecutableItems, EcoItems, libreforge / eco
  item support
- Optional Redis sync via DeluxeBazaarRedis

## Requirements

- Spigot / Paper / Folia (api-version 1.13, built against the 26.x API; runs on 1.8 - 26.x)
- Java 17 or newer
- Optional integrations (soft dependencies): Vault, CoinsEngine,
  HeadDatabase, ProtocolLib, RoyaleEconomy, PlaceholderAPI, PlayerPoints,
  TokenManager, Lands, EcoBits, ExecutableItems, MMOItems, EcoItems,
  libreforge, eco, DeluxeBazaarRedis, EdPrison, CMI

## Commands

- `/bazaar` (aliases: `/deluxebazaar`, `/bz`, `/bzr`) — open the bazaar (needs `deluxebazaar.access.bypass`)
- `/bazaaradmin` (aliases: `/deluxebazaaradmin`, `/bzadmin`, `/bzradmin`) — admin tools

## NPC-only access

By default players can only open the bazaar through an NPC. Every `/bazaar`
command, including `buy`, `sell` and `sellall`, needs the permission
`deluxebazaar.access.bypass` (default: op).

The NPC must run `bazaaradmin menu <player>` **from the console**, not as the
player. Players then need no permission:

| NPC plugin | Setup |
|---|---|
| Citizens | `/npc command add bazaaradmin menu <p>` (NPC selected, without `-p`) |
| FancyNpcs | `/npc action <npc> any_click add console_command bazaaradmin menu {player}` |
| ZNPCsPlus | `/npc action add consolecommand <id> ANY_CLICK 0 0 bazaaradmin menu {player}` |
| NPCS | `/npcs addcommand CLICK console bazaaradmin menu <player>` (NPC selected) |
| FoNPC | `/fonpc edit <npc> actions any_click add console_command bazaaradmin menu {player_name}` |
| Adyeshach | `/ady edit <id> t:command`, then add the line `console:bazaaradmin menu @player` |

Upgrading: an existing `config.yml` is not changed. Set
`permissions.player_commands.command` to `"deluxebazaar.access.bypass"` in it,
then run `/bazaaradmin reload`.

## Installation

1. Drop `DeluxeBazaar.jar` into your server's `plugins/` folder.
2. Start the server once to generate the default configuration.
3. Edit the files in `plugins/DeluxeBazaar/`, then reload or restart.

## Configuration

The plugin generates a set of YAML files under `plugins/DeluxeBazaar/`
covering category and item definitions, GUI layouts, messages, economy
settings and integration toggles. Most behavior — item lists, prices,
limits, GUI titles, sounds — is driven from these files.

## License

See `LICENSE`.
