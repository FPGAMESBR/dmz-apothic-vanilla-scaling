# DMZ Apothic & Vanilla Scaling v2.0 — Design Specification

**Date:** 2026-12-25  
**Target Repository:** `c:\Projetos\dmz-apothic-vanilla-scaling` (`modId: dmzscaling`, Minecraft `1.20.1` Forge)  
**Target Version:** `2.0.0` (upgrade from `1.3.0`)

---

## 1. Intent & Why

In v1.x, `dmzscaling` functioned primarily as a reactive stat-multiplier mod: bosses scaled dynamically down to the player's current DragonMine Z (DMZ) level, vanilla boss AI remained simplistic, DMZ Ki flight trivialized The End and dungeon encounters, defeating scaled bosses granted zero DMZ progression (no Training Points), boss damage ignored DMZ `DEF`, and encounter banners printed long raw-text strings into the Minecraft actionbar.

**v2.0** transforms the mod into a cohesive **DragonMine Z World Progression, Boss Combat, and Ecosystem Integration overhaul** where:
1. Vanilla and modded bosses have **true DMZ Saga-tier progression identity** (you cannot defeat the Ender Dragon or Wither at DMZ Level 1), automatically calibrated live from the active `QuestRegistry` so **Pure DMZ**, **DMZ: OVERHAUL (`dmzrevamp`)**, **DMZ: Sparking (`dmzsparking`)**, **DMZ: Ultra (`dmzultra`)**, and custom modpack saga edits are respected without stale hardcoded numbers.
2. First-time encounters feel like real Dragon Ball boss fights via **First-Kill DMZ Ki Flight Seals** (dimension-wide in The End for the Ender Dragon, arena-radius Domain Seals for sensible ground/dungeon bosses) and a **server-side Vanilla Boss & Mini-Boss Combat Overhaul** that is 100% safe with terrain/arena-modifying mods.
3. Defeating scaled bosses feeds back directly into DMZ progression (**Training Points**, **DEF-aware damage calibration**, **light sublinear transformation balance**, **native DMZ Party & Fusion**, **Dynamic Apotheosis invaders**) with a **clean DMZ-native HUD & notification experience** that matches the player's chosen DMZ HUD style and can be selectively or globally muted.

---

## 2. Goals, Non-Goals, Anti-Goals & Constraints

### Goals
- **Live Saga-Anchored Boss Progression (`SAGA_FIXED` default + `SAGA_THEN_DYNAMIC` rematch mode + `LEGACY_DYNAMIC` fallback):** Reads loaded DMZ sagas from `QuestRegistry` at runtime so `dmzrevamp`, `dmzsparking`, `dmzultra`, and custom quests automatically recalibrate fixed boss tiers.
- **First-Kill Ki Flight Seal:** Disables **only** DragonMine Z Ki flight (`"fly"` skill / `FlyToggleC2S`) in `minecraft:the_end` until the first Ender Dragon kill, and within an arena domain radius around selected non-aerial bosses until their first kill. Permanently unlocks per boss after first defeat.
- **Vanilla Boss & Mini-Boss Combat Overhaul:** Multi-phase server-side combat behaviors for Ender Dragon, Wither, Warden, Elder Guardian, Ravager, Evoker, and Piglin Brute — strictly safe with custom End arena mods/datapacks.
- **Light Sublinear Transformation Balance:** Smooth sublinear curve reading DMZ form + stack form multipliers so transforming always grants a clear power advantage without 1-shotting bosses in Sparking/Ultra/Overhaul.
- **DEF-Aware Damage Calibration:** Uses DMZ's real mitigation math (`StatsData.calculatePostMitigationDamage` / `getMaxDefense()`) alongside Stage 2 anti-oneshot/DoT caps (with under-leveled danger awareness on `SAGA_FIXED`).
- **DMZ Training Point (TP) Rewards:** Fair TP rewards on scaled Boss/Mini-Boss kills using DMZ's `calculateTPGain`, with First-Kill bonus, co-op damage contribution sharing, and anti-farm diminishing returns.
- **Native DMZ HUD & Config Menu Integration:** Replaces cluttered actionbar text with DMZ-native `NotificationHUD` cards & pinned indicators synchronized with `HudStyle.current()`, plus toggles integrated into DMZ's `ConfigMenuScreen` (with client config & `/dmzscaling hud` fallback).
- **Universal Ecosystem & Modpack Support:** `#forge:bosses` / `#c:bosses` auto-detection, datapack entity/dimension profile overrides, dynamic Apotheosis invader scaling + optional Sparking invader pool, native DMZ Party & Fusion detection, and rich admin/player commands (`inspect`, `simulate`, `preset`, `seal`, `hud`, `reload`).
- **Clean Modular Refactoring:** Decompose v1.3 monoliths (`DmzScalingHelpers.java`, `VanillaScalingEvents.java`) into cohesive domain packages.

### Non-Goals
- No custom 3D models, GeckoLib animations, or mandatory client resource packs.
- No hard dependencies on Apotheosis, `dmzrevamp`, `dmzsparking`, `dmzultra`, `noeabosses` (Dragon Block Noea), Twilight Forest, Ice & Fire, Iron's Spellbooks, Alex's Caves, Born in Chaos, or Cataclysm (only `dragonminez` 2.2.x is required).
- No rewriting or overriding DragonMine Z's own native Saga quest bosses (except when optionally spawned as Apotheosis invaders).

### Anti-Goals (Failure Conditions)
- **Arena Softlocks:** Spawning Ender Dragon crystals or barrier entities at hardcoded pillar coordinates that trap inside blocks from *YUNG's Better End Island*, *Stellarity*, *Nullscape*, or *True Ending*.
- **Collateral Flight Blocking / Fall Deaths:** Blocking Elytra, Flying Nimbus, modded flight items/spells, or killing a player with fall damage when DMZ Ki flight is sealed.
- **Normal Mob Bloat:** Regressing v1.3.0's strict normal hostile mob caps (normal mobs must NEVER become 900+ HP sponges).
- **Server Crash from Client Classes:** Loading `NotificationHUD`, `HudStyle`, or `ConfigMenuScreen` on a dedicated server (`Dist.DEDICATED_SERVER`).
- **Ignoring `dmzrevamp` Saga Values:** Using hardcoded Vanilla DMZ numbers when `dmzrevamp` (or custom saga JSONs) has modified saga HP/damage.
- **Visual Clutter:** Spamming chat or large multi-line §-formatted strings across the player's crosshair/actionbar.

