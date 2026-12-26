# DMZ Apothic & Vanilla Scaling v2.0 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Upgrade `dmzscaling` from v1.3.0 to v2.0.0 — delivering live `QuestRegistry` Saga-anchored boss progression (supporting Pure DMZ, Overhaul/Revamp, Sparking, Ultra, and Noea), per-player First-Kill DMZ Ki Flight Seals, anti-carry multiplayer contribution tracking & TP rewards, terrain-safe Vanilla boss combat overhauls with an End-of-Saga Ender Dragon Void Barrier, DMZ-native HUD + Contribution Bar + dual DMZ/Sparking Config Menu integration, dynamic Apotheosis 2.0 scaling, and a clean modular package architecture.

**Architecture:** Decompose the v1.3 monoliths into cohesive domain packages under `com.dmzscaling.*` (`config`, `scaling`, `seal`, `combat`, `rewards`, `compat`, `network`, `client`, `mixin`, `commands`) with pure-Java math/state cores decoupled from Minecraft runtime types so every formula and edge case is verified standalone by `DmzScalingSelfTest` via `build_and_test.py`. Client-only DMZ/Sparking UI classes (`NotificationHUD`, `HudStyle`, `ConfigMenuScreen`, `DragonMineZPage`, `BossContributionOverlay`) are strictly isolated behind `Dist.CLIENT` and conditional `DmzScalingMixinPlugin` checks so dedicated servers never load client bytecode.

**Tech Stack:** Java 17 (`--release 17`), Minecraft `1.20.1`, Forge `47.4.x` (SRG names `m_..._`/`f_..._`), SpongePowered Mixin `0.8.5`, DragonMine Z `2.2.1` API, optional runtime bridges for Apotheosis, DMZ: OVERHAUL (`dmzrevamp`), DMZ: Sparking (`dmzsparking`), DMZ: Ultra (`dmzultra`), and Dragon Block Noea (`noeabosses`), built & tested via `python build_and_test.py`.

