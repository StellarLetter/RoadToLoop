# 朔望之路 (`roadtoloop`)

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
  - Expansion `roadtoloop:expansion` — chestplate, levels I–III, +3/+6/+9 extra inventory slots.
  - Expansion backpack UI: with the client mod, the expansion slots are drawn directly **to the right of the vanilla inventory screen** as a 3-column grid whose height matches the current capacity exactly (3/6/9 slots; nothing is shown at capacity 0). The slots belong to the player's own inventory menu (container id 0), so picking up, placing and shift-clicking out use the normal inventory interactions. The server appends those extra menu slots only for clients that registered the mod's channel; clients without the mod keep the vanilla 46-slot inventory menu and the `/roadtoloop backpack` chest-shaped fallback. The old **B** key binding for the separate backpack window is removed.
  - Homing `roadtoloop:homing` — bow/crossbow, levels I–III. When a player starts drawing, the mod locks the legal target with the smallest crosshair offset (within the level's range and initial half-angle). The lock survives turning during the draw (checked against the player view) and is inherited by arrows fired from that draw (then checked against the arrow velocity). The lock is dropped if the target becomes invalid, exceeds 1.5 × range, or the angle exceeds the level's half-angle (20°/25°/30°). Steering uses a PID controller on the angular error with a 60°/s output limit (3°/tick); the target's movement is lightly led. There is no line-of-sight check or obstacle avoidance: an arrow aims at a wall and collides if the target is behind it.
  - Rally `roadtoloop:rally` — shield, levels I–III, disable cooldown ×0.9/×0.8/×0.7.
  - Invisibility is intentionally not implemented in this version.
- **Special enchantment names are red**: the three custom enchantments and any enchantment above its vanilla maximum level (e.g. Sharpness X) are always drawn in vanilla's curse red wherever their name appears: item and enchanted-book tooltips and the enchanting-table offer clue tooltip. Ordinary enchantments keep the vanilla grey. This is display-only (no item data or server logic changes), so clients without the mod still see vanilla colours.
- **Crimson experience**
  - Separate level/progress pool per player with the vanilla XP curve.
  - On player death, all of the player's crimson XP (current level + progress converted to vanilla-curve points) is dropped as crimson orbs, and their crimson level/progress is cleared. Any player can absorb the orbs; absorption adds crimson XP and never feeds Mending or vanilla XP. `keepInventory` is respected unless `dropCrimsonOnKeepInventory` is enabled.
  - The custom crimson HUD bar is shown only after the player has absorbed crimson XP at least once. It is drawn directly **above the vanilla experience bar and below the health/food row** (5 px bar + 1 px gap). While it is shown, the health, food, armor, air and mount-health rows are pushed up by 6 px through Fabric's status-bar height registry (the held-item tooltip and overlay message follow the new stack height). After unlock the vanilla level number is shifted down 2 px and keeps being drawn on top of the crimson bar; the crimson level number is centred directly above the vanilla number (1 px gap), so the two numbers never overlap each other.
  - A special enchanting-table offer requires the displayed level (`costs[slot]`) as a crimson-level threshold and consumes `slot + 1` crimson levels (1/2/3) per use — the same amount vanilla actually deducts from ordinary levels. Normal level/lapis behavior remains vanilla.
  - With the client mod, a special offer row shows the crimson level requirement just left of the vanilla green requirement number and the crimson cost per use (1/2/3) beside the level icon on the left; its tooltip adds a crimson line in vanilla's `+ N级经验` style (`+ 3级猩红经验`), or a red crimson level requirement when the player lacks it. The option is greyed out and not clickable while the player lacks the required crimson level, mirroring vanilla's insufficient-level look. Vanilla/no-mod clients keep the vanilla display; the server still rejects the click.
  - For clients **without** the mod: a sidebar scoreboard objective displays crimson levels (only for no-mod players who have absorbed at least once); crimson orbs look like vanilla orbs, and the table's red-glyph effect is rendered as red dust particles.
- **Special book and vanilla bookshelf**
  - Special book = vanilla `minecraft:book` with a `custom_data` marker and custom name, plus an animated red-glow model for modded clients. There is no planned acquisition method; use `/roadtoloop book` (admin).
  - Right-clicking a vanilla bookshelf opens a single-bookshelf-slot UI. Modded clients get a furnace-style screen: the vanilla furnace background, a 64x64 bookshelf panel in the upper area, one centered shelf slot, and the standard player inventory below. Clients without the mod get the one-row chest fallback with eight locked slots. The modded screen deliberately uses the existing chest menu type plus a post-open marker packet — registering a new menu type would be synced to all clients and would make vanilla/no-mod clients unable to join.
  - Up to 15 valid shelves count; special shelves are counted first (k = min(15, valid special shelves)).
  - At full 15 shelves, the third offer may be replaced/augmented by a special offer with probability `min(1, k/15 × maxSpecialChance)`. The trigger, candidate choice and level are deterministic from the enchanting seed, slot and k.
  - Candidate compatibility is enforced; conflicting vanilla concepts are removed from the offer. The clue always shows the special enchantment.
  - Modded clients are kept informed of the special shelves near them (continuously, not only while the enchanting-table screen is open) and tint each vanilla enchant glyph by its **source shelf**: glyphs flying out of a shelf holding a special book are red, glyphs from ordinary shelves keep the vanilla colour. No-mod clients get red dust around the enchanting table they are using.

## Client compatibility

- The mod is installed on both sides. Vanilla-client players can join and play; custom payloads are sent only when the client registered the channels.
- No new shared-registry items, blocks or entities are added. The special book is a vanilla book and the crimson orb is a vanilla `ExperienceOrb`.
- Client-only features: crimson HUD, the expansion area inside the inventory screen (client-side rendering plus client-side display slots appended to the player's own inventory menu; the server appends matching slots only for modded clients), special book model, crimson orb renderer, red glyph particle tinting.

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

Jar: `build/libs/roadtoloop-0.1.0.jar`.

Explicit deploy task (not run automatically by `build`):

```powershell
.\gradlew.bat deployToTestServer
```

This copies the jar to `server/26.4-fabric-localtest/mods`. Nothing is deployed to the cloud server by this project.

## Configuration

`config/roadtoloop.properties` is created on first start. Defaults:

| Key | Default | Meaning |
|---|---|---|
| `maxSpecialChance` | `1.0` | `p = min(1, k/15 × this)` |
| `specialSlot` | `2` | Offer slot eligible for special offers |
| `specialLevelByK` | `true` | Scales the allowed special level with k |
| `dropCrimsonOnKeepInventory` | `false` | Drop crimson orbs when `keepInventory` is on |
| `scoreboardFallback` | `true` | Show the sidebar scoreboard to eligible no-mod clients |
| `debug` | `false` | Registers the `/roadtoloop debug ...` test commands |

## Commands

- `/roadtoloop book [player]` — give a special book (OP).
- `/roadtoloop backpack` — open the chest-shaped expansion fallback (all players; intended for clients without the mod — modded clients use the inventory screen instead).
- `/roadtoloop xp get [player]`, `xp add <points> [player]`, `xp set <level> [player]`, `xp unlock [player]` — OP.
- `/roadtoloop reload` — reload config (OP).
- With `debug=true`, OP-only `/roadtoloop debug ...` commands: `putbook`, `scan`, `openenchant`, `openshelf`, `setitem`, `click`, `state`, `dropcrimson`, `expset`, `expinfo`.

## Verified in this session

Dedicated local Fabric 26.4 server on port 25568 plus a modded Fabric client and a client with only Fabric API (no roadtoloop):

- A 15-shelf ring with 15 special books produced a guaranteed special offer (`costs[2] = 30`) and applied the special enchantment. Under the current rule the displayed level is the crimson threshold and each use consumes `slot + 1` crimson levels; the crimson-gating test below verified the charge (30 → 27).
- Crimson gating (isolated Fabric 26.4 server on port 25579 + modded client, zh_cn, 15 special shelves, special offer `costs[2] = 30`): the third row showed the crimson requirement `30` left of the vanilla green requirement `30` and the per-use crimson cost `3` beside the left level icon; with crimson level 5 the row was greyed out exactly like vanilla's insufficient-level state (disabled slot/level sprites, not clickable) and the tooltip showed `猩红等级要求：30` in red; at crimson level 30 the row became active with the crimson numbers in crimson colour and the tooltip listed `花费：3颗青金石`, `+ 3级经验`, `+ 3级猩红经验`. Server-side debug click at crimson level 30 returned `true`, crimson went 30 → 27 and vanilla levels 100 → 97 (3 levels); at crimson level 3 a click returned `false` with no charge.
- A normal slot click worked without crimson cost.
- Crimson orb pickup added 100 points to the crimson pool (`70 级 → 70 级 21%`).
- Expansion II gave capacity 6; stored items were shown; removing the chestplate dropped overflow items and displayed capacity 0.
- A no-mod client joined without error; no custom payload was sent. Its crimson score was visible in the server objective and viewer team for no-mod players.
- Unlock at pickup: with the absorbed flag cleared, admin `xp set 10` kept it false; picking up a 10-point crimson orb changed it to true and advanced the level/progress.
- Death drop: a level-3 (27-point) player's crimson data went to 0 on death; after force-loading the test chunk, the dropped crimson orb was present with Value 27.
- Furnace-style shelf UI: the modded client showed the upper bookshelf panel and single shelf slot, with the vanilla player inventory below; the client with only Fabric API showed the vanilla one-row chest screen. Both were opened on the same server; the no-mod client was not affected by the custom menu type because none was registered.
- Client startup loaded the roadtoloop resource pack and all mixins without errors, including the crimson-gating tooltip/button mixins.
- Per-shelf glyph colouring (isolated Fabric 26.4 server on port 25568 + modded client, shelf ring around an enchanting table): with only the shelf at `(0, 100, 2)` holding a special book and the other ring shelves ordinary, vanilla glyph particles were visible in the world with the enchanting-table screen **closed**; glyphs from the special shelf were red while glyphs from the ordinary shelves stayed white. The server sends the nearby special-shelf positions every scan when they change and no longer requires the player to have the table menu open. Unit tests cover the glyph-source calculation (including vanilla's float boundary rounding) and per-shelf matching.
- Expansion area inside the inventory screen (isolated Fabric 26.4 server on port 25581 + modded dev client + a Fabric-API-only client): the modded client showed the expansion area to the right of the vanilla inventory window with 3×3 slots at Expansion III, 3×2 at II and 3×1 at I; removing the chestplate hid the area (and the stored stack dropped / was picked up again), re-equipping restored it, and the area was still present after respawn. The no-mod client joined with an Expansion III chestplate without errors, kept its vanilla inventory screen (no expansion area) and used `/roadtoloop backpack` as the chest-shaped fallback. `./gradlew build` passes with the new layout/slot unit tests.
- All mod IDs, namespaces, commands, configuration/asset paths and class names were synchronized to `roadtoloop`. This is a breaking data change: old `cosmosench`/`syzygypath` world data is not migrated.
- Special enchantment name colour: with the modded client on an isolated 26.4 test server, the user visually confirmed that special/over-limit enchantment names are red. `./gradlew build` passes, including `EnchantmentUtilTest` for the custom-namespace and over-limit predicates; the mixin loaded on both the test server and client without errors.

## Known limitations / notes

- The expansion area is drawn on the survival inventory screen only. Creative mode uses `CreativeModeInventoryScreen`, which is not extended; creative players can still use `/roadtoloop backpack`. Shift-clicking from the main inventory keeps the vanilla quick-move rules and does not move items into the expansion slots (shift-clicking an expansion slot moves items back to the main inventory).
- In 26.4 the vanilla enchanting click deducts a number of **ordinary levels equal to `slot + 1`** (observed: displayed cost 30 → ordinary XP level 100 → 97), not the displayed `costs[slot]`. This mod does not alter vanilla behavior; the crimson fee matches that actual per-use amount (1/2/3 crimson levels), while the displayed number is the crimson-level threshold for enabling the offer.
- The modded shelf screen still syncs through the vanilla chest menu and hides the eight unused container slots; the item-placement restrictions remain enforced server-side. A single shared menu type is intentionally not registered because menu types are synced and would break no-mod client compatibility.
- Special book acquisition, invisibility, and final balance numbers remain intentionally deferred.
- Homing was smoke-tested in an isolated live server/client: a 10°-offset homing shot at 20 blocks hit a stationary iron golem, while a plain bow at the same offset missed. A 15°-offset shot missed under the 60°/s turn-rate limit. Full lock-angle edge cases and rally remain to be live-tested.
- Crimson orb rendering and the animated special-book glow require the client mod; vanilla clients see the vanilla orb and book textures.