### Technical & Build Constraints
- **Platform:** Minecraft `1.20.1`, Forge `47.4.x`, Java 17 (`--release 17`), SRG names for Minecraft/Forge methods and fields (`m_..._`, `f_..._`).
- **Build Pipeline:** Compiled and packaged via `build_and_test.py` (`javac` against local Forge/MC/DMZ/Apotheosis jars, **no Gradle wrapper**). All unit tests run standalone via `DmzScalingSelfTest` without booting a Minecraft instance; Mixin descriptors are verified via `javap` in `build_and_test.py`.
- **In-Game Mod Logo:** `logo.png` MUST be packaged at the root of the output JAR (`logo.png`) and declared via `logoFile="logo.png"` inside `META-INF/mods.toml` (with `build_and_test.py` verifying its presence in the JAR) so the logo displays properly inside Forge's Mods screen.
- **Optional Mixin Safety:** `DmzScalingMixinPlugin` must conditionally apply Apotheosis mixins only when Apotheosis is present, and client-only mixins (`ConfigMenuScreenMixin`) ONLY on client distribution (`FMLEnvironment.dist == Dist.CLIENT`) when the target class & method exist.
- **Performance:** O(1) fast-exit tick handlers (`TRACKED_BOSSES`, active seal checks only when needed); immutable baked config/profile caches on load/reload; `warnOnce` error logging (no silent `catch (Throwable ignored)` on reflection/bridges).

---

## 3. Subsystem Design

### 3.1 Live Saga Benchmark Resolver (`com.dmzscaling.scaling.SagaBenchmarkResolver`)

Rather than hardcoding static HP numbers that break whenever `dmzrevamp`, `dmzsparking`, `dmzultra`, or a modpack edits DMZ quests, v2.0 resolves Saga benchmarks **live from DragonMine Z's `QuestRegistry`**.

- **Refresh Timing:** Resolved on `ServerStartedEvent`, `AddReloadListenerEvent` / datapack reload, and `/dmzscaling reload` (with lazy first-access initialization).
- **Main Chain Resolution:**
  1. Reads `QuestRegistry.getAllSagas()`.
  2. Builds the dependency chain from `Saga.getRequirements().previousSaga`, excluding side/branch/repeatable sagas by default (`movies_saga`, `future_saga`, `prestige_saga`, configurable `excludedBenchmarkSagaIds`).
  3. **Saga Anchor Scope (`sagaAnchorScope` config):**
     - `CORE_DMZ_CHAIN` *(Our Call — default)*: Caps the anchor chain at `buu_saga` (the final core DragonMine Z saga). When `dmzrevamp` is installed, `QuestRegistry` already holds Revamp's modified `android_saga` (~137k HP start) and `buu_saga` (~425k HP start), so bosses automatically scale up to match `dmzrevamp` without forcing the Ender Dragon past Dragon Ball Super sagas (so players can still visit The End before finishing Sparking/GT endgame).
     - `FULL_INSTALLED_CHAIN` *(optional)*: Uses the full installed main chain all the way to the final saga (e.g., `gt_saga` or `dmzsparking_s7_superhero`) for modpacks that want The End as ultimate post-Super endgame.
     - `CUSTOM_SAGAS` *(optional)*: Lets pack authors explicitly name `finalSagaId` and `penultimateSagaId`.