**Spec:** [2026-12-25-dmz-scaling-v2-design.md](file:///c:/Projetos/dmz-apothic-vanilla-scaling/docs/superpowers/specs/2026-12-25-dmz-scaling-v2-design.md)

## Global Constraints

- Minecraft `1.20.1`, Forge `47.4.x`, Java 17 (`--release 17`), compiled and packaged via `python build_and_test.py` (no Gradle wrapper).
- Required dependency: `dragonminez` `2.2.x` only. Zero hard dependencies on Apotheosis, `dmzrevamp`, `dmzsparking`, `dmzultra`, `noeabosses`, Twilight Forest, Ice & Fire, Iron's Spellbooks, Alex's Caves, Born in Chaos, or Cataclysm.
- `logo.png` MUST be packaged at JAR root and declared via `logoFile="logo.png"` in `META-INF/mods.toml`.
- Dedicated-server safety: NO client-only class (`Minecraft`, `GuiGraphics`, `NotificationHUD`, `HudStyle`, `ConfigMenuScreen`, `DragonMineZPage`) may ever be referenced or loaded on `Dist.DEDICATED_SERVER`.
- Flight Seal MUST block ONLY DragonMine Z Ki flight (`"fly"` skill / `FlyToggleC2S`) — never Elytra, Flying Nimbus, or modded flight — and must grant safe landing protection without fall damage.
- Boss combat overhaul MUST use zero hardcoded pillar/arena coordinates (100% safe with *YUNG's Better End Island*, *Stellarity*, *Nullscape*, *True Ending*) and hard duration caps (zero softlocks).
- Normal hostile mobs MUST retain v1.3.0 strict hard caps (`hardMaxHpMultiplier = 6.0`, `hardMaxDamageMultiplier = 3.5`).
- Immutable baked config caches on load/reload; O(1) fast-exit tick loops; `warnOnce` logging (never swallow reflection/bridge errors silently).

## Review Focus

1. **Malformed/out-of-range config strings & values** (e.g., `bossProgressionMode=""`, `partyScalingMode="UNKNOWN"`, negative contribution ratios): must normalize cleanly to safe defaults without crashing. *(Pinned in Task 1)*
2. **Cyclic, empty, or outlier-heavy DMZ `QuestRegistry` saga graphs** (e.g., `previousSaga` loop, talk-only opening quest, Revamp's Goten `21K` sparring alongside Gohan SSJ `425K`): must terminate cleanly, ignore sparring outliers, and fall back safely when empty. *(Pinned in Task 2)*
3. **Under-leveled Level 1 player vs `SAGA_FIXED` boss & mid-fight high-multiplier transform cheese**: Level 1 player (`20 HP`) must NOT be shielded by the 28% soft cap against a Buu-tier boss; transforming mid-fight from `1x` to `25x` must dampen excess damage smoothly without jumping the boss's Max HP bar. *(Pinned in Task 3)*
4. **Underground boss vertical seal leak & dedicated-server per-player split**: a Warden at `Y=-50` must NOT seal a player flying on the surface at `Y=+70`; in The End on a dedicated server, Player A (first-kill unlocked) must fly freely next to Player B (sealed). *(Pinned in Task 4)*
5. **Overkill damage stealing co-op contribution & AFK carry exploits**: a late 500K overkill strike on a 180K boss at `1,000 HP` remaining must clamp to `1,000` (`0.56%`) so it cannot steal % or unlock First-Kill; pure proximity / party membership / Noea companion damage must never bypass a player's personal contribution floor. *(Pinned in Task 5)*

---

## File Map Overview

- `src/main/resources/logo.png`, `META-INF/mods.toml`, `dmzscaling.mixins.json`, `build_and_test.py`
- `com/dmzscaling/config/`: `DmzScalingConfig.java`, `DmzScalingClientConfig.java`, `PresetManager.java`
- `com/dmzscaling/scaling/`: `SagaBand.java`, `SagaBenchmarks.java`, `SagaBenchmarkResolver.java`, `EntityProfile.java`, `ProfileRegistry.java`, `EntityClassifier.java`, `TransformationBalance.java`, `DefCalibrationMath.java`, `ScalingEngine.java`
- `com/dmzscaling/seal/`: `FirstKillProgressData.java`, `FlightSealManager.java`
- `com/dmzscaling/rewards/`: `DamageContributionTracker.java`, `TpRewardManager.java`
- `com/dmzscaling/combat/`: `BossCombatState.java`, `BossCombatManager.java`, `EnderDragonController.java`, `WitherController.java`, `WardenController.java`, `ElderGuardianController.java`, `MinibossController.java`
- `com/dmzscaling/compat/`: `DmzStatsBridge.java`, `NoeaCompatBridge.java`, `UltraDifficultyBridge.java`, `OverhaulPrestigeBridge.java`, `ApotheosisFilter.java`, `ApotheosisInvaderScaler.java`
- `com/dmzscaling/network/`: `DmzScalingNetwork.java`, `BossNotifyS2C.java`, `FlightSealStateS2C.java`, `BossContributionS2C.java`, `GameplayConfigSyncS2C.java`, `UpdateGameplayConfigC2S.java`
- `com/dmzscaling/client/`: `DmzScalingClientState.java`, `DmzHudAdapter.java`, `BossContributionOverlay.java`, `DmzConfigMenuBridge.java`, `DmzScalingClientEvents.java`
- `com/dmzscaling/mixin/`: `DmzScalingMixinPlugin.java`, `BossRegistryMixin.java`, `BossEventsMixin.java`, `FlyToggleC2SMixin.java`, `ConfigMenuScreenMixin.java`, `SparkingConfigPageMixin.java`
- `com/dmzscaling/commands/`: `DmzScalingCommands.java`
- `com/dmzscaling/`: `DmzScalingMod.java`, `VanillaScalingEvents.java`

---

### Task 1: v2.0 Config Architecture, Client Config, Presets & In-Game Logo Packaging

**Files:**
- Create: `src/main/resources/logo.png` (copy of repo root `logo.png`)
- Create: `src/main/java/com/dmzscaling/config/DmzScalingClientConfig.java`
- Create: `src/main/java/com/dmzscaling/config/PresetManager.java`
- Modify: `src/main/java/com/dmzscaling/DmzScalingConfig.java` (expand with v2.0 sections, keep package `com.dmzscaling` or move to `com.dmzscaling.config.DmzScalingConfig` with clean imports across repo; use `com.dmzscaling.config.DmzScalingConfig` cleanly while updating existing references in the same task so build stays green!)
- Modify: `src/main/resources/META-INF/mods.toml`
- Modify: `build_and_test.py`
- Test: `src/test/java/com/dmzscaling/DmzScalingSelfTest.java`

**Interfaces:**
- Produces:
  - `com.dmzscaling.config.DmzScalingConfig` (common `ForgeConfigSpec SPEC`, `bakeCaches()`, getters for all v1.3 + v2.0 sections: `[BossProgression]`, `[TransformationBalance]`, `[FlightSeal]`, `[BossCombatOverhaul]`, `[TpRewards]`, `[AutoDetectionAndProfiles]`, `[DmzNoeaCompat]`, `[ApotheosisBossFilter]` + `scaleApotheosisInvaders` + `enableExtraDmzSparkingBosses`, and enum normalizers `normalizeProgressionMode(String)`, `normalizeSagaAnchorScope(String)`, `normalizeFirstKillScope(String)`, `normalizePartyScalingMode(String)`)
  - `com.dmzscaling.config.DmzScalingClientConfig` (client `ForgeConfigSpec SPEC`, getters & setters: `isEnableAllNotifications()`, `getHudDisplayMode()` (`DMZ_NATIVE|MINIMAL_ACTIONBAR|OFF`), `isShowBossContributionBar()`, `isShowBossEncounterBanner()`, `isShowFlightSealIndicator()`, `isShowBossPhaseAlerts()`, `isShowTpRewardNotifications()`, `isShowCoopTopContributors()`, plus `set...` + `saveSafe()`)
  - `com.dmzscaling.config.PresetManager` (`enum Preset { CASUAL, BALANCED, HARDCORE, ANIME }`, `record PresetValues(...)`, `static Optional<Preset> parse(String)`, `static PresetValues valuesFor(Preset)`, `static boolean applyToConfig(Preset)`)

- [ ] **Step 1: Write failing tests in `DmzScalingSelfTest.java` for v2.0 config normalization (Review Focus #1) and presets**

Add tests verifying:
- `DmzScalingConfig.normalizeProgressionMode("")` -> `"SAGA_FIXED"`, `"saga_then_dynamic"` -> `"SAGA_THEN_DYNAMIC"`, `"INVALID"` -> `"SAGA_FIXED"`
- `DmzScalingConfig.normalizePartyScalingMode("INVALID")` -> `"WEAKEST"`, `"strongest"` -> `"STRONGEST"`
- `DmzScalingConfig.normalizeSagaAnchorScope("FULL_INSTALLED_CHAIN")` -> `"FULL_INSTALLED_CHAIN"`, `"bad"` -> `"CORE_DMZ_CHAIN"`
- `DmzScalingConfig.normalizeFirstKillScope("world")` -> `"WORLD"`, `null` -> `"PER_PLAYER"`
- `DmzScalingConfig.getDefaultAllowedBossNamespaces()` contains `"noeabosses"` and `"dmzsparking"`
- `PresetManager.parse("anime")` returns `Preset.ANIME`, `PresetManager.valuesFor(Preset.CASUAL).sagaMultiplier() == 0.65`, `PresetManager.valuesFor(Preset.HARDCORE).progressionMode().equals("SAGA_THEN_DYNAMIC")`

- [ ] **Step 2: Run build to confirm new tests fail**

Run: `python build_and_test.py`
Expected: FAIL (missing `com.dmzscaling.config.*` classes/methods).

- [ ] **Step 3: Copy `logo.png` to `src/main/resources/logo.png`, update `META-INF/mods.toml` (`version="2.0.0"`, `logoFile="logo.png"`), and update `build_and_test.py`**

In `build_and_test.py`:
- Set `MOD_VERSION = "2.0.0"`.
- In `verify_mixins_and_jsons`, assert `"logo.png" in names` and `logoFile="logo.png"` in `META-INF/mods.toml`.
- In `run_tests`, collect all `*.java` files recursively under `src/test/java` so modular test suites compile together.

- [ ] **Step 4: Implement `com.dmzscaling.config.DmzScalingConfig`, `DmzScalingClientConfig`, and `PresetManager`**

- Move `DmzScalingConfig` from `src/main/java/com/dmzscaling/DmzScalingConfig.java` to `src/main/java/com/dmzscaling/config/DmzScalingConfig.java` (deleting the old file and updating imports in existing files so `javac` has zero duplicate class collisions).
- Pin exact spec defaults:
  - `bossProgressionMode = "SAGA_FIXED"`, `sagaAnchorScope = "CORE_DMZ_CHAIN"`, `partyScalingMode = "WEAKEST"`, `firstKillScope = "PER_PLAYER"`
  - `minFirstKillDamageShare = 0.15`, `minHardBossHpFraction = 0.05`, `dynamicCoopJoinScaling = true`, `importVanillaDragonAdvancement = false`, `companionDamageCountsForFirstKill = false`
  - `domainSealRadius = 72.0`, `domainSealVerticalRange = 40.0`, `enableFlightSeal = true`
  - `transformationBalanceWeight = 0.35`, `transformationBalanceExponent = 0.45`, `maxTransformationScaleFactor = 3.0`, `fixedBossFormBalanceThreshold = 3.0`, `fixedBossFormBalanceWeight = 0.20`
  - `underleveledSoftCapBypassRatio = 4.0`
  - `enableTpRewards = true`, `tpRewardScaleMultiplier = 1.0`, `firstKillTpMultiplier = 2.0`, `tpAntiFarmWindowSeconds = 600`
  - `enableBossCombatOverhaul = true` + per-boss toggles (`EnderDragon`, `Wither`, `Warden`, `ElderGuardian`, `Miniboss`), `bossKnockbackResistance = 0.60`, `minibossKnockbackResistance = 0.35`
  - `autoDetectForgeBossTag = true`, `autoDetectedBossDefaultBand = "PENULTIMATE_SAGA_START"`, `autoDetectDmzNoea = true`, `uncappedBossScalingWithNoea = true`, `scaleApotheosisInvaders = true`, `enableExtraDmzSparkingBosses = true`
  - Preserve v1.3 normal mob caps (`maxHpMultiplier=4.0`, `difficultyScaleFactor=0.25`, `hardMaxHpMultiplier=6.0`, `hardMaxDamageMultiplier=3.5`).
- Implement `DmzScalingClientConfig` with all 7 visual toggles + `hudDisplayMode` normalizer.
- Implement `PresetManager` with `CASUAL`, `BALANCED`, `HARDCORE`, `ANIME` presets.

- [ ] **Step 5: Run build & tests**

Run: `python build_and_test.py`
Expected: PASS (all existing 227 + new Task 1 assertions green, `logo.png` verified in JAR).

- [ ] **Step 6: Commit**

```bash
git add -A
git commit -m "feat(config): add v2.0 modular configs, presets, and in-game logo packaging"
```

---

### Task 2: Live Saga Benchmark Resolver, Data-Driven Profiles, Auto-Detection & Noea Protection

**Files:**
- Create: `src/main/java/com/dmzscaling/scaling/SagaBand.java`
- Create: `src/main/java/com/dmzscaling/scaling/SagaBenchmarks.java`
- Create: `src/main/java/com/dmzscaling/scaling/SagaBenchmarkResolver.java`
- Create: `src/main/java/com/dmzscaling/scaling/EntityProfile.java`
- Create: `src/main/java/com/dmzscaling/scaling/ProfileRegistry.java`
- Create: `src/main/java/com/dmzscaling/scaling/EntityClassifier.java`
- Create: `src/main/java/com/dmzscaling/compat/NoeaCompatBridge.java`
- Test: `src/test/java/com/dmzscaling/DmzScalingSelfTest.java`

**Interfaces:**
- Consumes: `DmzScalingConfig` (Task 1)
- Produces:
  - `SagaBand` enum: `EARLY_SAGA`, `MID_SAGA`, `PENULTIMATE_SAGA_START`, `PENULTIMATE_SAGA_MID`, `FINAL_SAGA_START` + `static Optional<SagaBand> parse(String)`
  - `SagaBenchmarks` record: `(String finalSagaId, String penultimateSagaId, double earlyHp, double earlyDmg, double midHp, double midDmg, double penultimateStartHp, double penultimateStartDmg, double penultimateMidHp, double penultimateMidDmg, double finalStartHp, double finalStartDmg, double finalEndHp, boolean resolvedFromLiveRegistry)` + `BandStats statsFor(SagaBand)` + `static SagaBenchmarks defaultFallback(boolean revampLoaded)`
  - `SagaBenchmarkResolver`:
    - Pure-Java core: `record SagaSnapshot(String id, String previousSagaId, List<CombatQuestSample> combatQuests)` and `record CombatQuestSample(double maxObjectiveHp, double maxObjectiveDamage)`
    - `static SagaBenchmarks resolveFromSnapshots(List<SagaSnapshot> sagas, String anchorScope, Set<String> excludedSagas, String customFinalId, String customPenultimateId, boolean revampLoaded)`
    - Runtime entrypoints: `static void refreshFromQuestRegistry()`, `static SagaBenchmarks current()`
  - `EntityProfile` record: `(String entityId, DmzScalingHelpers.ScalingTier tier, SagaBand sagaBand, double hpMultiplier, double damageMultiplier, Boolean flightSealOverride, double tpMultiplier)`
  - `ProfileRegistry`: `static void clearAndLoadFromJsonMap(Map<String, JsonObject> files)`, `static Optional<EntityProfile> getEntityProfile(String entityId)`, `static double getDimensionHpMultiplier(String dimId)`, `static double getDimensionDamageMultiplier(String dimId)`, `static SagaBand resolveDefaultBandFor(String entityId, DmzScalingHelpers.ScalingTier tier)`
  - `NoeaCompatBridge`: `static boolean isNoeaLoaded()`, `static boolean isNoeaCompanion(Entity entity)`, `static boolean isNoeaDimension(String dimensionId)`, `static boolean isInLockedCombat(LivingEntity entity)` (cached reflection on `CloseRangeCombatService.isCommitted` / `isFlowStateActive`, `warnOnce` on failure)
  - `EntityClassifier`: `static DmzScalingHelpers.ScalingTier classify(String entityId, boolean isEnemy, boolean hasForgeBossTag, boolean isTamedOrOwnedOrCompanion)`

- [ ] **Step 1: Write failing tests covering live Saga chain resolution (Vanilla vs Revamp vs Sparking), cyclic/outlier edge cases (Review Focus #2), Profiles, `#forge:bosses` auto-detection, and Noea protection**

Assertions to include:
- Pure DMZ snapshots (`saiyan` -> `frieza` -> `android` 59.5k -> `buu` 175k/217k start, 770k end): `CORE_DMZ_CHAIN` yields `finalStartHp == 217000`, `penultimateStartHp == 59500`, `finalEndHp == 770000`.
- Revamp + Sparking snapshots (`android` 137k, `buu` Q1 with Goten `21k` + Gohan SSJ `425k`, `gt_saga`, `dmzsparking_s7_superhero` 6.5M):
  - `CORE_DMZ_CHAIN` anchors at `buu_saga` (`425000`, NOT `21000`!) and `android_saga` (`137000`).
  - `FULL_INSTALLED_CHAIN` anchors at `dmzsparking_s7_superhero`.
- **Review Focus #2:** Cyclic `previousSaga` (`a -> b -> a`) terminates without infinite loop; empty/non-combat quest list falls back cleanly to `SagaBenchmarks.defaultFallback(...)` with positive HP/DMG.
- `EntityClassifier.classify("mowziesmobs:ferrous_wroughtnaut", true, true, false)` -> `VANILLA_BOSS` (auto-detected via `#forge:bosses`); `classify("noeabosses:beerus_boss", true, true, false)` -> `NONE`; `classify("cataclysm:ignis", true, true, false)` -> `NONE` (when Cataclysm disabled); `classify("iceandfire:fire_dragon", true, true, true)` -> `NONE` (tamed/companion).
- `ProfileRegistry` JSON override changes an entity's `SagaBand`, `hpMultiplier`, and dimension multiplier.
- `NoeaCompatBridge.isNoeaDimension("noeabosses:tournament_of_power")` and `"dmzsuper:space"` -> `true`; `"minecraft:the_end"` -> `false`.

- [ ] **Step 2: Run build to confirm tests fail**

Run: `python build_and_test.py`
Expected: FAIL (missing `scaling.*` / `NoeaCompatBridge` symbols).

- [ ] **Step 3: Implement `SagaBand`, `SagaBenchmarks`, `SagaBenchmarkResolver`, `EntityProfile`, `ProfileRegistry`, `NoeaCompatBridge`, and `EntityClassifier`**

- In `SagaBenchmarkResolver.resolveFromSnapshots`: build chain defensively with visited-set cycle guard; exclude side sagas (`movies_saga`, `future_saga`, `prestige_saga`); take `max(KillObjective.getHealth())` across the first 2 combat quests for start benchmark and across the final 2 combat quests for `finalEndHp`; compute `PENULTIMATE_SAGA_MID = Math.sqrt(penultimateStart * finalStart)` (geometric midpoint).
- In `SagaBenchmarkResolver.refreshFromQuestRegistry()`: inspect `QuestRegistry.getAllSagas()` via DMZ's public `Saga`/`Quest`/`KillObjective` API (wrapped in `try/catch` + `warnOnce`).
- In `NoeaCompatBridge`: zero-dependency cached reflection for `CloseRangeCombatService.isCommitted(Entity)`, `isFlowStateActive(Entity)`, and `WaifuCompanionEntity` class check + `"noea_owner:"` / `OWNER_PREFIX` tag check.

- [ ] **Step 4: Run build & tests**

Run: `python build_and_test.py`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/dmzscaling/scaling src/main/java/com/dmzscaling/compat/NoeaCompatBridge.java src/test/java/com/dmzscaling/DmzScalingSelfTest.java
git commit -m "feat(scaling): add live SagaBenchmarkResolver, data-driven profiles, auto-detection, and Noea bridge"
```

---

### Task 3: Dual Progression Scaling Engine, Light Transformation Balance & DEF-Aware Damage Calibration

**Files:**
- Create: `src/main/java/com/dmzscaling/scaling/TransformationBalance.java`
- Create: `src/main/java/com/dmzscaling/scaling/DefCalibrationMath.java`
- Create: `src/main/java/com/dmzscaling/scaling/ScalingEngine.java`
- Test: `src/test/java/com/dmzscaling/DmzScalingSelfTest.java`

**Interfaces:**
- Consumes: `DmzScalingConfig` (Task 1), `SagaBand`, `SagaBenchmarks`, `EntityProfile` (Task 2), `DmzScalingHelpers.PlayerBasePower`, `DmzScalingHelpers.ComputedScaling`, `DmzScalingHelpers.DifficultyScale`
- Produces:
  - `TransformationBalance`:
    - `static double computeSublinearFormFactor(double totalFormMult, double exponent, double weight, double maxFactor)`
    - `static double computeFixedModeFormFactor(double totalFormMult, double threshold, double exponent, double weight, double maxFactor)`
    - `static float computeMidFightExcessDampener(double lockedFormFactor, double currentFormFactor)` (returns multiplier in `(0, 1.0]`, never increases damage)
  - `DefCalibrationMath`:
    - `static double solvePreMitigationRawDamage(double targetPostDefDamage, double minRaw, double maxRaw, java.util.function.DoubleUnaryOperator postMitigationFn)` (20-step monotonic binary search)
    - `static float applyStage2SoftCap(float postDefDamage, float unscaledFloor, float victimMaxHp, double maxHitPct, boolean allowUnderleveledBypass, double underleveledBypassRatio)`
  - `ScalingEngine`:
    - `record ScalingContext(String entityId, DmzScalingHelpers.ScalingTier tier, double vanillaBaseHp, double vanillaBaseAtk, SagaBand band, SagaBenchmarks benchmarks, EntityProfile profile, String dimensionId, DmzScalingHelpers.PlayerBasePower partyPower, int partyCount, boolean anyParticipantLacksFirstKill, double activeFormMult, boolean uncappedMode)`
    - `record ScalingResult(DmzScalingHelpers.ComputedScaling scaling, String effectiveMode, double lockedFormFactor, double targetHp, double sagaFloorHp)`
    - `static DmzScalingHelpers.PlayerBasePower aggregatePartyPower(List<DmzScalingHelpers.PlayerBasePower> powers, String mode)` (adds `WEAKEST` support alongside `STRONGEST`, `AVERAGE`, `NEAREST`)
    - `static ScalingResult computeEntityScaling(ScalingContext ctx)`
    - `static float computeMidFightCoopJoinNewHealth(float currentHp, float oldMaxHp, float newMaxHp)` (preserves exact HP ratio without healing upward)

- [ ] **Step 1: Write failing unit tests covering `SAGA_FIXED`, `SAGA_THEN_DYNAMIC` (co-op first-kill precedence), `WEAKEST` party mode, sublinear form balance, mid-fight form dampener, DEF binary search, under-leveled danger guard (Review Focus #3), and mid-fight co-op join HP ratio preservation**

Assertions to include:
- `aggregatePartyPower([Lv.20, Lv.500], "WEAKEST")` selects `Lv.20` (and chooses the weakest player's difficulty cleanly).
- `SAGA_FIXED` at DMZ Level 1 for `minecraft:ender_dragon` (`vanillaHp=200`, `FINAL_SAGA_START=180000`, Normal) -> `targetHp == 180000` (cannot defeat at Level 1!). With `Hard (2x)` -> `360000`. With `dmzrevamp` benchmark (`425000`) -> `425000`.
- `SAGA_THEN_DYNAMIC`:
  - `anyParticipantLacksFirstKill = true` -> uses `SAGA_FIXED` even if another player is Lv.1000.
  - `anyParticipantLacksFirstKill = false` (Rematch) with Lv.1000 player -> exceeds `sagaFloorHp` dynamically; with weak player -> never drops below `sagaFloorHp`.
- `TransformationBalance`: `formMult=1.0 -> 1.0`, `formMult=2.0 -> 1.35`, `formMult=20.0 -> ~2.32`; on `SAGA_FIXED` with `threshold=3.0`, `formMult=2.5 -> 1.0` (SSJ1/SSJ2 untouched!), `formMult=20.0 -> >1.0`; **Review Focus #3:** transforming mid-fight from locked `1.0` to `2.32` yields dampener `~0.431` (boss Max HP never jumps!).
- `DefCalibrationMath.solvePreMitigationRawDamage`: given a mock mitigation function `raw -> Math.max(1.0, raw * 0.25 - 500.0)` and `targetPostDefDamage = 1000.0`, solves to within `1%` (`raw ≈ 6000.0`).
- **Review Focus #3:** `applyStage2SoftCap(postDef=5000f, unscaledFloor=10f, victimMaxHp=20f, maxHitPct=0.28, allowUnderleveledBypass=true, bypassRatio=4.0)` -> returns `5000f` (lethal to Level 1 player!), whereas `victimMaxHp=25000f` with `postDef=9000f` -> capped cleanly to `7000f` (`28%`).
- `computeMidFightCoopJoinNewHealth(144000f, 180000f, 243000f)` -> `194400f` (`80.0%` preserved).
- Normal hostile mob at Lv.500 + `You Must DIE (8x)` still obeys `hardMaxHpMultiplier = 6.0` (20 HP zombie <= 120 HP).

- [ ] **Step 2: Run build to confirm tests fail**

Run: `python build_and_test.py`
Expected: FAIL.

- [ ] **Step 3: Implement `TransformationBalance`, `DefCalibrationMath`, and `ScalingEngine`**

- Apply dimension HP/damage multipliers from `ProfileRegistry` (clamping `VANILLA_MOB` strictly below `hardMaxHpMultiplier`/`hardMaxDamageMultiplier`).
- Respect `SAFE_MAX_ENTITY_HP` (`1_000_000_000.0`) and `SAFE_MAX_DMG_MULTIPLIER` (`1_000_000.0`) safety ceilings.
- Ensure `ScalingEngine.computeEntityScaling` returns immutable `ScalingResult` with zero mutation of inputs.

- [ ] **Step 4: Run build & tests**

Run: `python build_and_test.py`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/dmzscaling/scaling/TransformationBalance.java src/main/java/com/dmzscaling/scaling/DefCalibrationMath.java src/main/java/com/dmzscaling/scaling/ScalingEngine.java src/test/java/com/dmzscaling/DmzScalingSelfTest.java
git commit -m "feat(scaling): implement dual Saga/Rematch engine, transformation balance, and DEF-aware calibration"
```

---

### Task 4: First-Kill Persistence (`SavedData`) & Per-Player DMZ Ki Flight Seal

**Files:**
- Create: `src/main/java/com/dmzscaling/seal/FirstKillProgressData.java`
- Create: `src/main/java/com/dmzscaling/seal/FlightSealManager.java`
- Create: `src/main/java/com/dmzscaling/mixin/FlyToggleC2SMixin.java`
- Modify: `src/main/java/com/dmzscaling/mixin/DmzScalingMixinPlugin.java`
- Modify: `src/main/resources/dmzscaling.mixins.json`
- Modify: `build_and_test.py` (verify `FlyToggleC2S` Mixin target descriptor!)
- Test: `src/test/java/com/dmzscaling/DmzScalingSelfTest.java`

**Interfaces:**
- Consumes: `DmzScalingConfig` (Task 1), `NoeaCompatBridge` (Task 2)
- Produces:
  - `FirstKillProgressData extends SavedData`:
    - `static FirstKillProgressData get(ServerLevel overworldOrAny)`
    - `boolean hasFirstKill(UUID playerId, String bossEntityId, String scope)`
    - `boolean markFirstKill(UUID playerId, String bossEntityId)` (returns `true` if newly unlocked for that player)
    - `boolean resetPlayer(UUID playerId, String bossEntityIdOrAll)` / `void grantPlayer(UUID playerId, String bossEntityId)`
    - `Set<String> getDefeatedByPlayer(UUID playerId)` / `Set<String> getDefeatedWorld()`
    - Pure-Java NBT roundtrip helpers `saveToTag(CompoundTag)` / `loadFromTag(CompoundTag)`
  - `FlightSealManager`:
    - `enum SealType { NONE, DIMENSION_END, BOSS_DOMAIN }`
    - `record ActiveDomainBoss(UUID entityUuid, String entityId, String displayName, String dimensionId, double x, double y, double z)`
    - `record SealEvaluation(SealType type, String bossEntityId, String bossDisplayName, String dimensionId)`
    - Pure-Java core: `static SealEvaluation evaluateSeal(UUID playerId, String playerDimId, double px, double py, double pz, boolean creativeOrSpectator, boolean sealEnabled, String firstKillScope, Predicate<String> hasFirstKillFn, Collection<ActiveDomainBoss> activeDomainBosses, double horizontalRadius, double verticalRange)`
    - Server runtime: `static boolean isPlayerSealed(ServerPlayer player)`, `static SealEvaluation evaluateForPlayer(ServerPlayer player)`, `static void enforceTick(ServerPlayer player)`, `static void registerActiveDomainBoss(LivingEntity boss, String entityId)`, `static void unregisterActiveDomainBoss(UUID uuid)`, `static void clearAll()`

- [ ] **Step 1: Write failing tests covering First-Kill `PER_PLAYER` vs `WORLD` tracking, Dimension-wide End seal (Ender Dragon ONLY), cylindrical Domain seal vertical limit & dedicated-server per-player split (Review Focus #4), Creative exemption, and Noea dimension exemption**

Assertions to include:
- `FirstKillProgressData` marks `"minecraft:ender_dragon"` for Player A only -> `hasFirstKill(A, ..., "PER_PLAYER") == true`, `hasFirstKill(B, ..., "PER_PLAYER") == false`; under `"WORLD"` both return `true`; `resetPlayer(A, "all")` clears A.
- **Review Focus #4 (Dedicated-Server Split):** In `"minecraft:the_end"`, Player A (unlocked) -> `SealType.NONE`; Player B (not unlocked) -> `SealType.DIMENSION_END` (`"minecraft:ender_dragon"`).
- **Review Focus #4 (Vertical Underground Guard):** Active Warden at `(0, -50, 0)` with `horizontalRadius=72, verticalRange=40`:
  - Player at `(10, -45, 10)` -> `SealType.BOSS_DOMAIN` (`"minecraft:warden"`).
  - Player flying on surface at `(10, 70, 10)` (`|deltaY| = 120 > 40`) -> `SealType.NONE`!
- Creative/Spectator player in The End -> `SealType.NONE`.
- Player in `"noeabosses:tournament_of_power"` or `"dmzsuper:space"` -> `SealType.NONE`.
- Active Ice & Fire dragon (`"iceandfire:fire_dragon"`, not in `domainFlightSealBosses`) -> `SealType.NONE`.

- [ ] **Step 2: Run build to confirm tests fail**

Run: `python build_and_test.py`
Expected: FAIL.

- [ ] **Step 3: Implement `FirstKillProgressData`, `FlightSealManager`, `FlyToggleC2SMixin`, and register in `dmzscaling.mixins.json` + `build_and_test.py` descriptor verification**

- `FlyToggleC2SMixin`: targets `com.dragonminez.common.network.C2S.FlyToggleC2S`, injects `@Inject(method = "lambda$handle$0", at = @At("HEAD"), cancellable = true, remap = false)` — if `enable == true` and `FlightSealManager.isPlayerSealed(player)`, cancels activation cleanly (never touches `enable == false` and does not conflict with Noea's `HellFlightToggleMixin`) and notifies throttled seal hint.
- `FlightSealManager.evaluateForPlayer(ServerPlayer)`: when `DmzScalingConfig.isImportVanillaDragonAdvancement()` is true and checking `"minecraft:ender_dragon"`, also treats completed vanilla advancement `minecraft:end/kill_dragon` as unlocked.
- `FlightSealManager.enforceTick(ServerPlayer)`: O(1) fast-exit when not in `the_end` and no active domain bosses in player's dimension; every 5 ticks, if `skills.isSkillActive("fly")` while sealed, sets `skills.setSkillActive("fly", false)`, syncs `StatsSyncS2C`, resets `fallDistance`, and applies brief `MobEffects.SLOW_FALLING` (`60 ticks`, ambient/no particles) for safe descent! Never touches Elytra or `FlyingNimbusEntity`.
- Add `javap` check in `build_and_test.py` verifying `FlyToggleC2S.lambda$handle$0` descriptor in `JAR_DMZ`!

- [ ] **Step 4: Run build & tests**

Run: `python build_and_test.py`
Expected: PASS (with `FlyToggleC2S` Mixin descriptor verified).

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/dmzscaling/seal src/main/java/com/dmzscaling/mixin/FlyToggleC2SMixin.java src/main/java/com/dmzscaling/mixin/DmzScalingMixinPlugin.java src/main/resources/dmzscaling.mixins.json build_and_test.py src/test/java/com/dmzscaling/DmzScalingSelfTest.java
git commit -m "feat(seal): add FirstKillProgressData and per-player DMZ Ki Flight Seal"
```

---

### Task 5: Anti-Carry Damage Contribution Tracker, DMZ Stats/Party/Fusion Bridges & TP Rewards

**Files:**
- Create: `src/main/java/com/dmzscaling/rewards/DamageContributionTracker.java`
- Create: `src/main/java/com/dmzscaling/rewards/TpRewardManager.java`
- Create: `src/main/java/com/dmzscaling/compat/DmzStatsBridge.java`
- Create: `src/main/java/com/dmzscaling/compat/UltraDifficultyBridge.java`
- Create: `src/main/java/com/dmzscaling/compat/OverhaulPrestigeBridge.java`
- Test: `src/test/java/com/dmzscaling/DmzScalingSelfTest.java`

**Interfaces:**
- Consumes: `DmzScalingConfig` (Task 1), `NoeaCompatBridge` (Task 2), `FirstKillProgressData` (Task 4)
- Produces:
  - `DamageContributionTracker`:
    - `record PlayerContribution(UUID playerId, double damageDealt, double percentOfEffectivePool, double requiredPercent, boolean qualified, int rank, int totalContributors)`
    - `void recordDamage(UUID bossUuid, UUID playerId, double rawDamage, double remainingTargetHp)` (applies **overkill clamping** `Math.min(rawDamage, remainingTargetHp)`)
    - `List<PlayerContribution> evaluateContributions(UUID bossUuid, double bossScaledMaxHp, double minShareConfig, double hardFloorConfig)` (returns sorted immutable list by damage descending)
    - `void clearBoss(UUID bossUuid)`
    - `static UUID resolveAttributablePlayer(DamageSource source, boolean allowCompanionCredit)` (resolves direct `ServerPlayer`, `Projectile.getOwner()`, `OwnableEntity`/`TamableAnimal` owner UUID, and respects `NoeaCompatBridge.isNoeaCompanion`)
  - `TpRewardManager`:
    - Pure-Java math:
      - `static double computeBaseRawTp(DmzScalingHelpers.ScalingTier tier, double bossScaledMaxHp, double configScale)`
      - `static double computeAntiFarmFactor(int recentKillsInWindow)` (`0 -> 1.0`, `1 -> 0.50`, `2 -> 0.25`, `>=3 -> 0.10`)
      - `static int computePlayerFinalTp(double baseRawTp, double damageShare, boolean firstKill, double firstKillMult, double antiFarmFactor, IntUnaryOperator dmzCalculateTpGainFn)`
    - Server runtime: `record KillRewardOutcome(UUID playerId, boolean newlyUnlockedFirstKill, boolean qualified, double damagePercent, double requiredPercent, int tpGranted)`
    - `static List<KillRewardOutcome> handleScaledBossDeath(ServerLevel level, LivingEntity boss, String entityId, DmzScalingHelpers.ScalingTier tier, double scaledMaxHp)`
  - `DmzStatsBridge`: extracts `readPlayerDiagnostics`, `readPartyParticipants` (integrating native DMZ `PlayerQuestData.getPartyMemberIds()` + `Status.isFused()`), active form multiplier (`getFormMultiplier` + `getStackFormMultiplier`), and `calculatePostMitigationDamage` probe.

- [ ] **Step 1: Write failing tests covering overkill clamping (Review Focus #5), anti-carry threshold scaling across 1P / 2P / 6P, death persistence, TP formula + First-Kill `2.0x` + anti-farm diminishing returns, and zero TP on non-combat deaths**

Assertions to include:
- **Review Focus #5 (Overkill Clamping):** Boss `180,000 HP`. Player A deals `179,000` (with remaining `180,000`), Player B lands `500,000` when remaining HP is `1,000`. Recorded damages MUST be `A = 179,000` (`99.44%`, qualified=true) and `B = 1,000` (`0.56%`, qualified=false)!
- Duo carry test: Veteran deals `179,500`, Level 1 leech deals `500` (`0.28% < 15%`) -> Leech `qualified == false` (no First-Kill unlock, `tp == 0`).
- Legit 4-player party: each deals `45,000` (`25% >= 15%`) -> all 4 `qualified == true`.
- Legit 6-player raid: required share adjusts to `max(0.05, min(0.15, 0.60/6)) = 0.10`; players with `12%` qualify, player with `3%` does not.
- `computeAntiFarmFactor`: `0 -> 1.0`, `1 -> 0.50`, `2 -> 0.25`, `3 -> 0.10`, `10 -> 0.10`.
- `computePlayerFinalTp` with `firstKill=true` applies `2.0x` and passes through DMZ's `calculateTPGain` hook.
- Empty contributor map (void/command `/kill`) returns empty outcomes (0 TP, 0 unlocks).

- [ ] **Step 2: Run build to confirm tests fail**

Run: `python build_and_test.py`
Expected: FAIL.

- [ ] **Step 3: Implement `DamageContributionTracker`, `TpRewardManager`, `DmzStatsBridge`, `UltraDifficultyBridge`, and `OverhaulPrestigeBridge`**

- In `TpRewardManager.handleScaledBossDeath`: grant TP via DMZ `Resources.setTrainingPointsExact(cur + gained)` and sync via DMZ `StatsSyncS2C`; record anti-farm timestamps per `(playerUUID, entityId)` with expiry pruning (`tpAntiFarmWindowSeconds`).
- In `DmzStatsBridge`: consolidate the reflection bridges cleanly out of `VanillaScalingEvents` and read native DMZ party IDs + `Status.isFused()` (`+0.5` effective party weight when fused).

- [ ] **Step 4: Run build & tests**

Run: `python build_and_test.py`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/dmzscaling/rewards src/main/java/com/dmzscaling/compat/DmzStatsBridge.java src/main/java/com/dmzscaling/compat/UltraDifficultyBridge.java src/main/java/com/dmzscaling/compat/OverhaulPrestigeBridge.java src/test/java/com/dmzscaling/DmzScalingSelfTest.java
git commit -m "feat(rewards): add overkill-clamped anti-carry tracker, DMZ TP rewards, and native party/fusion bridge"
```

---

### Task 6: Terrain-Safe Vanilla Boss & Mini-Boss Combat Overhaul + Ender Dragon Void Barrier

**Files:**
- Create: `src/main/java/com/dmzscaling/combat/BossCombatState.java`
- Create: `src/main/java/com/dmzscaling/combat/EnderDragonController.java`
- Create: `src/main/java/com/dmzscaling/combat/WitherController.java`
- Create: `src/main/java/com/dmzscaling/combat/WardenController.java`
- Create: `src/main/java/com/dmzscaling/combat/ElderGuardianController.java`
- Create: `src/main/java/com/dmzscaling/combat/MinibossController.java`
- Create: `src/main/java/com/dmzscaling/combat/BossCombatManager.java`
- Test: `src/test/java/com/dmzscaling/DmzScalingSelfTest.java`

**Interfaces:**
- Consumes: `DmzScalingConfig` (Task 1), `SagaBenchmarks` (Task 2), `NoeaCompatBridge` (Task 2), `DamageContributionTracker` (Task 5)
- Produces:
  - `BossCombatState`: mutable per-boss instance state stored in `BossCombatManager`'s `ConcurrentHashMap<UUID, BossCombatState>`: `phase` (`1|2|3`), `barrierHp`, `barrierMaxHp`, `barrierTicksRemaining`, `staggerTicksRemaining`, `abilityCooldownTicks`, `telegraphTicksRemaining`, `pendingAbility`, `escortsSpawned`, `perchProximityTicks`, `rangedKiteStacks`.
  - `EnderDragonController`:
    - Pure-Java state-machine methods (100% unit-testable!):
      - `static double computeVoidBarrierHp(double dragonScaledMaxHp, double finalSagaEndHp)` (`Math.max(0.50 * dragonScaledMaxHp, 0.28 * finalSagaEndHp)`)
      - `record BarrierHitOutcome(float hpDamageToDragon, double damageAbsorbedByBarrier, boolean triggeredPhaseTransition, int newPhase, boolean barrierShattered)`
      - `static BarrierHitOutcome processDragonHit(BossCombatState state, float currentHp, float maxHp, float incomingDamage, double finalSagaEndHp, int maxBarrierTicks)`
    - Runtime tick: Dragon Barrage (3/5 fan `DragonFireball`s with light target lead), Void Wing Slam (20-tick perch telegraph + radial AoE), Void Barrier ground breath ring at target's actual open ground position (zero hardcoded coordinates!).
  - `BossCombatManager`:
    - `static void tickBoss(ServerLevel level, LivingEntity boss, String entityId)`
    - `static float onTrackedBossHurt(ServerLevel level, LivingEntity boss, DamageSource source, float incomingAmount, DamageContributionTracker tracker)` (routes `EnderDragonPart` hits to parent `EnderDragon`, executes Void Barrier clamping/absorption, applies stagger `1.25x` vulnerability, tracks ranged kiting)
    - `static Optional<BossCombatState> getState(UUID bossUuid)`
    - `static void remove(UUID bossUuid)` / `static void clearAll()`

- [ ] **Step 1: Write failing unit tests for Ender Dragon phase clamping (`60%` / `25%`), End-of-Saga Void Barrier HP calibration, barrier damage redirection & stagger on shatter, 12s auto-expire anti-softlock, and Wither/Warden phase thresholds**

Assertions to include:
- `computeVoidBarrierHp(180_000, 770_000)` -> `215_600` (`0.28 * 770k`, unbreakable by Buu-start player in 12s, breakable in 4–6 hits by end-of-Buu player!).
- Single giant burst hit (`150,000 dmg` on Dragon at `180,000 / 180,000 HP`): clamped cleanly to `72,000` (`108,000 HP = 60%`), `triggeredPhaseTransition == true`, `newPhase == 2`, `state.barrierHp > 0`, `state.barrierTicksRemaining == 240`.
- Next hit (`30,000 dmg`) while barrier is active: `hpDamageToDragon == 0f`, `damageAbsorbedByBarrier == 30_000`, `barrierShattered == false`.
- Hitting barrier until depleted: `barrierShattered == true`, `state.staggerTicksRemaining == 60` (`3s`), subsequent hit deals `1.25x` vulnerability.
- Ticking barrier 240 ticks without breaking drops barrier cleanly (`barrierHp == 0`, zero softlock).
- Phase III clamps identically at `25%` HP.

- [ ] **Step 2: Run build to confirm tests fail**

Run: `python build_and_test.py`
Expected: FAIL.

- [ ] **Step 3: Implement `BossCombatState`, `EnderDragonController`, `WitherController`, `WardenController`, `ElderGuardianController`, `MinibossController`, and `BossCombatManager`**

- Guard all forced movement/blinks/pulls in `WitherController`, `WardenController`, `ElderGuardianController` with `!NoeaCompatBridge.isInLockedCombat(target)` and `level.m_45786_(entity, candidateBox)` (`noCollision`) checks!
- Tag spawned escorts (Wither Skeletons, Guardians) with `"dmzscaling.combat_escort" = true` so they never grant boss TP or double-scale as mini-bosses.
- Apply knockback resistance attribute modifier (`UUID` permanent modifier) via config (`0.60` Boss, `0.35` Mini-Boss).

- [ ] **Step 4: Run build & tests**

Run: `python build_and_test.py`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/dmzscaling/combat src/test/java/com/dmzscaling/DmzScalingSelfTest.java
git commit -m "feat(combat): add terrain-safe vanilla boss/miniboss combat overhaul and Void Barrier"
```

---

### Task 7: Network Protocol, DMZ-Native HUD, Contribution Bar & Dual DMZ/Sparking Config Menu

**Files:**
- Create: `src/main/java/com/dmzscaling/network/DmzScalingNetwork.java`
- Create: `src/main/java/com/dmzscaling/network/BossNotifyS2C.java`
- Create: `src/main/java/com/dmzscaling/network/FlightSealStateS2C.java`
- Create: `src/main/java/com/dmzscaling/network/BossContributionS2C.java`
- Create: `src/main/java/com/dmzscaling/network/GameplayConfigSyncS2C.java`
- Create: `src/main/java/com/dmzscaling/network/UpdateGameplayConfigC2S.java`
- Create: `src/main/java/com/dmzscaling/client/DmzScalingClientState.java`
- Create: `src/main/java/com/dmzscaling/client/DmzHudAdapter.java`
- Create: `src/main/java/com/dmzscaling/client/BossContributionOverlay.java`
- Create: `src/main/java/com/dmzscaling/client/DmzConfigMenuBridge.java`
- Create: `src/main/java/com/dmzscaling/client/DmzScalingClientEvents.java`
- Create: `src/main/java/com/dmzscaling/mixin/ConfigMenuScreenMixin.java`
- Create: `src/main/java/com/dmzscaling/mixin/SparkingConfigPageMixin.java`
- Modify: `src/main/java/com/dmzscaling/mixin/DmzScalingMixinPlugin.java`
- Modify: `src/main/resources/dmzscaling.mixins.json`
- Modify: `build_and_test.py` (verify `ConfigMenuScreen.initializeConfigOptions` descriptor!)
- Test: `src/test/java/com/dmzscaling/DmzScalingSelfTest.java`

**Interfaces:**
- Consumes: `DmzScalingConfig`, `DmzScalingClientConfig` (Task 1), `FlightSealManager.SealType` (Task 4)
- Produces:
  - `DmzScalingNetwork`:
    - `static void register()`
    - `static void sendBossNotify(ServerPlayer player, BossNotifyS2C msg)`
    - `static void sendFlightSealState(ServerPlayer player, FlightSealStateS2C msg)`
    - `static void sendBossContribution(ServerPlayer player, BossContributionS2C msg)`
    - `static void sendGameplayConfigSync(ServerPlayer player)` (computes `canEdit = player.m_20310_(2)` — OP level >= 2 or singleplayer integrated host!)
    - `static void sendUpdateGameplayConfig(String key, String value)` (client -> server)
  - `DmzHudAdapter`: `static String formatCompactNumber(double value)` (`180K`, `1.45M`, `24.8K`), `static void handleBossNotify(BossNotifyS2C msg)`, `static void handleFlightSealState(FlightSealStateS2C msg)`
  - `DmzConfigMenuBridge`:
    - `static boolean shouldShowGameplayOptions(boolean isLocalServer, boolean serverGrantedOpEdit)`
    - `static void populateDmzConfigMenu(Object configMenuScreen)` (injects ONLY the 5 essential `INTERFACE` controls + OP-filtered 4 essential `GAMEPLAY` controls)
    - `static void populateSparkingConfigPage(Object dragonMineZPage)` (same essential options + OP filter via cached reflection on `DragonMineZPage$Category`, `toggle(...)`, `action(...)` — zero compile-time dependency on Sparking!)

- [ ] **Step 1: Write failing unit tests for compact number formatting, OP/server visibility filter (`shouldShowGameplayOptions`), packet payload validation (`UpdateGameplayConfigC2S.isAllowedKey`), and client contribution state expiry**

Assertions to include:
- `DmzHudAdapter.formatCompactNumber(180_000)` -> `"180K"`, `1_450_000` -> `"1.45M"`, `950` -> `"950"`.
- `DmzConfigMenuBridge.shouldShowGameplayOptions(true, false)` -> `true` (Singleplayer); `(false, false)` -> `false` (Multiplayer non-OP: HIDDEN!); `(false, true)` -> `true` (Multiplayer OP >= 2: SHOWN!).
- `UpdateGameplayConfigC2S.isAllowedKey("progressionMode")` -> `true`, `"unknownKey"` -> `false`.
- `DmzScalingClientState` contribution snapshot auto-expires cleanly when `nowMs - lastUpdateMs > 3000L`.

- [ ] **Step 2: Run build to confirm tests fail**

Run: `python build_and_test.py`
Expected: FAIL.

- [ ] **Step 3: Implement Network packets, Client HUD/Overlay/Menu bridge, and client-only Mixins (`ConfigMenuScreenMixin`, `SparkingConfigPageMixin`)**

- **Dedicated-Server Isolation:** All packet `handle(...)` client branches MUST dispatch through `DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ...)` so server JVMs never resolve `com.dmzscaling.client.*`!
- In `DmzScalingMixinPlugin.shouldApplyMixin`: gate `ConfigMenuScreenMixin` and `SparkingConfigPageMixin` behind `FMLEnvironment.dist == Dist.CLIENT` AND target `.class` resource present on classpath!
- In `BossContributionOverlay`: render sleek slim bar directly below active vanilla BossBar stack (reading `Minecraft.getInstance().gui.getBossOverlay()` bar count via safe cached reflection with fallback Y = `30`), styled dynamically from `HudStyle.current()`, showing damage + `%`, vertical threshold tick (Amber → Emerald `✓`), compact co-op rank `#2 • 3P`, and slim purple Void Barrier bar + seconds when `barrierMaxHp > 0`.
- In `UpdateGameplayConfigC2S`: strictly verify `sender != null && sender.m_20310_(2)` before mutating any common config key, then call `DmzScalingConfig.bakeCaches()` and re-sync `GameplayConfigSyncS2C` to all online players.
- Add `javap` check in `build_and_test.py` for `ConfigMenuScreen.initializeConfigOptions`.

- [ ] **Step 4: Run build & tests**

Run: `python build_and_test.py`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/dmzscaling/network src/main/java/com/dmzscaling/client src/main/java/com/dmzscaling/mixin/ConfigMenuScreenMixin.java src/main/java/com/dmzscaling/mixin/SparkingConfigPageMixin.java src/main/java/com/dmzscaling/mixin/DmzScalingMixinPlugin.java src/main/resources/dmzscaling.mixins.json build_and_test.py src/test/java/com/dmzscaling/DmzScalingSelfTest.java
git commit -m "feat(hud): add DMZ-native notifications, Boss Contribution Bar, and DMZ/Sparking Config Menu integration"
```

---

### Task 8: Apotheosis 2.0 (Dynamic Invader Scaling + Conditional DMZ: Sparking Pool)

**Files:**
- Create: `src/main/java/com/dmzscaling/compat/ApotheosisFilter.java`
- Create: `src/main/java/com/dmzscaling/compat/ApotheosisInvaderScaler.java`
- Modify: `src/main/java/com/dmzscaling/mixin/BossRegistryMixin.java`
- Modify: `src/main/java/com/dmzscaling/mixin/BossEventsMixin.java`
- Modify: `build_and_test.py` (generate optional `dmz_sparking/` Apotheosis boss JSONs alongside the 26 core `dmz_extra/` JSONs)
- Test: `src/test/java/com/dmzscaling/DmzScalingSelfTest.java`

**Interfaces:**
- Consumes: `DmzScalingConfig` (Task 1), `ScalingEngine` (Task 3)
- Produces:
  - `ApotheosisFilter`: extracts and expands boss/miniboss registry filtering cleanly from `DmzScalingHelpers`; prunes `dmz_sparking/*` JSON entries automatically whenever `!isDmzSparkingLoaded()` or `!isEnableExtraDmzSparkingBosses()`, guaranteeing zero missing-entity log errors when Sparking is absent!
  - `ApotheosisInvaderScaler`:
    - `static double rarityWeightFor(String rarityId)` (`common: 1.0`, `uncommon: 1.15`, `rare: 1.35`, `epic: 1.65`, `mythic: 2.10`, `ancient: 2.80`)
    - `static DmzScalingHelpers.ComputedScaling computeInvaderScaling(double currentBaseHp, DmzScalingHelpers.PlayerBasePower power, String rarityId, boolean uncappedMode)`
    - `static void scaleApotheosisInvader(ServerLevel level, LivingEntity invader, DmzScalingHelpers.PlayerBasePower power)` (applies dynamic boost without stripping Apotheosis gear/affixes and marks for modest TP reward)

- [ ] **Step 1: Write failing tests for conditional `dmz_sparking/` pruning when Sparking is unloaded vs loaded, and rarity-weighted dynamic invader scaling**

Assertions to include:
- Filtering a boss map containing `dmz_sparking/sparking_goku_black.json` with `sparkingLoaded = false` removes it cleanly; with `sparkingLoaded = true` and `enableExtraSparking = true`, keeps it.
- `ApotheosisInvaderScaler.rarityWeightFor("mythic") == 2.10`, `"ancient" == 2.80`, unknown -> `1.0`.
- `computeInvaderScaling` scales smoothly with player power × rarity weight × difficulty, never dropping below `1.0x`.

- [ ] **Step 2: Run build to confirm tests fail**

Run: `python build_and_test.py`
Expected: FAIL.

- [ ] **Step 3: Implement `ApotheosisFilter`, `ApotheosisInvaderScaler`, update `BossRegistryMixin` & `BossEventsMixin`, and add bundled conditional Sparking invader JSONs in `build_and_test.py`**

- Generate 6 iconic `dmz_sparking/` Apotheosis invader JSONs (e.g., Beerus-tier/ToP/Black/Broly/Hit/Zamasu entities verified directly against `dmzsparking-1.5.1.jar` entity registry IDs) — only loaded when `dmzsparking` is present.

- [ ] **Step 4: Run build & tests**

Run: `python build_and_test.py`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/dmzscaling/compat/ApotheosisFilter.java src/main/java/com/dmzscaling/compat/ApotheosisInvaderScaler.java src/main/java/com/dmzscaling/mixin/BossRegistryMixin.java src/main/java/com/dmzscaling/mixin/BossEventsMixin.java src/main/resources/data/apotheosis build_and_test.py src/test/java/com/dmzscaling/DmzScalingSelfTest.java
git commit -m "feat(apotheosis): add rarity-weighted dynamic invader scaling and conditional Sparking invader pool"
```

---

### Task 9: Event Orchestration (`VanillaScalingEvents` Refactor), Dedicated-Server Sync, Mid-Fight Co-op Join & `DmzScalingMod` Entrypoint

**Files:**
- Modify: `src/main/java/com/dmzscaling/DmzScalingMod.java`
- Modify: `src/main/java/com/dmzscaling/VanillaScalingEvents.java`
- Modify: `src/main/java/com/dmzscaling/DmzScalingHelpers.java` (slim down to shared pure records/facade or remove duplicate dead logic so every formula has a single source of truth)
- Test: `src/test/java/com/dmzscaling/DmzScalingSelfTest.java`

**Interfaces:**
- Consumes: All subsystems from Tasks 1–8
- Produces:
  - `DmzScalingMod`: registers `ModConfig.Type.COMMON` (`dmz_apothic_vanilla_scaling-common.toml`), `ModConfig.Type.CLIENT` (`dmz_apothic_vanilla_scaling-client.toml`), `DmzScalingNetwork.register()`, `ProfileRegistry` datapack reload listener, `DistExecutor.unsafeRunWhenOn(Dist.CLIENT, ...)` client overlay registration, and logs `v2.0.0`.
  - `VanillaScalingEvents`: thin, clean event coordinator handling:
    - `ServerStartedEvent` -> `SagaBenchmarkResolver.refreshFromQuestRegistry()`
    - `EntityJoinLevelEvent` / `EntityLeaveLevelEvent` -> scaling, Apotheosis invader scaling, domain seal boss registration, tracker cleanup
    - `LivingTickEvent` -> O(1) `TRACKED_BOSSES` loop (Wither heal, End Crystal heal, lazy combat rescale, `BossCombatManager.tickBoss`, throttled `BossContributionS2C` broadcast)
    - `PlayerTickEvent` -> `FlightSealManager.enforceTick` + state-change `FlightSealStateS2C`
    - `PlayerLoggedInEvent` / `PlayerChangedDimensionEvent` / `PlayerRespawnEvent` -> explicit `FlightSealStateS2C` + `GameplayConfigSyncS2C` sync
    - `LivingHurtEvent` (`HIGHEST`) -> Stage 1 DEF-aware damage, Ender Dragon Void Barrier hit interception & phase clamping, mid-fight form excess dampener, mid-fight co-op join HP-ratio adjustment, Cataclysm cap guard
    - `LivingDamageEvent` (`HIGH` & `LOWEST`) -> Stage 2 per-player soft cap + under-leveled danger guard, overkill-clamped `DamageContributionTracker.recordDamage`
    - `LivingDeathEvent` -> `TpRewardManager.handleScaledBossDeath`, First-Kill unlock + Flight Seal break notification, cleanup.

- [ ] **Step 1: Add integration-level orchestration checks in `DmzScalingSelfTest.java` verifying Cataclysm repeated-clamp detection and full scaling-to-contribution-to-TP pipeline**

- [ ] **Step 2: Run build to confirm new tests fail**

Run: `python build_and_test.py`
Expected: FAIL.

- [ ] **Step 3: Refactor `DmzScalingMod.java`, `VanillaScalingEvents.java`, and slim `DmzScalingHelpers.java`**

- Wire every event handler cleanly to Tasks 1–8; ensure zero client-class references leak into server code paths; verify `DmzScalingMod` startup log says `v2.0.0`.

- [ ] **Step 4: Run build & tests**

Run: `python build_and_test.py`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/dmzscaling/DmzScalingMod.java src/main/java/com/dmzscaling/VanillaScalingEvents.java src/main/java/com/dmzscaling/DmzScalingHelpers.java src/test/java/com/dmzscaling/DmzScalingSelfTest.java
git commit -m "refactor(core): wire v2.0 modular subsystems into DmzScalingMod and VanillaScalingEvents"
```

---

### Task 10: v2.0 Commands (`status`, `inspect`, `simulate`, `preset`, `seal`, `hud`, `bosses`, `rescale`, `reload`), Final Verification & Documentation

**Files:**
- Modify: `src/main/java/com/dmzscaling/commands/DmzScalingCommands.java` (move from `src/main/java/com/dmzscaling/DmzScalingCommands.java`, deleting the old file, and update registration in `DmzScalingMod`)
- Modify: `README.md`
- Modify: `src/test/java/com/dmzscaling/DmzScalingSelfTest.java`

**Interfaces:**
- Consumes: All subsystems from Tasks 1–9
- Produces: Complete `/dmzscaling` Brigadier command tree:
  - `/dmzscaling status` (live `QuestRegistry` Saga benchmarks, active addons including `Noea`, progression mode, first-kill count, dual difficulty, active form multiplier, live previews)
  - `/dmzscaling inspect` (32-block entity raycast diagnostics)
  - `/dmzscaling simulate <entityId> [dmzLevel]` (dry-run HP/DMG/TP/Saga Band preview)
  - `/dmzscaling preset <casual|balanced|hardcore|anime>` *(OP 2)*
  - `/dmzscaling seal status` | `/dmzscaling seal grant <player> <bossId|all>` *(OP 2)* | `/dmzscaling seal reset <player> <bossId|all>` *(OP 2)*
  - `/dmzscaling hud <on|off|native|minimal>` (client/player shortcut)
  - `/dmzscaling bosses`, `/dmzscaling rescale` *(OP 2)*, `/dmzscaling reload` *(OP 2)*

- [ ] **Step 1: Write failing tests for command simulation/formatting helpers (e.g., `simulateEntityPreview`, raycast/inspect status formatting)**

- [ ] **Step 2: Run build to confirm tests fail**

Run: `python build_and_test.py`
Expected: FAIL.

- [ ] **Step 3: Implement full v2.0 `DmzScalingCommands` and update `README.md` for v2.0.0**

- [ ] **Step 4: Run complete build, Mixin/JSON/Logo verification, and full unit test suite**

Run: `python build_and_test.py`
Expected: `BUILD + MIXIN/JSON VERIFICATION + SELF-TESTS: 100% GREEN!`

- [ ] **Step 5: Run `code-reviewer` (`Model="flash"`, scoped to `git diff`, `<= 300 tokens`) and fix any reported issues before final commit**

- [ ] **Step 6: Commit**

```bash
git add -A
git commit -m "feat(commands): add v2.0 commands (inspect, simulate, preset, seal, hud, reload) and docs"
```
