# Cosmos Enchant (`cosmosench`)

Minecraft **26.4** Fabric mod implementing the special enchanting/crimson-experience design described in
[特殊附魔与经验体系实现计划.md](../../docs/特殊附魔与经验体系实现计划.md).

## Features

- **Ascension enchantments** above vanilla maximum levels, using the handwritten list:
  - Blast Protection / Projectile Protection / Protection / Feather Falling / Breach / Piercing: up to **VII**
  - Fire Aspect / Punch / Knockback: up to **V**
  - Looting / Lunge / Quick Charge / Riptide / Unbreaking / Sweeping Edge: up to **V**
  - Density / Efficiency / Smite: up to **VII**
  - Sharpness / Power: up to **IX**
  - Multishot / Flame: up to **III**
  - Implementation: vanilla `max_level` is not changed. Special offers write an above-max level directly into the item's enchantment component (`ItemEnchantments.Mutable.upgrade` only clamps to 255). Vanilla enchanting table generation never sees these levels.
- **New custom enchantments** (data-driven JSON):
  - Expansion `cosmosench:expansion` — chestplate, levels I–III, +3/+6/+9 extra inventory slots.
  - Homing `cosmosench:homing` — bow/crossbow, levels I–III, limited steering toward a target; no obstacle avoidance.
  - Rally `cosmosench:rally` — shield, levels I–III, disable cooldown ×0.9/×0.8/×0.7.
  - Invisibility is intentionally not implemented in this version.
- **Crimson experience**
  - Separate level/progress pool per player with the vanilla XP curve.
  - Extra vanilla `ExperienceOrb` entities are dropped on player death (fixed default 100 points, configurable). Any player can absorb them; absorption adds crimson XP and never feeds Mending or vanilla XP.
  - The custom crimson HUD bar is shown only after the player has absorbed crimson XP at least once.
  - A special enchanting-table offer costs the normal displayed level cost again in crimson levels. Normal level/lapis behavior remains vanilla.
  - For clients **without** the mod: a sidebar scoreboard objective displays crimson levels (only for no-mod players who have absorbed at least once); crimson orbs look like vanilla orbs, and the table's red-glyph effect is rendered as red dust particles.
- **Special book and vanilla bookshelf**
  - Special book = vanilla `minecraft:book` with a `custom_data` marker and custom name, plus an animated red-glow model for modded clients. There is no planned acquisition method; use `/cosmosench book` (admin).
  - Right-clicking a vanilla bookshelf opens a single-bookshelf-slot UI. Modded clients get a compact screen with one centered shelf slot plus their inventory; clients without the mod get the one-row chest fallback with eight locked slots. The modded screen deliberately uses the existing chest menu type plus a post-open marker packet — registering a new menu type would be synced to all clients and would make vanilla/no-mod clients unable to join.
  - Up to 15 valid shelves count; special shelves are counted first (k = min(15, valid special shelves)).
  - At full 15 shelves, the third offer may be replaced/augmented by a special offer with probability `min(1, k/15 × maxSpecialChance)`. The trigger, candidate choice and level are deterministic from the enchanting seed, slot and k.
  - Candidate compatibility is enforced; conflicting vanilla concepts are removed from the offer. The clue always shows the special enchantment.
  - Modded clients receive nearby special-table positions and tint vanilla enchant glyph particles red; no-mod clients get red dust.

## Client compatibility

- The mod is installed on both sides. Vanilla-client players can join and play; custom payloads are sent only when the client registered the channels.
- No new shared-registry items, blocks or entities are added. The special book is a vanilla book and the crimson orb is a vanilla `ExperienceOrb`.
- Client-only features: crimson HUD, custom keybind (default **B** opens the expansion backpack via `/cosmosench backpack`), special book model, crimson orb renderer, red glyph particle tinting.

## Build

Environment used by this repository:

- JDK 25 (`D:\Java\jdk-25.0.4.1+1`)
- Gradle user home `D:\Gradle\home`
- Fabric Loom 1.19-SNAPSHOT, Minecraft 26.4, Fabric Loader 0.20.1, Fabric API 0.169.4+26.4