- **Opening & Closing Combat Benchmark Extraction:**
  - For each saga in the chain, inspect its quests in order to extract BOTH:
    1. **Opening benchmark** (first 2 combat quests with `KillObjective`s): maximum `KillObjective.getHealth()` and corresponding `max(meleeDamage, kiDamage)` (avoiding distortion from low-HP sparring/minion objectives like Goten `21k` alongside Gohan SSJ `425k` in Revamp's Buu Quest 1).
    2. **Closing benchmark (`finalSagaEndHp`):** maximum `KillObjective.getHealth()` from the final 2 combat quests of the Final Saga (e.g., Kid Buu `~770K` in Pure DMZ, or Revamp's live equivalent), used directly to calibrate end-of-saga mechanics like the Ender Dragon's Void Barrier HP!
- **Safe Fallback Table:** If `QuestRegistry` is empty or unavailable (e.g., unit tests or broken quest folder), falls back to verified benchmarks:
  - Pure DMZ fallback: `EARLY_SAGA = 2,600 HP / 155 DMG`, `MID_SAGA = 18,000 HP / 850 DMG`, `PENULTIMATE_START = 59,500 HP / 2,400 DMG`, `PENULTIMATE_MID = 95,000 HP / 3,900 DMG`, `FINAL_START = 180,000 HP / 7,500 DMG`.
  - `dmzrevamp` fallback (if registry empty): scales fallback benchmarks proportionally (`~2.3x` HP, `~10x` raw DMG matching Revamp's observed quest table).

#### Saga Band Assignments (User-Decided Anchors + Our Default Mapping)
All bands are multiplied by **DMZ / Ultra / Overhaul Difficulty** (and optional Prestige multiplier) + **Co-op Party HP Bonus**:

| Saga Band | Anchor Formula (Normal Difficulty) | Default Entities |
|---|---|---|
| `FINAL_SAGA_START` | `1.00x` Final Saga start (**User decision:** Ender Dragon at start of last DMZ saga — ~180k Vanilla / ~425k Revamp) | `minecraft:ender_dragon`, `irons_spellbooks:dead_king`, `alexscaves:luxtructosaurus`, `iceandfire:*_dragon`, `born_in_chaos_v1:lord_pumpkinhead*` |
| `PENULTIMATE_SAGA_MID` | Geometric midpoint between Penultimate start and Final start (~100k Vanilla / ~240k Revamp) *(Our Call)* | `minecraft:warden`, `alexscaves:tremorzilla`, `alexscaves:gum_worm`, `twilightforest:hydra`, `twilightforest:snow_queen`, `twilightforest:ur_ghast` |
| `PENULTIMATE_SAGA_START` | `1.00x` Penultimate Saga start (**User decision:** Wither at start of saga prior to last — ~59.5k Vanilla / ~137k Revamp) | `minecraft:wither`, `irons_spellbooks:fire_boss`, `born_in_chaos_v1:krampus`, `twilightforest:alpha_yeti`, `twilightforest:knight_phantom`, `twilightforest:minoshroom` |
| `MID_SAGA` | Frieza/Namek Saga tier (`0.25x` Penultimate start, ~15k Vanilla / ~34k Revamp) *(Our Call)* | `minecraft:elder_guardian`, `twilightforest:lich`, `twilightforest:naga`, `iceandfire:hydra`, `iceandfire:sea_serpent`, `iceandfire:dread_lich`, `alexscaves:forsaken`, `alexscaves:hullbreaker`, `irons_spellbooks:*` minibosses, `born_in_chaos_v1:*` minibosses |
| `EARLY_SAGA` | Saiyan-End / Namek-Start tier (`0.08x` Penultimate start, ~4.8k Vanilla / ~11k Revamp) *(Our Call)* | `minecraft:ravager`, `minecraft:evoker`, `minecraft:piglin_brute`, `iceandfire:cyclops`, `iceandfire:gorgon` |

- **Normal Hostile Mobs (`VanillaMobScaling`):** Unchanged in spirit from v1.3.0 — strictly lightweight and capped (`maxHpMultiplier = 4.0`, `difficultyScaleFactor = 0.25`, `hardMaxHpMultiplier = 6.0`, `hardMaxDamageMultiplier = 3.5`), optionally modulated by subtle dimension multipliers (still strictly below `hardMax`).
- **Multiplayer / Dedicated-Server Per-Player Rules (User Decision):**
  - Default `partyScalingMode = "WEAKEST"` (options: `WEAKEST`, `STRONGEST`, `AVERAGE`, `NEAREST`): in co-op, dynamic/rematch level & power scaling anchors to the **weakest participating player** (and because TP scales with the boss's actual scaled power, a veteran carrying a low-level player gains minimal TP — eliminating boost/carry exploits).
  - In `SAGA_THEN_DYNAMIC`, if **any** participating player still lacks First-Kill for that boss type, the encounter uses **`SAGA_FIXED`**; dynamic rematch scaling activates only when **all** participating players have already unlocked First-Kill.
  - **Anti-Cheese Mid-Fight Co-op Join (`dynamicCoopJoinScaling = true`):** If 1 player pulls a boss (`1P` HP) and additional players join and deal damage mid-fight, the boss's scaled Max HP adjusts upward smoothly for the new party count while preserving the exact current HP percentage (the health bar never "heals" upward, yet groups cannot bypass co-op HP scaling by sending 1 player to tag the boss first).
  - Every reward, first-kill flight unlock, under-leveled danger check, and HUD/seal packet is evaluated **strictly per individual `ServerPlayer`**.

---

### 3.2 Dual Boss Progression Mode, Light Transformation Balance & DEF-Aware Damage (`com.dmzscaling.scaling`)

#### Progression Modes (`bossProgressionMode`)
1. **`SAGA_FIXED` *(Default — User Decision)*:**
   - Every Boss and Mini-Boss spawns with its resolved **Saga Band HP & Damage** × Difficulty × Party bonus (+ optional light transformation factor if enabled).
   - Never shrinks down to DMZ Level 1. Coming back much later at endgame power lets the player feel their growth (just like revisiting an earlier Dragon Ball saga).
2. **`SAGA_THEN_DYNAMIC` *(User Decision — Rematch Mode)*:**
   - **Before First Kill** of that boss type: uses `SAGA_FIXED` (exact Saga progression gate).
   - **After First Kill (Rematch):** switches to dynamic scaling with the Saga Band value acting as the **floor** (`max(sagaFixed, dynamicPowerScaled)`), keeping rematches challenging all the way into Sparking / Ultra / Overhaul endgame.
3. **`LEGACY_DYNAMIC`:** Pure v1.3 dynamic BASE-power scaling from Level 1 (for pack makers who prefer the v1.x model).

#### Light Sublinear Transformation Balance (`TransformationBalance`)
- **Why:** Ignoring transformations allows 15x–40x Sparking/Ultra/Overhaul forms to 1-shot bosses; scaling 100% makes transforming meaningless.
- **Formula:**
  - Read player's active total offensive form multiplier `formMult = max(getFormMultiplier("STR"), getFormMultiplier("PWR")) * max(1.0, stackFormMultiplier)` (safe fallback `1.0`).
  - Sublinear factor:
    $$\text{formScale} = \min\left(\text{maxFormScale},\ 1.0 + (\max(0,\ \text{formMult} - 1.0))^{\text{exp}} \cdot \text{weight}\right)$$
  - Defaults *(Our Call)*: `exp = 0.45`, `weight = 0.35`, `maxFormScale = 3.0`:
    - Base (`1.0x`) → `1.00x` boss HP
    - SSJ1 (`2.0x`) → `1.35x` boss HP (player kills ~1.48x faster)
    - SSJ3 / God (`4.0x`) → `1.57x` boss HP (player kills ~2.55x faster)
    - Sparking/Ultra Blue+Kaioken / UI (`20.0x`) → `2.32x` boss HP (player kills ~8.6x faster, still epic instead of 1-hit kill)
- **No Mid-Fight HP Bar Jumping:**
  - HP scaling uses the player's form state at combat lock.
  - To prevent cheesing (walking up untransformed, locking boss HP, then popping a `25x` form), if a player transforms mid-fight to a higher `formMult` than snapshotted at lock, an equivalent lightweight **incoming damage dampener** (`lockedFormScale / currentFormScale`) scales the excess damage smoothly in `LivingHurtEvent` — leaving the boss's Max HP bar clean and continuous.
- **Mode Defaults *(Our Call)*:** Enabled (`weight = 0.35`) in `SAGA_THEN_DYNAMIC` (rematches) and `LEGACY_DYNAMIC`; optional lighter preset (`fixedBossFormBalanceEnabled = true`, `fixedBossFormThreshold = 3.0`, `fixedBossFormWeight = 0.20`) on `SAGA_FIXED` so early SSJ1/SSJ2 forms are 100% untouched on first-kill Saga bosses while extreme 10x–40x addon forms don't 1-shot them.

#### DEF-Aware Two-Stage Damage Calibration (`DefCalibrationMath`)
- **Stage 1 (`LivingHurtEvent` @ `HIGHEST`, before DMZ Defense/Block/Parry/Evasion):**
  - In **`SAGA_FIXED`**: uses the boss's resolved Saga Band Damage (scaled by Difficulty and proportional ratio to vanilla base attack, so different attacks like melee vs sonic boom vs fireball preserve their relative lethality).
  - In **Dynamic / Rematch modes**: replaces the blind `hpRatio^0.70` curve by probing DMZ's real mitigation via `StatsData.calculatePostMitigationDamage(raw, false, 0.0)` (bounded binary search, cached per scaling evaluation, zero tick cost) so that a direct unblocked hit targets a healthy **12%–20% of the player's Base Max HP after DMZ DEF**. Blocking, parrying, evasion, and transforming still drastically reduce damage through DMZ's native combat loop!
- **Stage 2 (`LivingDamageEvent` @ `HIGH`, after DMZ DEF & Armor):**
  - Preserves per-hit anti-oneshot soft caps (`28%` Boss / `22%` Mini-Boss) and continuous DoT/breath/beam caps (`8%` / `6%`).
  - **Under-Leveled Saga Danger Guard (`SAGA_FIXED`):** When a player challenges a `SAGA_FIXED` boss far below its Saga tier (e.g., Level 1 with `20 HP` vs a `180,000 HP` Buu-Saga Ender Dragon where post-DEF damage exceeds `underleveledBypassFactor * playerMaxHp`, default `4.0x`), Stage 2 allows lethal damage (soft cap does NOT cushion a Level 1 player into tanking 4 hits from a Buu-Saga boss!). Once the player is within fighting range of the boss's Saga tier, the anti-oneshot soft cap protects against unfair spikes normally.

---

### 3.3 First-Kill Persistence & DMZ Ki Flight Seal (`com.dmzscaling.seal`)

#### First-Kill Persistence (`FirstKillProgressData`)
- Stored via Forge/Vanilla `SavedData` on the Overworld `DimensionDataStorage` (`dmzscaling_first_kills.dat`).
- Tracks both `Set<String> worldDefeated` and `Map<UUID, Set<String>> playerDefeated`.
- **Tracking Scope (`firstKillScope` config):**
  - `PER_PLAYER` *(User Decision — default, Dedicated-Server Native)*: Each player tracks their own first-kill unlocks independently. On a dedicated server in `minecraft:the_end` or inside a Boss Domain, a veteran who already earned First-Kill **flies freely**, while a teammate in the same fight who has NOT earned First-Kill **remains flight-sealed**.
  - **Anti-Carry Minimum Damage Contribution Gate (User Decision):** Proximity or DMZ Party membership alone NEVER grants a First-Kill unlock or TP reward! A player must deal at least the required real damage contribution to the boss (including damage dealt to the Ender Dragon's Void Barrier) to unlock First-Kill and break their Flight Seal:
    - Required share: `requiredShare = max(minHardBossHpFraction, min(minFirstKillDamageShare, 0.60 / activeContributors))` — defaults: `minFirstKillDamageShare = 0.15` (`15%` of boss scaled Max HP / total player damage), `minHardBossHpFraction = 0.05` (`5%` absolute minimum of boss Max HP even in large raids).
    - If a player participates in a boss kill with less than the required contribution (e.g., an under-leveled player carried by an endgame friend), they receive **neither** the First-Kill Flight Unlock **nor** TP rewards, and receive a clear DMZ notification explaining their contribution vs the required minimum.
  - `WORLD` *(optional server-admin override)*: First defeat anywhere in the world unlocks globally for all players (still requiring player combat contribution to prevent non-combat death exploits).
  - **Existing-World Migration & Admin Control:** Optional config `importVanillaDragonAdvancement = false` (when enabled by admins of pre-existing servers, recognizes players who already earned `minecraft:end/kill_dragon`), plus `/dmzscaling seal grant <player> <bossId|all>` alongside `reset`.

#### DMZ Ki Flight Seal (`FlightSealManager`)
- **Strict Scope (User Decision):** Blocks **ONLY** DragonMine Z's Ki flight skill (`"fly"` / `FlyToggleC2S`). Never interferes with vanilla Elytra, `dragonminez:flying_nimbus`, modded jetpacks, brooms, rings, or flight spells. Creative and Spectator players are always exempt.
- **Two Seal Types (User Decision):**
  1. **Dimension-Wide Seal (Ender Dragon ONLY):** Active everywhere in `minecraft:the_end` while `!hasFirstKill(player, "minecraft:ender_dragon")`. Broken permanently on the Ender Dragon's first defeat (never re-engages on respawned dragons).
  2. **Arena Domain Seal (Selected Other Bosses):** Active within horizontal radius `domainSealRadius` (default `72.0` blocks) **AND** vertical range `domainSealVerticalRange` (default `±40.0` blocks in Y — preventing underground Wardens at `Y=-50` or deep Elder Guardians from sealing players flying high on the surface at `Y=+70`!) of an alive boss whose entity ID is in `domainFlightSealBosses`, ONLY while `!hasFirstKill(player, bossEntityId)`.
     - Default `domainFlightSealBosses`: `minecraft:wither`, `minecraft:warden`, `minecraft:elder_guardian`, `irons_spellbooks:dead_king`, `born_in_chaos_v1:lord_pumpkinhead`, `born_in_chaos_v1:lord_pumpkinhead_withouta_horse`, `twilightforest:lich`, `twilightforest:minoshroom`, `twilightforest:knight_phantom`, `twilightforest:snow_queen`, `twilightforest:hydra`, `twilightforest:alpha_yeti`.
     - Explicitly excludes aerial bosses (`iceandfire:*_dragon`, `twilightforest:ur_ghast`) by default.
- **Safe Enforcement & Dedicated-Server Sync (Zero Fall-Damage Griefing):**
  - `FlyToggleC2SMixin` cancels incoming `enable == true` flight activation packets when the sender is sealed and triggers a throttled client hint.
  - Periodic server tick check (every 5 ticks, only for players in `the_end` or when tracked domain-seal bosses exist in that dimension): if `skills.isSkillActive("fly")`, calls `skills.setSkillActive("fly", false)`, syncs via DMZ's `StatsSyncS2C`, resets `fallDistance`, and grants safe descent protection (`slow_falling` for 3s or fall-damage immunity until touching ground) so entering a domain mid-flight never kills the player from fall damage.
  - Sends `FlightSealStateS2C` on state transitions AND explicitly re-syncs on `PlayerLoggedInEvent`, `PlayerChangedDimensionEvent`, and `PlayerRespawnEvent` (clearing client state on disconnect) so dedicated servers never drift out of sync after relogging, dying, or switching dimensions.

---

### 3.4 Vanilla Boss & Mini-Boss Combat Overhaul (`com.dmzscaling.combat`)

All combat modules run **100% server-side** inside a lightweight `BossCombatManager` ticked only for UUIDs present in `TRACKED_BOSSES`. Each boss module has an individual config toggle (`enableEnderDragonOverhaul`, `enableWitherOverhaul`, `enableWardenOverhaul`, `enableElderGuardianOverhaul`, `enableMinibossOverhaul`) plus a master switch.

**Universal Safety & Arena-Mod Compatibility Rules:**
- **Zero hardcoded coordinates:** Never spawn crystals, blocks, or entities at hardcoded pillar/arena positions.
- **Open-air validation:** Any dash/blink/escort spawn validates `level.noCollision(...)` relative to the boss/target's current open space; if no safe space exists, gracefully skips movement/spawn.
- **Hard durations:** Every barrier/shield/buff has a strict max tick cap so fights can never softlock.
- **Telegraphed attacks:** Every heavy AoE or phase attack emits distinct particles + sound for `18–25 ticks` before impact, giving skilled DMZ players a window to dash, block, or parry.
- **Anti-Stunlock:** Scaled Bosses gain `+0.60` knockback resistance (`+0.35` Mini-Bosses) so rapid DMZ combos cannot freeze boss AI indefinitely.

#### Per-Boss Combat Kits
1. **Ender Dragon (3 Phases: I `100–60%`, II `60–25%`, III `<25%`):**
   - *Dragon Barrage:* Fires a fan volley of 3 (Phase II) or 5 (Phase III) `DragonFireball` projectiles aimed with light velocity prediction toward the target.
   - *Void Wing Slam (Perch Punish):* If a player stays within 7 blocks while the Dragon is perched for >2.5s, telegraphs (purple portal/dragon_breath ring + growl, 20 ticks) then releases a radial shockwave (damage + knockback) that respects DMZ blocking/parrying.
   - *Void Barrier Phase Transition (60% & 25% HP — 100% Mod-Safe, User-Calibrated Strength):*
     - **Phase Clamping:** Single hits are clamped at the `60%` and `25%` HP thresholds in `LivingHurtEvent` (routing `EnderDragonPart` sub-entity hits properly) so burst attacks cannot silently skip phases.
     - **Shield Protection & Contribution Tracking:** Attached directly to the Ender Dragon entity (zero pillar crystals!). While active (hard cap `12s`), the Dragon's main HP pool is protected and incoming hits are redirected into the Void Barrier pool — **and all damage dealt to the barrier still counts toward each player's combat damage contribution** for anti-carry unlocks and TP.
     - **End-of-Saga Breakable Barrier HP (User Decision):** Barrier HP is calibrated live from `SagaBenchmarkResolver` (`barrierHp = max(0.50 * dragonScaledMaxHp, 0.28 * finalSagaEndHp)`, ~`90K–215K` Pure DMZ / scaled proportionally in `dmzrevamp`): a player at the Dragon's own tier (start of the Final Saga) **cannot** realistically shatter it within 12s and must survive/dodge the phase until the barrier expires cleanly, whereas a player who has **finished the Final Saga** (end-of-Buu / Kid Buu tier or higher) shatters the barrier in **3–6 hits**, triggering a 3s stagger window (`1.25x` vulnerability)!
     - Emits pulsing purple aura rings around the Dragon + a telegraphed ground dragon-breath ring under the target's actual open ground position; expiring at 12s drops the shield cleanly with zero softlock risk.
2. **Wither (2 Phases: I `100–50%`, II `<50%` Wither Armor):**
   - *Skull Barrage:* Salvo of 3 skulls on cooldown (mixing 1 charged blue skull in Phase II).
   - *Shadow Blink & Gravity Well (Anti-Kite):* When damaged from >28 blocks repeatedly without melee engagement, telegraphs dark smoke and either performs an air-validated tactical blink/dash closer or applies a gentle gravitational pull impulse toward the Wither.
   - *Armor Nova (50% HP, once per fight):* 25-tick dark charge telegraph → radial shockwave + spawns 2–3 lightly scaled Wither Skeleton escorts on validated nearby solid ground (tagged so they don't grant boss TP).
3. **Warden:**
   - *Chained Sonic Boom:* Fires 2 sequential Sonic Booms (3 below 40% HP) with audio/particle telegraph — bypasses walls/elevation to punish ranged Ki kiting.
   - *Seismic Sculk Slam:* Telegraphed radial sculk shockwave + Darkness refresh.
   - *Abyssal Lunge:* Targeted leap impulse when opponent is 10–24 blocks away.
4. **Elder Guardian:**
   - *Rapid Prismarine Beam:* Faster beam cadence below 50% HP.
   - *Whirlpool Surge:* Gentle underwater pull toward the Guardian + spawns 2 Guardian escorts once at 50% HP.
5. **Vanilla Mini-Bosses:**
   - *Ravager:* Unstoppable charge knockback resistance + telegraphed Seismic Roar AoE when surrounded.
   - *Evoker:* Double EvokerFang ring around target + short air-validated defensive blink when cornered.
   - *Piglin Brute:* Heavy Leap Slam toward target + fiery cleave radial burst.

---

### 3.5 DMZ Training Point (TP) Rewards (`com.dmzscaling.rewards`)

- **Damage Contribution Tracking (`DamageContributionTracker`):**
  - Records damage dealt per player UUID on every scaled Boss/Mini-Boss (`ConcurrentHashMap<UUID, Map<UUID, Double>>`, pruned on death and `EntityLeaveLevelEvent`).
  - **Overkill Clamping:** Every hit recorded is clamped to `Math.min(actualDamage, remainingEntityOrBarrierHp)` so an endgame player cannot land a single 500K overkill strike on a 1%-HP boss and steal contribution % from players who fought the entire battle.
  - **Projectile / Ki / Summon Attribution:** Resolves damage attribution cleanly through `DamageSource.getEntity()`, `Projectile.getOwner()`, and `OwnableEntity`/`TamableAnimal` owner UUIDs so DMZ Ki Blasts, spells, bows, and summons properly credit the owning player.
  - **Death / Reconnect Persistence:** A player's recorded contribution is **preserved** if they die and return to the fight (or reconnect) during the same boss encounter, and only resets if the boss dies, despawns, or completely exits combat/heals back to 100% unengaged.
- **Reward Formula:**
  - Base raw TP scales smoothly from the defeated entity's tier and scaled HP (calibrated against DMZ's own saga quest rewards so it feels rewarding without invalidating DMZ story missions, configurable `tpRewardScaleMultiplier = 1.0`).
  - Passed through `StatsData.calculateTPGain(rawTp, TpSource.KILL)` so player race, gravity, and DMZ difficulty TP bonuses apply natively!
  - **First-Kill Jackpot:** `2.0x` TP multiplier on a player's first defeat of that boss type (configurable).
  - **Anti-Carry Co-op Sharing (User Decision):** Only players who meet the **minimum damage contribution gate** (default `>= 15%` of boss HP / total player damage, scaling down smoothly to a `5%` floor in large raids — never granted for pure proximity or AFK party leeching!) earn TP. Each qualifying player receives TP proportional to their real damage share and passed through their own `StatsData.calculateTPGain` (with `2.0x` First-Kill bonus on their first qualifying defeat). Because co-op scaling uses the **weakest** player's tier (`WEAKEST`), veterans carrying beginners earn negligible TP from low-tier fights while beginners who fail to deal meaningful damage earn **zero** TP and **zero** flight unlock.
  - **Anti-Farm Protection:**
    - Zero TP if no player dealt damage (prevents mob-grinder / void kills).
    - Configurable per-player, per-boss cooldown diminishing returns (default: kills within 10 minutes yield `50%` → `25%` → `10%` floor).
  - Grants TP directly to `Resources.setTrainingPointsExact(...)` (or DMZ's official TP grant helper) and syncs via `StatsSyncS2C`, firing a clean DMZ-style TP toast (`+18.4K TP`).

---

### 3.6 Native DMZ HUD, Notifications & Config Menu Integration (`com.dmzscaling.client`, `com.dmzscaling.network`)

- **Network Protocol (`com.dmzscaling.network.DmzScalingNetwork`):**
  - Registers Forge `SimpleChannel` (`dmzscaling:main`, protocol `"2"`).
  - `BossNotifyS2C(NotifyType type, String title, String subtitle, String detail, String extra)` — replaces v1.3's raw actionbar text spam.
  - `FlightSealStateS2C(SealState state, String bossName, String dimensionId)` — updates the client's active seal badge only on state transition.
  - `BossContributionS2C(UUID bossUuid, String bossName, double bossHp, double bossMaxHp, double playerDamage, double playerPercent, double requiredPercent, boolean qualified, int rank, int contributorCount, double barrierHp, double barrierMaxHp, int barrierSecondsLeft)` — lightweight throttled update (sent every ~5 ticks only while damage/barrier/phase changes, auto-cleared when combat ends or player leaves arena).
  - `GameplayConfigSyncS2C(boolean canEditGameplay, String progressionMode, boolean flightSealEnabled, boolean combatOverhaulEnabled, boolean tpRewardsEnabled)` — synced on login/OP change so the client knows whether to show or hide server Gameplay options in the DMZ/Sparking Config Menu.
  - `UpdateGameplayConfigC2S(String key, String value)` — strictly validates `sender.hasPermissions(2)` on the server (ignoring unprivileged requests), updates the common config, bakes caches, and re-syncs to authorized players.
- **DMZ-Native Presentation (`DmzHudAdapter` & `BossContributionOverlay` — strictly `Dist.CLIENT`):**
  - Queries `com.dragonminez.client.gui.hud.HudStyle.current()` (`XENOVERSE`, `COMPACT`, `MODERN`, `VANILLA`) and adapts compact formatting/accents automatically.
  - **Boss Contribution & Barrier Meter (`BossContributionOverlay` — `IGuiOverlay` directly below the Boss Bar):**
    - Ultra-slim, sleek DMZ-styled strip positioned dynamically **right beneath the active Minecraft Boss Health Bar** (never blocking the crosshair; adapts automatically to the number of visible boss bars).
    - Displays your **damage dealt + contribution %** (e.g., `24.8K • 13.8% / 15%`), a **thin progress bar with a vertical threshold tick** showing the Anti-Carry minimum required for First-Kill Flight Unlock & TP, shifting cleanly from **Amber** (below threshold) to **Emerald/Cyan (`✓`)** once qualified!
    - In **Multiplayer Co-op** (`contributorCount > 1`), appends compact rank info (`#2 • 3P`), with an optional toggle for compact top-3 rows inspired by DMZ's `WorldBossContributionHUD`.
    - When a boss has an active **Void Barrier** (Ender Dragon Phase II/III), displays a slim pulsing **purple Barrier bar + remaining seconds** directly inside the strip so players immediately see barrier HP and timer.
    - Smooth fade-in on engagement and automatic fade-out 3 seconds after boss death or leaving combat.
  - **Transient Alerts via `NotificationHUD.push(...)`:** Clean, animated DMZ cards positioned by DMZ's own `HudLayout` (never covering the crosshair!):
    - *Boss Encounter:* Title = Boss Name, Subtitle = `180K HP • Buu Tier` (or `Rematch • 1.2M HP`), Extra = Difficulty (omitted if Normal).
    - *Phase Transition:* Compact 1-line title + phase name (e.g., `Ender Dragon` / `Phase II — Void Barrier`).
    - *TP Reward:* `+24.5K TP` / `First Clear Bonus!`.
    - *Seal Broken:* `Flight Seal Broken` / `The End — Ki Flight Unlocked`.
  - **Pinned Flight Seal Badge via `NotificationHUD.pin("dmzscaling_flight_seal", ...)`:** Subtle, non-intrusive DMZ-styled badge active only while Ki flight is sealed (automatically unpinned the instant the player exits the domain or defeats the boss!).
  - **Style & Mute Controls (`dmz_apothic_vanilla_scaling-client.toml`):**
    - `enableAllNotifications` *(Master ON/OFF — default `true`)*
    - `hudDisplayMode`: `DMZ_NATIVE` *(default, follows DMZ `HudStyle`)* | `MINIMAL_ACTIONBAR` *(ultra-short 1-line actionbar)* | `OFF`
    - `showBossContributionBar` *(default `true` — below-bossbar contribution & barrier meter)*
    - `showBossEncounterBanner` *(default `true`)*
    - `showFlightSealIndicator` *(default `true`)*
    - `showBossPhaseAlerts` *(default `true`)*
    - `showTpRewardNotifications` *(default `true`)*
- **DMZ & DMZ: Sparking Config Menu Integration (`ConfigMenuScreenMixin` & `SparkingConfigPageMixin` — client-only, safe fallback):**
  - **Essential-Only Options & Multiplayer Server Visibility Filter (User Decision):**
    - **`INTERFACE` (Visual — Always Visible in Singleplayer & Multiplayer):** Only the 5 essential visual controls backed by `dmz_apothic_vanilla_scaling-client.toml`:
      1. `DMZ Scaling: Notifications` (Master ON/OFF)
      2. `DMZ Scaling: HUD Mode` (Cycles `DMZ_NATIVE` → `MINIMAL_ACTIONBAR` → `OFF`)
      3. `DMZ Scaling: Boss Contribution Bar` (ON/OFF)
      4. `DMZ Scaling: Flight Seal Badge` (ON/OFF)
      5. `DMZ Scaling: Phase & TP Alerts` (ON/OFF)
    - **`GAMEPLAY` (Server/World — Visibility-Filtered):** Shown **ONLY** in Singleplayer (integrated server) OR when the player has OP permission level >= 2 on a dedicated server (`GameplayConfigSyncS2C.canEditGameplay == true`). **Completely hidden** for regular players on multiplayer servers (since editing them wouldn't affect the server). Only the 4 essential gameplay toggles:
      1. `DMZ Scaling: Progression Mode` (Cycles `SAGA_FIXED` → `SAGA_THEN_DYNAMIC` → `LEGACY_DYNAMIC`)
      2. `DMZ Scaling: First-Kill Flight Seal` (ON/OFF)
      3. `DMZ Scaling: Boss Combat Overhaul` (ON/OFF)
      4. `DMZ Scaling: Boss TP Rewards` (ON/OFF)
  - **Dual Menu Support (Standard DMZ + DMZ: Sparking):**
    - Standard DragonMine Z: `ConfigMenuScreenMixin` injects into `com.dragonminez.client.gui.character.ConfigMenuScreen.initializeConfigOptions()`.
    - DMZ: Sparking (which replaces the DMZ config screen with `MenuFrame` / `DragonMineZPage`): `SparkingConfigPageMixin` (gated by `DmzScalingMixinPlugin` on `Dist.CLIENT` + presence of `com.yami.dmzsparking.client.menu.frame.DragonMineZPage`, zero compile-time dependency!) injects into `DragonMineZPage.initPage()` using cached reflection on `DragonMineZPage.toggle(...)` / `action(...)` so the exact same minimal controls + server visibility filter work natively in Sparking's menu too!
  - Both mixins wrap injection in `try/catch` + `warnOnce` so any future UI change degrades gracefully to `dmz_apothic_vanilla_scaling-client.toml` and `/dmzscaling hud`.

---

### 3.7 Ecosystem Integration: Auto-Detection, Data-Driven Profiles, Apotheosis 2.0 & DMZ Party/Fusion

1. **Universal Boss Auto-Detection (`EntityClassifier`):**
   - Priority order: Blacklist → Tamed/Owned Pet & Noea Companion check → Explicit Boss IDs / Datapack Profiles → Explicit Mini-Boss IDs → **Forge Tag Auto-Detection (`forge:bosses`, `c:bosses`)** (opt-in default `true`, automatically excludes DMZ/addon namespaces `dragonminez`, `dmzsparking`, `dmzultra`, `dmzrevamp`, `noeabosses` and Cataclysm unless enabled) → Allowed Normal Mob namespaces.
   - Auto-detected modded bosses default to `PENULTIMATE_SAGA_START` band (configurable `autoDetectedBossDefaultBand`) so unknown boss mods work out of the box.
2. **Data-Driven Entity & Dimension Profiles (`ProfileRegistry`):**
   - Loads optional datapack JSON files from `data/<namespace>/dmzscaling_profiles/*.json` (supporting per-entity `tier`, `sagaBand`, `hpMultiplier`, `damageMultiplier`, `flightSeal`, `tpMultiplier`, and per-dimension multipliers `dimensionOverrides`).
   - Built-in dimension multiplier config (`dimensionHpMultipliers`, `dimensionDamageMultipliers`) for easy global tuning without datapacks.
3. **Cataclysm Active Guard:**
   - Keeps `enableCataclysmBossScaling = false` by default. When enabled, monitors if a Cataclysm boss's incoming player hits are repeatedly clamped far below raw damage and sends a single `warnOnce` in-game admin hint reminding about `damage_cap` / `dps_cap` in `cataclysm-common.toml`.
4. **Apotheosis 2.0 (`ApotheosisFilter` & `ApotheosisInvaderScaler`):**
   - **Dynamic Invader Scaling (`scaleApotheosisInvaders = true`):** Instead of skipping `apoth.boss` entirely, applies a gentle rarity-weighted dynamic boost (`common` 1.0x → `uncommon` 1.15x → `rare` 1.35x → `epic` 1.65x → `mythic` 2.1x → `ancient` 2.8x) anchored to player progression + difficulty, preserving all Apotheosis affixes/gear/loot and granting modest TP on kill!
   - **Optional DMZ: Sparking Invaders (`enableExtraDmzSparkingBosses = true`):** Adds optional bundled Apotheosis boss definitions for iconic `dmzsparking` enemies across high dimensions — **automatically pruned in `BossRegistryMixin` whenever `dmzsparking` is not installed**, guaranteeing zero missing-entity warnings!
5. **Native DMZ Party & Fusion Integration (`DmzStatsBridge`):**
   - Party detection queries `PlayerQuestData.isInParty()` and `getPartyMemberIds()` first (combining official party members within `partyScanRange` with any nearby participating players).
   - Detects active Fusion (`Status.isFused()` / `StatsData.getFusedData()`), counting a fused fighter properly (e.g., `+0.5` extra party weight / fused offense reading) so Fusion fights stay balanced.

6. **Dragon Block Noea (`noeabosses`) Automatic Compatibility (`NoeaCompatBridge` — zero-dependency cached reflection):**
   - **Auto-Detection (`autoDetectDmzNoea = true`, `uncappedBossScalingWithNoea = true`):** Automatically detects `noeabosses` at runtime, displays `Noea` in `/dmzscaling status`, enables uncapped Boss/Mini-Boss scaling in Rematch/Dynamic modes to keep pace with Noea's Ultra Instinct, Ultra Ego, God Ki Enhancement, Bio Evolution, Created Forms, Gamma Protocol, Absorbed Forms, Evil Eye, and Ex-Fusion/Five-Way Fusion, and adds `"noeabosses"` to `DEFAULT_ALLOWED_BOSS_NAMESPACES`.
   - **Noea Boss & Arena Safety:** Never double-scales `NoeaBossEntity` (`BeerusBossEntity`, `WhisBossEntity`, `GrandPriestEntity`, `RaidBoss`, Tournament fighters) and never applies Flight Seals or interrupts mechanics inside Noea's custom dimensions (`noeabosses:tournament_of_power`, `noeabosses:sparring_arena`, `noeabosses:legendary_arena`, `noeabosses:treasure_vault`, `dmzsuper:space`, `dmzsuper:beerus_planet`, `dmzsuper:planet_surface`).
   - **Noea Companion (`WaifuCompanionEntity`) Protection:** Because `WaifuCompanionEntity` extends `NoeaBossEntity` (not `OwnableEntity`/`TamableAnimal`) and stores ownership via its `OWNER_PREFIX` scoreboard tag / `ownerUuid`, `EntityClassifier` explicitly protects Noea companions from ever being scaled as wild mobs/bosses; their damage does NOT bypass a player's personal Anti-Carry threshold (`companionDamageCountsForFirstKill = false` by default).
   - **Combat Clash & Mixin Harmony:**
     - Checks `CloseRangeCombatService.isCommitted(entity)` / `isFlowStateActive(entity)` before applying boss combat teleports, gravity pulls, or forced movement so Noea's close-range combat exchanges and Fly Clashes are never interrupted mid-animation.
     - `FlyToggleC2SMixin` injects cleanly at `@At("HEAD")` without conflicting with Noea's `HellFlightToggleMixin`, and leaves Noea's space travel (`BeerusSpaceFlightEvents` / `AtmosphereTravelService`) completely untouched.

---

### 3.8 Commands, Presets & Modular Code Architecture

#### Commands (`/dmzscaling`)
- `/dmzscaling status` — Live dashboard: detected DMZ addons, active `bossProgressionMode`, resolved Saga Benchmarks from `QuestRegistry` (showing exact Vanilla/Revamp/Sparking numbers!), player data state, dual difficulty layers, active form multiplier, first-kill summary, and live Mob / Mini-Boss / Wither / Warden / Ender Dragon previews.
- `/dmzscaling inspect` — Server-side raycast (up to 32 blocks) on the entity in the player's crosshair: prints entity ID, scaling tier, Saga band, base vs scaled HP/DMG, active combat phase, flight seal status, combat-lock flag, or exact reason why unscaled (blacklisted, tamed, DMZ native, etc.).
- `/dmzscaling simulate <entityId> [dmzLevel]` — Dry-run preview of HP/DMG/TP for any entity at current or specified level without spawning it.
- `/dmzscaling preset <casual|balanced|hardcore|anime>` *(OP 2)* — Applies curated balance bundles cleanly and bakes caches:
  - `casual`: Lighter saga multipliers (`0.65x`), flight seal optional, gentler combat overhaul.
  - `balanced` *(default)*: Exact Saga benchmarks, First-Kill flight seal, full combat overhaul, standard TP.
  - `hardcore`: `SAGA_THEN_DYNAMIC`, tougher phases, higher boss aggression & `1.35x` saga multiplier.
  - `anime`: `SAGA_THEN_DYNAMIC` + higher transformation balance (`weight = 0.45`) + dramatic phase alerts & boosted TP.
- `/dmzscaling seal status` / `/dmzscaling seal grant <player> <bossId|all>` / `/dmzscaling seal reset [player] [bossId|all]` *(OP 2 for grant/reset)* — View, manually grant (for server migrations), or reset First-Kill unlocks.
- `/dmzscaling hud <on|off|native|minimal>` — Quick player-side toggle shortcut.
- `/dmzscaling bosses`, `/dmzscaling rescale` *(OP 2)*, `/dmzscaling reload` *(OP 2 — refreshes `QuestRegistry` benchmarks, datapack profiles, and config caches)*.

#### Modular Package Layout (`src/main/java/com/dmzscaling/`)
```
com/dmzscaling/
  DmzScalingMod.java              # Entrypoint, common/client config registration, DistExecutor client setup
  config/
    DmzScalingConfig.java         # Common config spec + immutable caches
    DmzScalingClientConfig.java   # Client HUD/notification toggles
    PresetManager.java            # casual / balanced / hardcore / anime presets
  scaling/
    SagaBenchmarkResolver.java    # Live QuestRegistry saga chain & benchmark reader
    ScalingEngine.java            # SAGA_FIXED / SAGA_THEN_DYNAMIC / LEGACY_DYNAMIC math + normal mob caps
    DefCalibrationMath.java       # DMZ DEF-aware Stage 1 & Stage 2 damage calibration
    TransformationBalance.java    # Sublinear form/stack scaling & mid-fight excess dampener
    EntityClassifier.java         # Blacklist, pets, explicit IDs, #forge:bosses auto-detect
    ProfileRegistry.java          # Datapack JSON entity/dimension profile loader
  seal/
    FirstKillProgressData.java    # Overworld SavedData (per-player + world first-kill tracking)
    FlightSealManager.java        # Dimension (The End) + Domain (boss radius) DMZ Ki flight seal
  combat/
    BossCombatManager.java        # O(1) tracked boss combat tick dispatcher
    EnderDragonController.java    # 3-phase Dragon Barrage, Void Wing Slam, mod-safe Void Barrier
    WitherController.java         # Skull Barrage, Shadow Blink/Pull, 50% Armor Nova + escorts
    WardenController.java         # Chained Sonic Boom, Seismic Sculk Slam, Abyssal Lunge
    ElderGuardianController.java  # Rapid Prismarine Beam, Whirlpool Surge, escorts
    MinibossController.java       # Ravager, Evoker, Piglin Brute signature attacks
  rewards/
    DamageContributionTracker.java
    TpRewardManager.java          # DMZ TP grants, First-Kill bonus, co-op sharing, anti-farm
  compat/
    DmzStatsBridge.java           # StatsData, PlayerDataState, Party, Fusion, Form reading
    NoeaCompatBridge.java         # Zero-dep reflection for Dragon Block Noea (noeabosses)
    UltraDifficultyBridge.java    # Zero-dep reflection for dmzultra
    OverhaulPrestigeBridge.java   # Zero-dep reflection for dmzrevamp Prestige
    ApotheosisFilter.java         # BossRegistry & MinibossRegistry filtering + Sparking conditional filter
    ApotheosisInvaderScaler.java  # Rarity-weighted dynamic invader scaling
  network/
    DmzScalingNetwork.java        # SimpleChannel registration
    BossNotifyS2C.java
    FlightSealStateS2C.java
    BossContributionS2C.java      # Throttled player contribution, threshold & Void Barrier HUD sync
    GameplayConfigSyncS2C.java    # Syncs OP edit permission + essential gameplay toggles to client
    UpdateGameplayConfigC2S.java  # OP-verified (level >= 2) gameplay toggle updates from DMZ/Sparking menu
  client/
    DmzHudAdapter.java            # Dist.CLIENT bridge to DMZ NotificationHUD & HudStyle
    BossContributionOverlay.java  # Slim DMZ-styled IGuiOverlay below the Boss Health Bar
    DmzScalingClientState.java    # Client-side synced state (seal, contribution, OP gameplay flags)
    DmzConfigMenuBridge.java      # Shared menu option registrar for DMZ ConfigMenuScreen & Sparking DragonMineZPage
    DmzScalingClientEvents.java   # Client disconnect cleanup & HUD state handling
  mixin/
    DmzScalingMixinPlugin.java    # Conditional Apotheosis, Sparking, and Dist.CLIENT mixin gating
    BossRegistryMixin.java
    BossEventsMixin.java
    FlyToggleC2SMixin.java        # Server-side interception of DMZ FlyToggleC2S when sealed
    ConfigMenuScreenMixin.java    # Client-only DMZ ConfigMenuScreen essential Visual & OP-filtered Gameplay toggles
    SparkingConfigPageMixin.java  # Client-only DMZ: Sparking DragonMineZPage integration (zero compile-time dep)
  commands/
    DmzScalingCommands.java       # status, inspect, simulate, preset, seal, hud, bosses, rescale, reload
```

---

## 4. What's Left to the Builder

The builder has full freedom to choose:
- Exact particle types, sound events, cooldown tick constants, and damage fractions for individual boss combat abilities (within the telegraphed, terrain-safe, non-softlocking rules above).
- Exact internal JSON schema field names for `dmzscaling_profiles/*.json` and exact layout order of toggles inside DMZ's `ConfigMenuScreen` `INTERFACE` category.
- Exact `SimpleChannel` packet byte serialization format and unit test organization across `DmzScalingSelfTest` (or split pure-Java test suites invoked by `build_and_test.py`).
- Exact TP base curve constants (provided they scale smoothly across `EARLY_SAGA` → `FINAL_SAGA_START`, pass through `StatsData.calculateTPGain`, and respect First-Kill `2.0x` + diminishing returns).

---

## 5. Summary of Calls Made (To Confirm with User)

1. **`sagaAnchorScope` default = `CORE_DMZ_CHAIN` (`buu_saga` as Final Saga):** Automatically picks up `dmzrevamp`'s modified HP/DMG from `QuestRegistry` (~425k Buu start / ~137k Android start) while still keeping The End reachable before post-Super Sparking/GT sagas (with `FULL_INSTALLED_CHAIN` available as a 1-line config toggle).
2. **Warden default band = `PENULTIMATE_SAGA_MID`** (between Wither and Ender Dragon, ~95k–100k Pure DMZ / ~240k Revamp).
3. **Anti-Carry Threshold Numbers:** Default minimum real damage contribution set to **`15%` of boss scaled HP** (adjusting smoothly for large legit parties down to a **`5%` absolute floor**, configurable in TOML) for both First-Kill Flight Unlock and TP Rewards.
4. **Light Transformation Balance on `SAGA_FIXED`:** Only activates above `3.0x` total form multiplier (so SSJ1/SSJ2 feel completely untouched on first-kill Saga bosses, while 15x–40x Sparking/Ultra/Overhaul forms don't 1-shot them), and activates fully (`weight = 0.35`) in `SAGA_THEN_DYNAMIC` rematches.
5. **Under-Leveled Danger Guard on `SAGA_FIXED`:** Evaluated per victim player; disables the anti-oneshot soft cap if that player is massively under-leveled for a Saga boss (e.g., Level 1 walking into a Buu-Saga Ender Dragon).
