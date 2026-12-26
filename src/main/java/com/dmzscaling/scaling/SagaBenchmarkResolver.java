package com.dmzscaling.scaling;

import com.dmzscaling.DmzScalingHelpers;
import com.dmzscaling.DmzScalingMod;
import com.dmzscaling.config.DmzScalingConfig;
import com.dragonminez.common.quest.Quest;
import com.dragonminez.common.quest.QuestObjective;
import com.dragonminez.common.quest.QuestRegistry;
import com.dragonminez.common.quest.Saga;
import com.dragonminez.common.quest.objectives.KillObjective;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Resolves live DragonMine Z Saga benchmarks directly from QuestRegistry so Pure DMZ,
 * DMZ: OVERHAUL (dmzrevamp), DMZ: Sparking, DMZ: Ultra, and custom modpacks automatically
 * calibrate fixed boss tiers without stale hardcoded tables.
 */
public final class SagaBenchmarkResolver {

    public record CombatQuestSample(double maxObjectiveHp, double maxObjectiveDamage) {
    }

    public record SagaSnapshot(String id, String previousSagaId, List<CombatQuestSample> combatQuests) {
    }

    private static final AtomicBoolean WARNED_REGISTRY_ERROR = new AtomicBoolean(false);
    private static volatile SagaBenchmarks cachedBenchmarks = null;

    private SagaBenchmarkResolver() {
    }

    public static SagaBenchmarks current() {
        SagaBenchmarks b = cachedBenchmarks;
        if (b == null) {
            refreshFromQuestRegistry();
            b = cachedBenchmarks;
        }
        return (b != null) ? b : SagaBenchmarks.defaultFallback(DmzScalingHelpers.isDmzRevampLoaded());
    }

    public static void refreshFromQuestRegistry() {
        boolean revamp = DmzScalingHelpers.isDmzRevampLoaded();
        try {
            Map<String, Saga> allSagas = QuestRegistry.getAllSagas();
            if (allSagas == null || allSagas.isEmpty()) {
                cachedBenchmarks = SagaBenchmarks.defaultFallback(revamp);
                return;
            }
            List<SagaSnapshot> snapshots = new ArrayList<>(allSagas.size());
            for (Saga saga : allSagas.values()) {
                if (saga == null || saga.getId() == null || saga.getId().isBlank()) {
                    continue;
                }
                String prevId = (saga.getRequirements() != null && saga.getRequirements().previousSagaId() != null)
                        ? saga.getRequirements().previousSagaId()
                        : "";
                List<CombatQuestSample> combatSamples = new ArrayList<>();
                List<Quest> quests = saga.getQuests();
                if (quests != null) {
                    for (Quest q : quests) {
                        if (q == null || q.getObjectives() == null) {
                            continue;
                        }
                        double maxHp = 0.0;
                        double maxDmg = 0.0;
                        for (QuestObjective obj : q.getObjectives()) {
                            if (obj instanceof KillObjective kill) {
                                double hp = kill.getHealth();
                                double dmg = Math.max(kill.getMeleeDamage(), kill.getKiDamage());
                                if (Double.isFinite(hp) && hp > maxHp) {
                                    maxHp = hp;
                                }
                                if (Double.isFinite(dmg) && dmg > maxDmg) {
                                    maxDmg = dmg;
                                }
                            }
                        }
                        if (maxHp > 0.0) {
                            combatSamples.add(new CombatQuestSample(maxHp, Math.max(1.0, maxDmg)));
                        }
                    }
                }
                snapshots.add(new SagaSnapshot(saga.getId(), prevId, Collections.unmodifiableList(combatSamples)));
            }
            cachedBenchmarks = resolveFromSnapshots(
                    snapshots,
                    DmzScalingConfig.getSagaAnchorScope(),
                    DmzScalingConfig.getExcludedBenchmarkSagasSet(),
                    DmzScalingConfig.getCustomFinalSagaId(),
                    DmzScalingConfig.getCustomPenultimateSagaId(),
                    revamp
            );
            DmzScalingMod.LOGGER.info(
                    "[DMZ Scaling] Resolved {} Saga benchmarks (scope={}, final={} [start={} HP, end={} HP], penultimate={} [start={} HP]).",
                    cachedBenchmarks.resolvedFromLiveRegistry() ? "LIVE" : "FALLBACK",
                    DmzScalingConfig.getSagaAnchorScope(),
                    cachedBenchmarks.finalSagaId(),
                    Math.round(cachedBenchmarks.finalStartHp()),
                    Math.round(cachedBenchmarks.finalEndHp()),
                    cachedBenchmarks.penultimateSagaId(),
                    Math.round(cachedBenchmarks.penultimateStartHp())
            );
        } catch (Throwable t) {
            if (WARNED_REGISTRY_ERROR.compareAndSet(false, true)) {
                DmzScalingMod.LOGGER.warn("[DMZ Scaling] Failed to read live DMZ QuestRegistry sagas, using fallback benchmarks: {}", t.toString());
            }
            cachedBenchmarks = SagaBenchmarks.defaultFallback(revamp);
        }
    }

