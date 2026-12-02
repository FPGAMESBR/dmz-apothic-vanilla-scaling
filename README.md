# DMZ Apothic & Vanilla Scaling (`dmzscaling`) — v1.2.1

**CurseForge:** https://www.curseforge.com/minecraft/mc-mods/dmz-apothic-vanilla-scaling

Dynamic **DragonMine Z** (`1.20.1` Forge) scaling for vanilla & modded mobs, mini-bosses, and bosses based on player BASE power and Story Difficulty — works standalone with only DragonMine Z, with optional automatic support for **Apotheosis**, **DMZ Ultra**, **DragonMine Z: OVERHAUL**, and popular boss/mob mods:

1. **Automatic `DragonMine Z: OVERHAUL` (`dmzrevamp`) Compatibility (`[DmzOverhaulCompat]`)**:
   - Auto-detects `dmzrevamp` at runtime: ignores `StatsData.getStrikeDamageNoForms()` (which Overhaul repurposes into Speed/`SPD`) so high Speed never inflates boss HP, while keeping normal `Strike` support when playing without Overhaul.
   - **Uncapped Boss & Mini-Boss Scaling with Overhaul (`uncappedBossScalingWithOverhaul = true`)**: Removes the `maxHpMultiplier` and `maxDamageMultiplier` ceilings for Bosses & Mini-Bosses when Overhaul is installed (guarded by a `1,000,000,000 HP` internal float-overflow safety ceiling and the Stage 2 Post-DEF anti-oneshot soft caps), while **normal hostile mobs always keep their configured caps** (`6.0x` HP / `3.5x` DMG by default). Without Overhaul, standard caps (`250x`/`25x` and `40x`/`12x`) apply.
   - **100% Power Release Normalization**: Reads untransformed DMZ BASE power normalized to 100% Power Release (with and without Overhaul) so suppressing Ki (`5%`–`50%`) cannot cheese boss HP.
   - **Story Difficulty Scaling (`[DifficultyScaling]`)**: Automatically scales mob, mini-boss, and boss HP & damage by the player's chosen difficulty across **DragonMine Z** (`Easy 0.75x/0.5x`, `Normal 1x/1x`, `Hard 2x/1.5x`), **DMZ Ultra Beyond Hard** (`Very Hard 2.5x/1.68x`, `Extreme 3.1x/1.875x`, `Legendary 3.8x/2.07x`, `Ultra Instinct 4.6x/2.25x`), and **DMZ: OVERHAUL** (`Nightmare 4x/2.5x`, `You Must DIE 8x/5x`). Uses normal `1.0x` scaling while the player has not chosen a difficulty yet (clicked `LATER`).

2. **Configurable Apotheosis Boss & Miniboss Filter (`[ApotheosisBossFilter]`)**:
   - Filters non-DragonMineZ Apotheosis world invaders (`minecraft:zombie`, `skeleton`, `blaze`, `enderman`, etc.) out of `BossRegistry` and `MinibossRegistry`, keeping `allowedBossNamespaces` (`dragonminez`, `dmzultra`, `dmzrevamp`) and `preservedBossDimensions` (`twilightforest:twilight_forest`, etc.).
   - **26 Bundled Dragon Mine Z Apotheosis Invaders (`data/apotheosis/bosses/dmz_extra/`)**:
     - **Overworld (10):** Bandit, Red Ribbon Soldier, Red Ribbon Robots 1–3, Evil Clones (Krillin, Piccolo, Nappa, Goku, Vegeta).
     - **Namek (`dragonminez:namek`, 8):** Frieza Soldier, Cui, Dodoria, Zarbon, Transformed Zarbon, Recoome, Burter, Jeice.
     - **Nether & Demon Realm (`minecraft:the_nether`, `dragonminez:demon_realm`, 4):** Dr. Gero, Android 19, Cell Jr., Dabura.
     - **The End & Otherworld (`minecraft:the_end`, `dragonminez:otherworld`, 4):** Cooler, Fifth Form Cooler, Full Power Bojack, Hirudegarn.
   - **Empty-Dimension Safety Fallback (`preserveDimensionIfEmpty = true`)** and **Optional Apotheosis Dependency** (`DmzScalingMixinPlugin`).

