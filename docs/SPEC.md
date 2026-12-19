# Codex: Title Scrolls - Spec

## 1.0.3 workup

Status: built. Mod id stays `titlescrolls`. Server and client must both run 1.0.3 (network version 2).

### Titles on players
Each player's active title shows on them in multiplayer, drawn by the client.

- **Position** (server setting): `above` (its own line over the name tag, default) or `beside` (added after the name on the same line).
- **Format** (server setting): text around the title, `{title}` is replaced. Default `"{title}"`. Example: `"✦ {title} ✦"`. The title keeps its own `&` colors.
- **Scale** (server setting, `above` only): size of the title line compared to the name. Default 1.0.
- **Distance**: same as the vanilla name tag.
- Hides whenever the name tag hides: sneaking (fades like the name), invisible, spectator, past name tag distance. Same see-through rule as the name.
- Not shown on yourself, same as vanilla names.
- The name tag itself isn't replaced, so rank prefixes from Elements: Nexus or other mods still show. No scoreboard or team changes.
- **Client setting**: hide other players' titles (`show_titles = true`, client config).

How it works:
- Server sends a player's active title text (the display text only) to clients tracking that player: on title change, on login, and when a player comes into tracking range.
- Locked titles are never sent, as now.
- Client draws it in NeoForge's `RenderNameTagEvent` for players: a second line above the name, or appended to the name text.

### Master Control File
`config/titlescrolls/features.toml`, needs a restart. One switch per feature, a switched-off feature doesn't load.

| Key | Default | What it does |
| --- | --- | --- |
| `title_scrolls` | true | Right-clicking a Title Scroll unlocks its title |
| `title_menu` | true | `/title` opens the title menu |
| `give_command` | true | `/titlescroll give` |
| `scroll_tooltip` | true | Hovering a scroll shows its title and rarity |
| `nametag_titles` | true | Active title shows on the player |
| `chat_bridge` | true | `{active_title}` placeholder for NeoEssentials. Elements: Nexus reads titles directly and isn't affected |

Plus `[overlap_guard]`: `enabled`, `auto_detect`, `mods` (`"feature=modid"`), `ignore_mods` (default `["elements_nexus"]`) and `force_on`.

### Overlap guard
Turns a feature off when an installed mod already does the job. `force_on` keeps it on.