    /**
     * Pure-Java resolver tested standalone without booting Minecraft.
     * Defensively handles cycles, missing previousSaga pointers, talk-only sagas, and sparring outliers.
     */
    public static SagaBenchmarks resolveFromSnapshots(
            List<SagaSnapshot> snapshots,
            String anchorScopeRaw,
            Set<String> excludedSagasRaw,
            String customFinalIdRaw,
            String customPenultimateIdRaw,
            boolean revampLoaded
    ) {
        if (snapshots == null || snapshots.isEmpty()) {
            return SagaBenchmarks.defaultFallback(revampLoaded);
        }
        String scope = DmzScalingConfig.normalizeSagaAnchorScope(anchorScopeRaw);
        Set<String> excluded = new HashSet<>();
        if (excludedSagasRaw != null) {
            for (String s : excludedSagasRaw) {
                if (s != null && !s.isBlank()) {
                    excluded.add(s.trim().toLowerCase(Locale.ROOT));
                }
            }
        }

        Map<String, SagaSnapshot> byId = new LinkedHashMap<>();
        for (SagaSnapshot snap : snapshots) {
            if (snap == null || snap.id() == null || snap.id().isBlank()) {
                continue;
            }
            String key = snap.id().trim().toLowerCase(Locale.ROOT);
            if (!excluded.contains(key)) {
                byId.put(key, snap);
            }
        }
        if (byId.isEmpty()) {
            return SagaBenchmarks.defaultFallback(revampLoaded);
        }

        // Compute longest cycle-safe progression chain using DFS depth
        Map<String, List<SagaSnapshot>> chainCache = new HashMap<>();
        List<SagaSnapshot> mainChain = Collections.emptyList();
        for (String id : byId.keySet()) {
            List<SagaSnapshot> cand = buildChainTo(id, byId, new HashSet<>(), chainCache);
            if (cand.size() > mainChain.size()) {
                mainChain = cand;
            }
        }

        // Filter to sagas that actually have valid combat quests
        List<SagaSnapshot> combatChain = new ArrayList<>();
        for (SagaSnapshot s : mainChain) {
            if (s.combatQuests() != null && !s.combatQuests().isEmpty()) {
                combatChain.add(s);
            }
        }
        if (combatChain.isEmpty()) {
            // Fallback scan of all non-excluded sagas with combat quests
            for (SagaSnapshot s : byId.values()) {
                if (s.combatQuests() != null && !s.combatQuests().isEmpty()) {
                    combatChain.add(s);
                }
            }
        }
        if (combatChain.isEmpty()) {
            return SagaBenchmarks.defaultFallback(revampLoaded);
        }

        SagaSnapshot finalSaga = null;
        SagaSnapshot penSaga = null;

        if ("CUSTOM_SAGAS".equals(scope)) {
            String fKey = normalizeKey(customFinalIdRaw);
            String pKey = normalizeKey(customPenultimateIdRaw);
            finalSaga = findCombatSaga(byId, fKey);
            penSaga = findCombatSaga(byId, pKey);
        } else if ("CORE_DMZ_CHAIN".equals(scope)) {
            finalSaga = findCombatSaga(byId, "buu_saga");
            penSaga = findCombatSaga(byId, "android_saga");
            if (finalSaga == null) {
                finalSaga = combatChain.get(combatChain.size() - 1);
            }
            if (penSaga == null) {
                penSaga = resolvePreviousCombatSaga(finalSaga, byId, combatChain);
            }
        } else { // FULL_INSTALLED_CHAIN
            finalSaga = combatChain.get(combatChain.size() - 1);
            penSaga = resolvePreviousCombatSaga(finalSaga, byId, combatChain);
        }

        if (finalSaga == null) {
            finalSaga = combatChain.get(combatChain.size() - 1);
        }
        if (penSaga == null) {
            penSaga = resolvePreviousCombatSaga(finalSaga, byId, combatChain);
        }

        CombatQuestSample finStart = extractOpeningBenchmark(finalSaga);
        CombatQuestSample finEnd = extractClosingBenchmark(finalSaga);
        CombatQuestSample penStart = (penSaga != null) ? extractOpeningBenchmark(penSaga) : new CombatQuestSample(finStart.maxObjectiveHp() * 0.33, finStart.maxObjectiveDamage() * 0.33);

        double finStartHp = Math.max(1000.0, finStart.maxObjectiveHp());
        double finStartDmg = Math.max(20.0, finStart.maxObjectiveDamage());
        double finEndHp = Math.max(finStartHp, finEnd.maxObjectiveHp());
        double penStartHp = Math.max(500.0, penStart.maxObjectiveHp());
        double penStartDmg = Math.max(10.0, penStart.maxObjectiveDamage());

        // Mid and Early bands derived cleanly from actual chain or ratios of penultimate start
        SagaSnapshot friezaSaga = findCombatSaga(byId, "frieza_saga");
        SagaSnapshot saiyanSaga = findCombatSaga(byId, "saiyan_saga");

        double midHp = (friezaSaga != null)
                ? Math.max(penStartHp * 0.25, extractOpeningBenchmark(friezaSaga).maxObjectiveHp())
                : penStartHp * 0.25;
        double midDmg = (friezaSaga != null)
                ? Math.max(penStartDmg * 0.25, extractOpeningBenchmark(friezaSaga).maxObjectiveDamage())
                : penStartDmg * 0.25;

        double earlyHp = (saiyanSaga != null)
                ? Math.max(penStartHp * 0.08, extractClosingBenchmark(saiyanSaga).maxObjectiveHp())
                : penStartHp * 0.08;
        double earlyDmg = (saiyanSaga != null)
                ? Math.max(penStartDmg * 0.08, extractClosingBenchmark(saiyanSaga).maxObjectiveDamage())
                : penStartDmg * 0.08;

        double penMidHp = Math.sqrt(penStartHp * finStartHp);
        double penMidDmg = Math.sqrt(penStartDmg * finStartDmg);

        return new SagaBenchmarks(
                finalSaga.id(),
                (penSaga != null) ? penSaga.id() : "none",
                earlyHp, earlyDmg,
                midHp, midDmg,
                penStartHp, penStartDmg,
                penMidHp, penMidDmg,
                finStartHp, finStartDmg,
                finEndHp,
                true
        );
    }