3. **Two-Stage DMZ Defense-Aware Hybrid Scaling & Modded Presets**:
   - **Stage 1 (`LivingHurtEvent` @ `HIGHEST`)** & **Stage 2 (`LivingDamageEvent` @ `HIGH`)**: Lets DMZ/Overhaul `DEF`, blocking, parry, and evasion operate naturally, then enforces `maxHitPercentOfPlayerHp` (28% / 22%) and `maxDotHitPercentOfPlayerHp` (8% / 6%) for vanilla AND modded continuous breath/beam/AoE attacks (*Ice & Fire* dragon breath, *Twilight Forest* Hydra/Snow Queen/Ur-Ghast, *Alex's Caves* Tremorzilla beam/acid/radiation, *Iron's Spellbooks* breath/fire/poison pools).
   - **Tamed & Owned Pet Protection (`skipTamedAndOwnedEntities = true`)**: Hatched/tamed *Ice & Fire* dragons, tamed *Tremorzilla*, *Born in Chaos* controlled summons/mounts/friendly guardians, and player-owned summons (`TamableAnimal` / `OwnableEntity`) never receive new boss scaling and freeze scaling once tamed without stripping any pre-tame power.
   - **Expanded Optional Mod Presets (Zero Required Dependencies)**:
     - **Born in Chaos (`born_in_chaos_v1`)**: Full support — *Lord Pumpkinhead* (all 3 Boss Bar phases) & *Krampus* as **Bosses**; *Lord The Headless*, *Lord's Felsteed*, *Sir Pumpkinhead* (all 3 phases + parts), *Missionary*, *Lifestealer* (both forms), *Dire Hound Leader*, *Spiders Mother*, *Glutton Fish*, *Nightmare Stalker*, and *Supreme Bonescaller* (both stages) as **Mini-Bosses**; all other hostile Born in Chaos mobs receive light capped `VanillaMobScaling` via `extraMobNamespaces` (always capped even with Overhaul), with bombs & maggots blacklisted and friendly spirits/mounts/controlled summons automatically skipped.
     - **Twilight Forest**: 8 bosses.
     - **Ice & Fire**: Fire/Ice/Lightning Dragons as bosses + Hydra, Sea Serpent, Cyclops, Gorgon, Dread Lich as mini-bosses.
     - **Iron's Spellbooks**: Dead King & Tyros Fire Boss as bosses + 5 casters as mini-bosses.
     - **Alex's Caves**: Luxtructosaurus & Gum Worm as bosses + Hullbreaker, Forsaken, Tremorzilla as mini-bosses.
     - **L_Ender's Cataclysm**: Opt-in toggle (disabled by default with explicit `damage_cap`/`dps_cap` config warning).

4. **Party Co-op Scaling, Lazy Combat Rescaling & Diagnostics (`[PartyAndCombatScaling]`)**:
   - Co-op party aggregation (`STRONGEST`, `AVERAGE`, `NEAREST`) with `+35%` HP per extra player, lazy combat rescaling, scaled End Crystal healing & Wither passive regen.
   - **In-Game Commands**:
     - `/dmzscaling status` — displays `DMZ: OVERHAUL` detection status, live `Power Release %` -> `100%` normalized BASE power breakdown, and live scaling previews.
     - `/dmzscaling bosses` — displays surviving Apotheosis `BossRegistry` counts per dimension.
     - `/dmzscaling rescale` *(OP level 2)* — forces immediate re-scaling of nearby wild bosses/mini-bosses within 128 blocks while safely skipping tamed/owned pets.

## Build & Self-Test

```bash
python build_and_test.py
```
