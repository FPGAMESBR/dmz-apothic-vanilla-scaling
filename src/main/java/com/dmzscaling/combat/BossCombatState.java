package com.dmzscaling.combat;

/**
 * Per-boss server-side combat state for Vanilla Boss & Mini-Boss Overhaul.
 */
public final class BossCombatState {
    private int phase = 1;
    private double barrierHp = 0.0;
    private double barrierMaxHp = 0.0;
    private int barrierTicksRemaining = 0;
    private int staggerTicksRemaining = 0;
    private int primaryCooldownTicks = 60;
    private int secondaryCooldownTicks = 120;
    private int telegraphTicksRemaining = 0;
    private String pendingAbility = "";
    private int perchProximityTicks = 0;
    private int rangedKiteStacks = 0;
    private boolean escortsSpawned = false;
    private boolean phase2Triggered = false;
    private boolean phase3Triggered = false;
    private int pendingChainCount = 0;
    private int chainDelayTicks = 0;

    public int getPhase() { return phase; }
    public void setPhase(int phase) { this.phase = phase; }

    public double getBarrierHp() { return barrierHp; }
    public double getBarrierMaxHp() { return barrierMaxHp; }
    public int getBarrierTicksRemaining() { return barrierTicksRemaining; }
    public boolean isBarrierActive() { return barrierHp > 0.0 && barrierTicksRemaining > 0; }

    public void activateBarrier(double hp, int maxTicks) {
        this.barrierHp = Math.max(0.0, hp);
        this.barrierMaxHp = this.barrierHp;
        this.barrierTicksRemaining = Math.max(1, maxTicks);
        this.staggerTicksRemaining = 0;
    }

    public double absorbBarrierDamage(double amount) {
        if (!isBarrierActive() || amount <= 0.0) {
            return 0.0;
        }
        double absorbed = Math.min(amount, barrierHp);
        barrierHp -= absorbed;
        if (barrierHp <= 0.001) {
            barrierHp = 0.0;
            barrierTicksRemaining = 0;
            staggerTicksRemaining = 60; // 3-second stagger window on shatter!
        }
        return absorbed;
    }

    public int getStaggerTicksRemaining() { return staggerTicksRemaining; }
    public boolean isStaggered() { return staggerTicksRemaining > 0; }

    public int getPrimaryCooldownTicks() { return primaryCooldownTicks; }
    public void setPrimaryCooldownTicks(int ticks) { this.primaryCooldownTicks = Math.max(0, ticks); }

    public int getSecondaryCooldownTicks() { return secondaryCooldownTicks; }
    public void setSecondaryCooldownTicks(int ticks) { this.secondaryCooldownTicks = Math.max(0, ticks); }

    public int getTelegraphTicksRemaining() { return telegraphTicksRemaining; }
    public String getPendingAbility() { return pendingAbility; }

    public void startTelegraph(String abilityName, int ticks) {
        this.pendingAbility = (abilityName != null) ? abilityName : "";
        this.telegraphTicksRemaining = Math.max(1, ticks);
    }

    public void clearTelegraph() {
        this.pendingAbility = "";
        this.telegraphTicksRemaining = 0;
    }

    public int getPerchProximityTicks() { return perchProximityTicks; }
    public void setPerchProximityTicks(int ticks) { this.perchProximityTicks = Math.max(0, ticks); }

    public int getRangedKiteStacks() { return rangedKiteStacks; }
    public void incrementRangedKiteStacks() { this.rangedKiteStacks = Math.min(10, this.rangedKiteStacks + 1); }
    public void resetRangedKiteStacks() { this.rangedKiteStacks = 0; }

    public boolean isEscortsSpawned() { return escortsSpawned; }
    public void setEscortsSpawned(boolean spawned) { this.escortsSpawned = spawned; }

    public boolean isPhase2Triggered() { return phase2Triggered; }
    public void setPhase2Triggered(boolean v) { this.phase2Triggered = v; }

    public boolean isPhase3Triggered() { return phase3Triggered; }
    public void setPhase3Triggered(boolean v) { this.phase3Triggered = v; }

    public int getPendingChainCount() { return pendingChainCount; }
    public void setPendingChainCount(int count) { this.pendingChainCount = Math.max(0, count); }

    public int getChainDelayTicks() { return chainDelayTicks; }
    public void setChainDelayTicks(int ticks) { this.chainDelayTicks = Math.max(0, ticks); }

    public void tickTimers() {
        if (barrierTicksRemaining > 0) {
            barrierTicksRemaining--;
            if (barrierTicksRemaining <= 0) {
                barrierHp = 0.0;
                barrierMaxHp = 0.0;
            }
        }
        if (staggerTicksRemaining > 0) {
            staggerTicksRemaining--;
        }
        if (primaryCooldownTicks > 0) {
            primaryCooldownTicks--;
        }
        if (secondaryCooldownTicks > 0) {
            secondaryCooldownTicks--;
        }
        if (telegraphTicksRemaining > 0) {
            telegraphTicksRemaining--;
        }
        if (chainDelayTicks > 0) {
            chainDelayTicks--;
        }
    }
}
