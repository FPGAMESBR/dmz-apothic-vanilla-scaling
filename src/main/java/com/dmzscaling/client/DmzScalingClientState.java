package com.dmzscaling.client;

import com.dmzscaling.config.DmzScalingConfig;
import com.dmzscaling.network.BossContributionS2C;
import com.dmzscaling.network.GameplayConfigSyncS2C;
import com.dmzscaling.seal.FlightSealManager;

/**
 * Pure client-side synced state cache (safe to read/test standalone without loading MC rendering classes).
 */
public final class DmzScalingClientState {

    public static final long CONTRIBUTION_EXPIRY_MS = 3000L;

    private static volatile FlightSealManager.SealType activeSealType = FlightSealManager.SealType.NONE;
    private static volatile String activeSealBossName = "";
    private static volatile String activeSealDimension = "";

    private static volatile BossContributionS2C lastContribution = null;
    private static volatile long lastContributionUpdateMs = 0L;

    private static volatile boolean serverCanEditGameplay = false;
    private static volatile String syncedProgressionMode = "SAGA_FIXED";
    private static volatile boolean syncedFlightSealEnabled = true;
    private static volatile boolean syncedCombatOverhaulEnabled = true;
    private static volatile boolean syncedTpRewardsEnabled = true;

    private DmzScalingClientState() {
    }

    public static void updateFlightSeal(FlightSealManager.SealType type, String bossName, String dimensionId) {
        activeSealType = (type != null) ? type : FlightSealManager.SealType.NONE;
        activeSealBossName = (bossName != null) ? bossName : "";
        activeSealDimension = (dimensionId != null) ? dimensionId : "";
    }

    public static FlightSealManager.SealType getActiveSealType() { return activeSealType; }
    public static String getActiveSealBossName() { return activeSealBossName; }
    public static String getActiveSealDimension() { return activeSealDimension; }
    public static boolean isSealActive() { return activeSealType != FlightSealManager.SealType.NONE; }

    public static void updateContribution(BossContributionS2C snapshot) {
        updateContribution(snapshot, System.currentTimeMillis());
    }

    public static void updateContribution(BossContributionS2C snapshot, long nowMs) {
        lastContribution = snapshot;
        lastContributionUpdateMs = (snapshot != null) ? nowMs : 0L;
    }

    public static BossContributionS2C getActiveContribution() {
        return getActiveContribution(System.currentTimeMillis());
    }

    public static BossContributionS2C getActiveContribution(long nowMs) {
        BossContributionS2C snap = lastContribution;
        if (snap == null) {
            return null;
        }
        if ((nowMs - lastContributionUpdateMs) > CONTRIBUTION_EXPIRY_MS) {
            return null;
        }
        return snap;
    }

    public static void updateGameplaySync(GameplayConfigSyncS2C msg) {
        if (msg == null) return;
        serverCanEditGameplay = msg.canEditGameplay();
        syncedProgressionMode = DmzScalingConfig.normalizeProgressionMode(msg.progressionMode());
        syncedFlightSealEnabled = msg.flightSealEnabled();
        syncedCombatOverhaulEnabled = msg.combatOverhaulEnabled();
        syncedTpRewardsEnabled = msg.tpRewardsEnabled();
    }

    public static boolean isServerCanEditGameplay() { return serverCanEditGameplay; }
    public static String getSyncedProgressionMode() { return syncedProgressionMode; }
    public static boolean isSyncedFlightSealEnabled() { return syncedFlightSealEnabled; }
    public static boolean isSyncedCombatOverhaulEnabled() { return syncedCombatOverhaulEnabled; }
    public static boolean isSyncedTpRewardsEnabled() { return syncedTpRewardsEnabled; }

    public static void setLocalSyncedGameplay(String key, String value) {
        switch (key) {
            case "progressionMode" -> syncedProgressionMode = DmzScalingConfig.normalizeProgressionMode(value);
            case "flightSeal" -> syncedFlightSealEnabled = Boolean.parseBoolean(value);
            case "combatOverhaul" -> syncedCombatOverhaulEnabled = Boolean.parseBoolean(value);
            case "tpRewards" -> syncedTpRewardsEnabled = Boolean.parseBoolean(value);
            default -> { }
        }
    }

    public static void clearAll() {
        activeSealType = FlightSealManager.SealType.NONE;
        activeSealBossName = "";
        activeSealDimension = "";
        lastContribution = null;
        lastContributionUpdateMs = 0L;
        serverCanEditGameplay = false;
    }
}