    private static List<SagaSnapshot> buildChainTo(
            String id,
            Map<String, SagaSnapshot> byId,
            Set<String> visiting,
            Map<String, List<SagaSnapshot>> cache
    ) {
        if (cache.containsKey(id)) {
            return cache.get(id);
        }
        SagaSnapshot snap = byId.get(id);
        if (snap == null || !visiting.add(id)) {
            return Collections.emptyList();
        }
        List<SagaSnapshot> result = new ArrayList<>();
        String prev = normalizeKey(snap.previousSagaId());
        if (!prev.isEmpty() && byId.containsKey(prev) && !visiting.contains(prev)) {
            result.addAll(buildChainTo(prev, byId, visiting, cache));
        }
        result.add(snap);
        visiting.remove(id);
        List<SagaSnapshot> immutable = Collections.unmodifiableList(result);
        cache.put(id, immutable);
        return immutable;
    }

    private static SagaSnapshot findCombatSaga(Map<String, SagaSnapshot> byId, String key) {
        if (key == null || key.isEmpty()) {
            return null;
        }
        SagaSnapshot snap = byId.get(key);
        if (snap != null && snap.combatQuests() != null && !snap.combatQuests().isEmpty()) {
            return snap;
        }
        return null;
    }

    private static SagaSnapshot resolvePreviousCombatSaga(
            SagaSnapshot target,
            Map<String, SagaSnapshot> byId,
            List<SagaSnapshot> combatChain
    ) {
        if (target != null) {
            Set<String> seen = new HashSet<>();
            String cur = normalizeKey(target.previousSagaId());
            while (!cur.isEmpty() && seen.add(cur)) {
                SagaSnapshot cand = byId.get(cur);
                if (cand == null) {
                    break;
                }
                if (cand.combatQuests() != null && !cand.combatQuests().isEmpty()) {
                    return cand;
                }
                cur = normalizeKey(cand.previousSagaId());
            }
        }
        if (combatChain.size() >= 2) {
            return combatChain.get(combatChain.size() - 2);
        }
        return combatChain.get(0);
    }

    private static CombatQuestSample extractOpeningBenchmark(SagaSnapshot saga) {
        List<CombatQuestSample> quests = saga.combatQuests();
        int limit = (quests.size() >= 4) ? 2 : 1;
        double maxHp = 0.0;
        double maxDmg = 0.0;
        for (int i = 0; i < limit; i++) {
            CombatQuestSample s = quests.get(i);
            if (s.maxObjectiveHp() > maxHp) {
                maxHp = s.maxObjectiveHp();
                maxDmg = s.maxObjectiveDamage();
            }
        }
        return new CombatQuestSample(Math.max(1.0, maxHp), Math.max(1.0, maxDmg));
    }

    private static CombatQuestSample extractClosingBenchmark(SagaSnapshot saga) {
        List<CombatQuestSample> quests = saga.combatQuests();
        int start = (quests.size() >= 4) ? quests.size() - 2 : quests.size() - 1;
        double maxHp = 0.0;
        double maxDmg = 0.0;
        for (int i = start; i < quests.size(); i++) {
            CombatQuestSample s = quests.get(i);
            if (s.maxObjectiveHp() > maxHp) {
                maxHp = s.maxObjectiveHp();
                maxDmg = s.maxObjectiveDamage();
            }
        }
        return new CombatQuestSample(Math.max(1.0, maxHp), Math.max(1.0, maxDmg));
    }

    private static String normalizeKey(String raw) {
        return (raw == null) ? "" : raw.trim().toLowerCase(Locale.ROOT);
    }
}
