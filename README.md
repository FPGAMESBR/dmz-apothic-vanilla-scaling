# DMZ Apothic & Vanilla Scaling (`dmzscaling`) — v2.0.0

**CurseForge:** https://www.curseforge.com/minecraft/mc-mods/dmz-apothic-vanilla-scaling

Complete **DragonMine Z** (`1.20.1` Forge) World Progression, Boss Combat Overhaul & Ecosystem Scaling mod. Runs standalone with only DragonMine Z, with zero-dependency automatic support for **Apotheosis**, **DMZ: OVERHAUL (`dmzrevamp`)**, **DMZ: Sparking (`dmzsparking`)**, **DMZ: Ultra (`dmzultra`)**, **Dragon Block Noea (`noeabosses`)**, and popular boss/mob mods.

## Major v2.0 Highlights

1. **Live `QuestRegistry` Saga-Anchored Boss Progression (`[BossProgression]`):**
   - Reads loaded DragonMine Z Sagas directly from `QuestRegistry` at runtime — automatically reflecting **Pure DMZ**, **DMZ: OVERHAUL (`dmzrevamp`)** modified HP/DMG values, **DMZ: Sparking**, **DMZ: Ultra**, and custom quest datapacks.
   - **Ender Dragon** anchors to the start of the Final Core Saga (Buu Saga: ~180K–217K HP Vanilla / ~425K HP Overhaul), **Wither** to the start of the Penultimate Saga (Android Saga: ~59.5K Vanilla / ~137K Overhaul), **Warden** between them, and Vanilla/Modded Mini-Bosses to Early/Mid Saga bands — all scaled by DMZ/Ultra/Overhaul Difficulty & Party.
   - **Dual Modes:** `SAGA_FIXED` *(default)*, `SAGA_THEN_DYNAMIC` *(fixed Saga stats until First-Kill, dynamic endgame rematch scaling afterward)*, and `LEGACY_DYNAMIC`.

2. **First-Kill DMZ Ki Flight Seal & Domain Ki Suppression (`[FlightSeal]`):**
   - Blocks **ONLY** DragonMine Z Ki flight (`"fly"` skill / `FlyToggleC2S`) with safe fall-free descent — **never** blocks Elytra, Flying Nimbus, or modded flight.
   - **Dimension-wide in `minecraft:the_end`** until first Ender Dragon defeat; **Cylindrical Boss Domain** (`72` blocks horizontal, `±40` blocks vertical so underground Wardens/Guardians never seal surface flyers) around selected non-aerial bosses until first defeat.
   - **Domain Ki Suppression:** Selected bosses (**Warden** & **Twilight Forest Ur-Ghast** by default, configurable) nullify ranged DMZ Ki attacks inside their Domain until first defeat (never in The End or Creative).
   - Strictly evaluated **per player** on dedicated servers.

3. **Terrain-Safe Vanilla Boss & Mini-Boss Combat Overhaul (`[BossCombatOverhaul]`):**
   - **Ender Dragon:** 3 phases (`60%` & `25%` HP clamping), End-of-Saga **Void Barrier** attached directly to the Dragon (12s max, zero hardcoded pillar crystals — 100% compatible with *YUNG's Better End Island*, *Stellarity*, *Nullscape*, *True Ending*), **Ki-breakable End Crystal Void Barriers** (all DMZ Ki attacks including Alt+RMB quick blasts), fan Dragon Barrage, and telegraphed Void Wing Slam.
   - **Wither:** Rapid Skull Barrage (charged blue skull in Phase II), anti-kite Shadow Blink / Gravity Pull, and 50% Wither Armor Nova + escorts.
   - **Warden, Elder Guardian, Ravager, Evoker & Piglin Brute:** Chained Sonic Booms, Seismic Sculk Slam, Abyssal Lunge, Rapid Beam + Whirlpool Surge, Double Fang Ring, and anti-stunlock knockback resistance.

4. **Multiplayer Anti-Carry, Boss Contribution Bar & DMZ Training Points (`[TpRewards]`):**
   - Real **DMZ Training Points (TP)** on scaled Boss & Mini-Boss kills via `StatsData.calculateTPGain(..., TpSource.KILL)`, with `2.0x` First-Kill bonus and anti-farm diminishing returns.
   - **Anti-Carry Gate:** Overkill-clamped damage contribution tracking (`15%` default, smoothly adjusted to `5%` floor in large raids), Ki/projectile/summon attribution, death/reconnect persistence, `WEAKEST` default co-op mode, and mid-fight co-op join HP-ratio adjustment.
   - **Boss Contribution & Barrier Meter:** Sleek DMZ-styled overlay right beneath the Boss Health Bar showing live damage, `%`, Anti-Carry threshold tick (Amber → Emerald `✓`), co-op rank, and active Void Barrier HP/timer.

5. **DMZ-Native HUD & Dual Config Menu Integration (`DMZ` + `DMZ: Sparking`):**
   - Clean animated notifications via DragonMine Z's native `NotificationHUD` adapting to `HudStyle.current()`, with essential visual toggles & OP-filtered Gameplay toggles integrated into both **DMZ's `ConfigMenuScreen`** and **DMZ: Sparking's `DragonMineZPage`** (Gameplay toggles stay completely hidden for non-OP players on multiplayer servers).

6. **Ecosystem Integration (`[DmzNoeaCompat]`, `[ApotheosisBossFilter]`, `[AutoDetectionAndProfiles]`):**
   - **Dragon Block Noea (`noeabosses`):** Auto-detected with uncapped rematch scaling, `WaifuCompanionEntity` protection, `CloseRangeCombatService` clash harmony, and protected Noea/Space dimensions.
   - **Universal Auto-Detection & Profiles:** `#forge:bosses` / `#c:bosses` auto-detection, datapack overrides (`data/<ns>/dmzscaling_profiles/*.json`), dimension multipliers, and active Cataclysm `damage_cap` warning.
   - **Apotheosis 2.0:** Rarity-weighted dynamic invader scaling + 26 core DMZ invaders + 6 conditional `dmz_sparking` invaders (auto-pruned when Sparking is absent).
   - **Commands:** `/dmzscaling status`, `inspect`, `simulate`, `preset <casual|balanced|hardcore|anime>`, `seal <status|grant|reset>`, `hud <on|off|native|minimal>`, `bosses`, `rescale`, `reload`.

## Build & Self-Test

```bash
python build_and_test.py
```