- `nametag_titles` is guarded by **auto-detection** at start, no list of mod ids needed. A mod counts when both are true:
  - its id, name or description is about titles ("title", "epithet", "honorific"), not counting "title screen" or main menu mods
  - it hooks name tag rendering (a `RenderNameTagEvent` listener or a mixin into the player/entity renderers, read from NeoForge's start-up annotation data), or its description talks about name tags or text over players' heads
- On-screen title mods (biome or area titles) don't hook name tags, so they don't count.
- Every mod found is named in the server log. `ignore_mods` keeps a mod out; `mods` adds one by hand.
- Runs on both server and client: the server stops sending titles, and a client with such a mod doesn't draw them.

### Settings
`config/titlescrolls/settings.toml`, reloads with `/titlescroll reload`.

```
[nametag]
position = "above"   # "above" or "beside"
format = "{title}"
scale = 1.0
```

### Title files
- Titles move from datapacks to `config/titlescrolls/titles/`, one JSON file per title, same fields as before (`display`, `rarity`, `flavor_text`, `chat_color`).
- The id is the file name. A file one folder down (`titles/starter/knight.json`) is `starter:knight`, which is how 1.0.2 named the second of two datapack titles with the same name. Deeper folders are skipped with a log line.
- Read at server start (before anyone can join) and on `/titlescroll reload`. Vanilla `/reload` no longer touches titles.
- `TitleScrolls.TITLE_REGISTRY` keeps `get(id)` and `getAll()`, so chat mods that read titles by name keep working.

### Datapack import
- First start with 1.0.3: every datapack title (`data/<namespace>/titles/<id>.json`) is copied into `titles/` with the id it had in 1.0.2, so unlocked titles and scrolls already handed out keep working. A marker file (`config/titlescrolls/.datapack_import_done`) stops it running again.
- A title already in the folder is never overwritten. Invalid titles are skipped and logged.
- `/titlescroll import datapacks` runs it again by hand.
- After the import, datapack titles aren't read; the log says the datapack can be removed.

### Migration from another title mod
`config/titlescrolls/migration/`, made at first start with an example `migrate.json`.

- `/titlescroll migrate scan`: reads other mods' title data without needing to know their layout, and adds what it finds to `migrate.json` (nothing is applied yet).
  - Files read: JSON in `config/` with "title" or "epithet" in the path (not title screen or main menu mods, not Title Scrolls' own folder), `world/data/*.dat` with "title" or "epithet" in the name, and every `world/playerdata/*.dat` (only attachments and capabilities with "title" or "epithet" in their name).
  - A title is an object with a text field (`display`, `name`, `title`, `text`, ...) under a "title" key, or with title fields (`rarity`, `description`, `color`, `conditions`, ...). Colors given as a name, `#hex` or number become `&` codes, `§` becomes `&`.
  - A player is a UUID (key, field or file name) with a list of titles and maybe a worn one.
  - A player title that matches no title found becomes a title of its own from its text (mods where any text is a title). `#newbie` becomes `newcomer` ("&aNewcomer"), `#none` is dropped.
  - `scan-report.txt` lists every file read and what came out of it.
- The owner checks or edits `migrate.json`, or fills it in by hand for a mod the scan can't read. Players can be a UUID or a name that has joined before.
- `/titlescroll migrate apply`: writes each title to `titles/` (existing ids skipped), reloads titles, gives online players their titles now and everyone else at next login (`pending_players.json`). The worn title is only set if the player wears none. Then `migrate.json` is renamed `migrate-applied-<date>.json`; problems go in `apply-problems.txt`.

### Reload
- New `/titlescroll reload` reloads `settings.toml` and every file in `titles/`, then resends active titles to clients.
- Only `features.toml` switches need a restart.

### Permissions
Registered at startup through the NeoForge permission API, so they work with Elements: Nexus ranks, any permission mod, or OP levels.

| Node | Default |
| --- | --- |
| `titlescrolls.menu` | everyone |
| `titlescrolls.give` | OP 2 |
| `titlescrolls.reload` | OP 3 |
| `titlescrolls.import` | OP 3 (`/titlescroll import datapacks`, `/titlescroll migrate`) |

### Unchanged
- The title file fields, the Title Scroll item, `/title` menu and saved player data all work as in 1.0.2.

### /title wear and /title off
- `/title wear <title>` puts on a title the player owns (tab-completes their titles), `/title off` takes it off. Same permission as `/title`.

### Scrolls in loot
- `scroll_loot` in `features.toml`, off by default.
- `settings.toml` `[loot]`: `tables` (loot table ids, `*` wildcard, default `minecraft:chests/*`), `exclude_tables` (default the spawn bonus chest), `chance` (0.05), `rarity_weights` (`common=50`, `rare=25`, `epic=15`, `legendary=8`, `unique=2`; unlisted rarities never drop), `exclude_titles`.
- Done with a NeoForge global loot modifier that reads the settings each roll, so `/titlescroll reload` applies changes right away. One scroll at most per table roll.

### Rarities
- `settings.toml` `[rarities] list`: `"name=#RRGGBB"`, defaults the five built-in rarities with their old colors. Reloads with `/titlescroll reload`.
- The color is the menu slot border and the rarity text on a scroll. The list order is the menu sort order. Unlisted rarities are gray and sort last; locked titles sort last as before.
- Sent to the client with the menu, so a server's own rarities need nothing on the client.

### Removed titles
- `settings.toml` `[cleanup] remove_missing_titles`, off by default: takes titles with no file off players at login and on `/titlescroll reload`.
- Skipped while the titles folder is empty or any title file failed to load.

### Decided against
- Features from other title mods (grant/revoke commands, starter title, progress unlocks, announcements, hints, combat lock, own title, inventory button, preview, built-in chat prefix, unique titles, stat buffs, tab list).

## Hex colours and animated titles

### Hex colours
- The `&` parser reads `&#RRGGBB` (and `&x&R&R&G&G&B&B`) alongside the normal codes, so Birdflop RGB gradient output pastes straight into `display`, `format` and `chat_color`.
- Format codes (`&l`, `&o`, ...) after a hex code keep the hex colour, same as after a normal colour code.
- Covers `chat_color` too; its file docs already list `&#FFD700`, which the current parser can't read.

### Animated nametags
- Optional `animation` block in a title file: `type` (`wave` = gradient slides across the text, `cycle` = whole title steps through the colours, `pulse` = fades between two colours), `colors` (list of `#RRGGBB`, 2 or more), `speed` (seconds per loop, default 3).
- When set, it replaces the colours in `display` on the nametag only. Chat, the `/title` menu and the scroll tooltip show the first frame (still colours).
- Drawn on each player's own client every frame, so it costs no extra server traffic.
- `animated_titles` in `features.toml`, on by default. Client setting `animate_titles` lets a player turn it off for themselves (still colours then).
- Old clients and title files without `animation` work as now.

## Title decorations: plates, icons and the designer

### Plate templates
- 20 plate designs ship in the jar as templates: classic, parchment, oak, stone, iron, gold, royal, obsidian, ember, frost, sakura, jade, amethyst, ender, nether, banner, emerald, diamond, bone, copper.
- Each template is a grey image split into up to four colour layers: `frame`, `fill`, `accent`, `trim`. The client colours each layer; the shading in the grey stays, so any colour keeps the design's look.
- Layout: 32x16, 8 px end caps, 16 px middle that repeats to the title's width. Text sits on rows 4-11.
- Plates and icons are glyphs of the `titlescrolls:deco` font: one glyph per 1-pixel column per colour layer (plus a white highlight glyph where the layer is lighter than its colour). Each column takes its own colour, so gradients work, and plates draw anywhere text does (nametags on every version, menus).

### Plate styles
- A style is a template plus its colours: one file per style in `config/titlescrolls/plates/<id>.json` with `template` and `colors`.
- Each layer (`frame`, `fill`, `accent`, `trim`) is one colour (`"#RRGGBB"`) or a gradient: a list of 2 or more colours that runs left to right across the plate (`["#FF5F6D", "#FFC371"]`).
- First start writes 20 starter styles, one per template, with the colours from the design preview. Owners edit, copy or delete them.
- Any number of styles per template (e.g. a red, a blue and a black `banner`).
- Reloaded with `/titlescroll reload`; sent to players on join and whenever they change.

### Icons
- 30 icons (9x9): crown, sword, shield, star, sparkle, heart, skull, flame, snowflake, leaf, gem, moon, sun, bolt, pickaxe, axe, bow, potion, fox, paw, note, clover, blossom, eye, trophy, coin, key, feather, anchor, dragon.
- Each icon is a template with up to three colour layers (`main`, `second`, `detail`); outlines and eyes keep their drawn colour. Every layer takes a colour or a gradient, same as plates.
- Icon colourings are saved with the title (or rank) that uses them, so the same icon can be gold on one title and blue on another. Uncoloured icons use their drawn colours.
- Written as `:name:` in any title text (e.g. `:crown: &6King`). Unknown names stay as typed.
- Show on the nametag, in chat, in the `/title` menu and on the scroll tooltip.

### Title files
- New optional `plate`: the id of a plate style. No plate = the plain dark box, as now.
- Icons go in `display` as `:name:`.

### Where plates show
- Nametag: the plate replaces the dark box behind the title, above the name or beside it (the existing `position` setting).
- `/title` menu: each title is drawn on its plate.
- Chat: the title or rank tag sits on a chat-sized plate (one chat line tall, font `titlescrolls:deco_chat`). The server sends the text with an empty marker in front of it holding the plate (template + colours); Title Scrolls on the player's game draws the plate there, since only the client knows text widths. Without Title Scrolls on the game the marker is empty and the text shows as before.
- Tooltips are text only, so they show icons and colours without the plate.
- `plates` in `features.toml` (on by default). Client setting `show_plates` lets a player turn plates off for themselves (plain box then).

### Designer
- `/titlescroll design [title]` opens the designer. Node `titlescrolls.design`, default OP 3.
- Pick a title or make a new one (id, text, rarity).
- Text: edit the display text with colour codes and hex colours.
- Icons: pick from the 30 icons and place them left, right or at the cursor.
- Plate: pick a style; "Edit plate" opens it in the Plates tab (pick a template, set each layer's colour).
- Icon colours: each placed icon's layers are set the same way.
- Colour picker (every plate and icon layer): palette of swatches, hue/shade picker, hex box (`#RRGGBB`), and a gradient switch that adds colour stops (2 or more, each with its own hex box).
- Live preview of the nametag as players will see it.
- Save writes the title file and the plate style file, reloads, and updates every player right away.
- If the file was changed since the designer opened it, save asks before overwriting.

### Rank tags (Elements: Nexus)
- When Elements: Nexus is installed, the designer has a Ranks tab listing Nexus's ranks. Each rank gets its own design: text (starts as the rank's Nexus prefix), icons and plate style. Saved in `config/titlescrolls/ranks/<rank>.json`.
- Nametag: the rank tag is drawn on its plate before the player's name; the cosmetic title stays where it is.
- Chat: Nexus shows the designed rank tag (text, colours, icons and plate) in place of its own prefix.
- A rank without a design keeps Nexus's own prefix everywhere.
- Ranks are read from Nexus without needing it installed (same way Nexus reads titles). Title Scrolls checks every 5 seconds for rank changes.
- Handover: Title Scrolls draws rank tags only when Nexus's `TitleHook.handsOverRankTags()` returns true. Chat mods read `com.tac5studios.codextitlescrolls.api.TitleScrollsApi`: `chatTitle(player)`, `hasRankDesign(rank)`, `rankTag(rank)` (text with colours and icons, plus the chat plate marker).
- `rank_tags` in `features.toml` (on by default). Needs the Nexus update that hands rank tags over (see the Nexus spec).
- Tab list: unchanged, titles and rank designs stay out of it.
