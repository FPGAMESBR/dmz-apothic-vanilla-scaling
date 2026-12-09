# DMZ Apothic & Vanilla Scaling (`dmzscaling`) — v1.3.0

**CurseForge:** https://www.curseforge.com/minecraft/mc-mods/dmz-apothic-vanilla-scaling

Dynamic **DragonMine Z** (`1.20.1` Forge) scaling for vanilla & modded mobs, mini-bosses, and bosses based on player BASE power and Story / Ultra Difficulty — works standalone with only DragonMine Z, with optional automatic support for **Apotheosis**, **DMZ: OVERHAUL**, **DMZ: Sparking**, **DMZ: Ultra**, and popular boss/mob mods:

1. **Automatic Addon Compatibility (`[DmzOverhaulCompat]` & `[DmzSparkingAndUltraCompat]`)**:
   - **DragonMine Z: OVERHAUL (`dmzrevamp`):** Auto-detects `dmzrevamp` at runtime, ignores `StatsData.getStrikeDamageNoForms()` (repurposed into Speed/`SPD` by Overhaul) so high Speed never inflates boss HP, enables uncapped Boss/Mini-Boss scaling (`uncappedBossScalingWithOverhaul = true`), and offers optional Prestige difficulty scaling (`includeOverhaulPrestigeDifficulty`).
   - **DMZ: Sparking (`dmzsparking`) & DMZ: Ultra (`dmzultra`):** Auto-detects each addon independently, enables uncapped Boss/Mini-Boss scaling (`uncappedBossScalingWithSparking` / `uncappedBossScalingWithUltra`) to match Dragon Ball Super / Godfall endgame sagas while keeping full `Strike` offense support when playing without Overhaul. Includes `dmzsparking` in `allowedBossNamespaces` and blacklists `dmzsparking:training_post` / `dmzsparking:sparking_wave`.
   - **100% Power Release Normalization & New-World Support:** Reads untransformed DMZ BASE power normalized to 100% Power Release and recognizes newly created characters in brand-new worlds immediately (no relog required).

2. **Dual Difficulty Scaling (`[DifficultyScaling]`)**:
   - Independently reads **DMZ / OVERHAUL Story Difficulty** (`Easy 0.75x/0.5x`, `Normal 1x/1x`, `Hard 2x/1.5x`, `Nightmare 4x/2.5x`, `You Must DIE 8x/5x`) and **DMZ Ultra Beyond Hard** (`Very Hard 2.5x/1.68x`, `Extreme 3.1x/1.875x`, `Legendary 3.8x/2.07x`, `Ultra Instinct 4.6x/2.25x`), plus optional Overhaul Prestige multiplier.
   - Configurable `dualDifficultyMode`: `HIGHEST` *(default)*, `STACK`, `STORY_ONLY`, or `ULTRA_ONLY` — works even if only one layer is chosen.

3. **Balanced Normal Mobs & Two-Stage Boss Scaling**:
   - **Strict Normal Mob Rebalancing (`[VanillaMobScaling]`):** Smooth level curve (`1.25x -> 4.0x` HP, `1.10x -> 2.5x` DMG on Normal), dampened difficulty scaling (`difficultyScaleFactor = 0.25`), and **absolute post-difficulty hard caps** (`hardMaxHpMultiplier = 6.0`, `hardMaxDamageMultiplier = 3.5`) so ambient Zombies/Skeletons never become 900+ HP sponges even on `You Must DIE` or `Ultra Instinct`.
   - **Stage 1 (`LivingHurtEvent` @ `HIGHEST`) & Stage 2 (`LivingDamageEvent` @ `HIGH`):** Scales attacks before DMZ `DEF`/blocking/parry/evasion, then enforces Post-DEF anti-oneshot soft caps (`28%` Boss / `22%` Mini-Boss) and continuous DoT/breath/beam soft caps (`8%` / `6%`) for vanilla, *Ice & Fire*, *Twilight Forest*, *Alex's Caves*, and *Iron's Spellbooks*.
   - **Tamed & Owned Pet Protection (`skipTamedAndOwnedEntities = true`):** Hatched/tamed dragons, tamed Tremorzilla, controlled summons, and mounts are never scaled as wild bosses.

4. **Zero-Dependency Optional Mod Presets & Apotheosis Filter**:
   - **Mod Presets:** Born in Chaos, The Twilight Forest, Ice and Fire: Dragons, Iron's Spellbooks, Alex's Caves, and opt-in L_Ender's Cataclysm (disabled by default with `damage_cap`/`dps_cap` warning).
   - **Apotheosis Boss & Miniboss Filter (`[ApotheosisBossFilter]`):** Keeps `allowedBossNamespaces` (`dragonminez`, `dmzsparking`, `dmzultra`, `dmzrevamp`) and `preservedBossDimensions` (`twilightforest:twilight_forest`), bundles **26 DragonMine Z invaders** across 6 dimensions, registers `BOSS_SPAWN_RULES` for Namek, Demon Realm & Otherworld, and includes empty-dimension fallback protection.

5. **Party Co-op Scaling, Lazy Combat Rescaling & Commands**:
   - Co-op aggregation (`STRONGEST`, `AVERAGE`, `NEAREST`) with `+35%` HP per extra player (cap `2.5x`), lazy combat rescaling, scaled End Crystal healing & Wither passive regen.
   - **Commands:** `/dmzscaling status` (shows active DMZ addons, Player Data State, Story & Ultra difficulty layers, normalized BASE power, and live previews), `/dmzscaling bosses`, and `/dmzscaling rescale` *(OP level 2)*.

## Build & Self-Test

```bash
python build_and_test.py
```