```powershell
$env:JAVA_HOME='D:\Java\jdk-25.0.4.1+1'
$env:GRADLE_USER_HOME='D:\Gradle\home'
.\gradlew.bat build
```

Jar: `build/libs/cosmosench-0.1.0.jar`.

Explicit deploy task (not run automatically by `build`):

```powershell
.\gradlew.bat deployToTestServer
```

This copies the jar to `server/26.4-fabric-localtest/mods`. Nothing is deployed to the cloud server by this project.

## Configuration

`config/cosmosench.properties` is created on first start. Defaults:

| Key | Default | Meaning |
|---|---|---|
| `maxSpecialChance` | `1.0` | `p = min(1, k/15 × this)` |
| `specialSlot` | `2` | Offer slot eligible for special offers |
| `specialLevelByK` | `true` | Scales the allowed special level with k |
| `fixedCrimsonDrop` | `100` | Crimson points dropped on player death (value not yet specified by the user) |
| `crimsonCostMultiplier` | `1.0` | Debug multiplier; 1.0 = extra cost equals the displayed ordinary level cost |
| `dropCrimsonOnKeepInventory` | `false` | Drop crimson orbs when `keepInventory` is on |
| `scoreboardFallback` | `true` | Show the sidebar scoreboard to eligible no-mod clients |
| `debug` | `false` | Registers the `/cosmosench debug ...` test commands |

## Commands

- `/cosmosench book [player]` — give a special book (OP).
- `/cosmosench backpack` — open the expansion backpack (all players; default client key **B** for modded clients).
- `/cosmosench xp get [player]`, `xp add <points> [player]`, `xp set <level> [player]`, `xp unlock [player]` — OP.
- `/cosmosench reload` — reload config (OP).
- With `debug=true`, OP-only `/cosmosench debug ...` commands: `putbook`, `scan`, `openenchant`, `openshelf`, `setitem`, `click`, `state`, `dropcrimson`, `expset`, `expinfo`.

## Verified in this session

Dedicated local Fabric 26.4 server on port 25568 plus a modded Fabric client and a client with only Fabric API (no cosmosench):

- A 15-shelf ring with 15 special books produced a guaranteed special offer (`costs[2] = 30`); clicking it gave a Diamond Sword with **Sharpness IX**, Looting II, Unbreaking III. Crimson XP went from 100 to 70 (fee = displayed level cost 30).
- A normal slot click worked without crimson cost.
- Crimson orb pickup added 100 points to the crimson pool (`70 级 → 70 级 21%`).
- Expansion II gave capacity 6; stored items were shown; removing the chestplate dropped overflow items and displayed capacity 0.
- A no-mod client joined without error; no custom payload was sent. Its crimson score was visible in the server objective and viewer team for no-mod players.
- Shelf UI: the modded client displayed the compact one-slot screen (single centered slot with the special book plus player inventory), while the client with only Fabric API displayed the vanilla one-row chest screen. Both were opened on the same server; the no-mod client was not affected by the custom menu type because none was registered.
- Client startup loaded the cosmosench resource pack and all mixins without errors.

## Known limitations / notes

- In 26.4 the vanilla enchanting click deducts a number of **ordinary levels equal to `slot + 1`** (observed: displayed cost 30 → ordinary XP level 100 → 97), not the displayed `costs[slot]`. This mod does not alter vanilla behavior; the crimson fee still uses the displayed ordinary level-cost number as confirmed by the user. Check this on the target production version before changing the amount.
- The modded shelf screen still syncs through the vanilla chest menu and hides the eight unused container slots; the item-placement restrictions remain enforced server-side. A single shared menu type is intentionally not registered because menu types are synced and would break no-mod client compatibility.
- Special book acquisition, invisibility, and final balance numbers remain intentionally deferred.
- Homing/rally behavior was compiled and loaded, but not exhaustively exercised in a live client test in this session.
- Crimson orb rendering and the animated special-book glow require the client mod; vanilla clients see the vanilla orb and book textures.
