package com.dmzscaling.seal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Persistent Overworld SavedData tracking First-Kill unlocks per player and globally per world.
 * Powers First-Kill DMZ Ki Flight Seals, SAGA_THEN_DYNAMIC rematch unlocking, and First-Kill TP bonuses.
 */
public final class FirstKillProgressData extends SavedData {

    public static final String DATA_NAME = "dmzscaling_first_kills";
    private static final String KEY_WORLD = "worldDefeated";
    private static final String KEY_PLAYERS = "playerDefeated";
    private static final int TAG_STRING = 8;
    private static final int TAG_LIST = 9;
    private static final int TAG_COMPOUND = 10;

    private final Set<String> worldDefeated = new HashSet<>();
    private final Map<UUID, Set<String>> playerDefeated = new HashMap<>();

    public FirstKillProgressData() {
    }

    public static FirstKillProgressData get(ServerLevel anyLevel) {
        if (anyLevel == null) {
            return new FirstKillProgressData();
        }
        MinecraftServer server = anyLevel.m_7654_();
        ServerLevel overworld = (server != null && server.m_129783_() != null) ? server.m_129783_() : anyLevel;
        return overworld.m_8895_().m_164861_(FirstKillProgressData::load, FirstKillProgressData::new, DATA_NAME);
    }

    public static FirstKillProgressData load(CompoundTag tag) {
        FirstKillProgressData data = new FirstKillProgressData();
        if (tag == null) {
            return data;
        }
        if (tag.m_128425_(KEY_WORLD, TAG_LIST)) {
            ListTag list = tag.m_128437_(KEY_WORLD, TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                String id = normalizeId(list.m_128778_(i));
                if (!id.isEmpty()) {
                    data.worldDefeated.add(id);
                }
            }
        }
        if (tag.m_128425_(KEY_PLAYERS, TAG_COMPOUND)) {
            CompoundTag playersTag = tag.m_128469_(KEY_PLAYERS);
            for (String uuidStr : playersTag.m_128431_()) {
                try {
                    UUID uuid = UUID.fromString(uuidStr);
                    ListTag list = playersTag.m_128437_(uuidStr, TAG_STRING);
                    Set<String> set = new HashSet<>();
                    for (int i = 0; i < list.size(); i++) {
                        String id = normalizeId(list.m_128778_(i));
                        if (!id.isEmpty()) {
                            set.add(id);
                        }
                    }
                    if (!set.isEmpty()) {
                        data.playerDefeated.put(uuid, set);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        return data;
    }

    @Override
    public CompoundTag m_7176_(CompoundTag tag) {
        ListTag worldList = new ListTag();
        for (String id : worldDefeated) {
            worldList.add(StringTag.m_129297_(id));
        }
        tag.m_128365_(KEY_WORLD, worldList);

        CompoundTag playersTag = new CompoundTag();
        for (Map.Entry<UUID, Set<String>> entry : playerDefeated.entrySet()) {
            if (entry.getValue() == null || entry.getValue().isEmpty()) {
                continue;
            }
            ListTag list = new ListTag();
            for (String id : entry.getValue()) {
                list.add(StringTag.m_129297_(id));
            }
            playersTag.m_128365_(entry.getKey().toString(), list);
        }
        tag.m_128365_(KEY_PLAYERS, playersTag);
        return tag;
    }

    public synchronized boolean hasFirstKill(UUID playerId, String bossEntityId, String scope) {
        String id = normalizeId(bossEntityId);
        if (id.isEmpty()) {
            return true;
        }
        if ("WORLD".equalsIgnoreCase(scope)) {
            return worldDefeated.contains(id);
        }
        if (playerId == null) {
            return false;
        }
        Set<String> set = playerDefeated.get(playerId);
        return set != null && set.contains(id);
    }

    /**
     * Marks a boss as defeated for a specific player (and updates worldDefeated).
     * Returns true if this was a NEW first-kill unlock under the given scope
     * ("WORLD" -> only on the very first world defeat; "PER_PLAYER" -> first defeat for this player).
     */
    public synchronized boolean markFirstKill(UUID playerId, String bossEntityId, String scope) {
        String id = normalizeId(bossEntityId);
        if (id.isEmpty()) {
            return false;
        }
        boolean worldAdded = worldDefeated.add(id);
        boolean playerAdded = false;
        if (playerId != null) {
            playerAdded = playerDefeated.computeIfAbsent(playerId, k -> new HashSet<>()).add(id);
        }
        if (worldAdded || playerAdded) {
            m_77762_();
        }
        return "WORLD".equalsIgnoreCase(scope) ? worldAdded : playerAdded;
    }

    /**
     * Marks a boss as defeated for a specific player (PER_PLAYER scope semantics).
     * Returns true if this was a NEW first-kill unlock for this player.
     */
    public synchronized boolean markFirstKill(UUID playerId, String bossEntityId) {
        return markFirstKill(playerId, bossEntityId, "PER_PLAYER");
    }

    public synchronized void grantPlayer(UUID playerId, String bossEntityId) {
        if ("all".equalsIgnoreCase(bossEntityId)) {
            markFirstKill(playerId, "minecraft:ender_dragon");
            markFirstKill(playerId, "minecraft:wither");
            markFirstKill(playerId, "minecraft:warden");
            markFirstKill(playerId, "minecraft:elder_guardian");
            return;
        }
        markFirstKill(playerId, bossEntityId);
    }

    public synchronized boolean resetPlayer(UUID playerId, String bossEntityIdOrAll) {
        if (playerId == null || bossEntityIdOrAll == null || bossEntityIdOrAll.isBlank()) {
            return false;
        }
        Set<String> set = playerDefeated.get(playerId);
        if (set == null || set.isEmpty()) {
            return false;
        }
        boolean changed;
        if ("all".equalsIgnoreCase(bossEntityIdOrAll.trim())) {
            playerDefeated.remove(playerId);
            changed = true;
        } else {
            changed = set.remove(normalizeId(bossEntityIdOrAll));
            if (set.isEmpty()) {
                playerDefeated.remove(playerId);
            }
        }
        if (changed) {
            m_77762_();
        }
        return changed;
    }

    public synchronized boolean resetWorld(String bossEntityIdOrAll) {
        if (bossEntityIdOrAll == null || bossEntityIdOrAll.isBlank()) {
            return false;
        }
        boolean changed;
        if ("all".equalsIgnoreCase(bossEntityIdOrAll.trim())) {
            changed = !worldDefeated.isEmpty() || !playerDefeated.isEmpty();
            worldDefeated.clear();
            playerDefeated.clear();
        } else {
            String id = normalizeId(bossEntityIdOrAll);
            changed = worldDefeated.remove(id);
            for (Set<String> s : playerDefeated.values()) {
                if (s.remove(id)) {
                    changed = true;
                }
            }
        }
        if (changed) {
            m_77762_();
        }
        return changed;
    }

    public synchronized Set<String> getDefeatedByPlayer(UUID playerId) {
        if (playerId == null) {
            return Collections.emptySet();
        }
        Set<String> set = playerDefeated.get(playerId);
        return (set == null || set.isEmpty()) ? Collections.emptySet() : Set.copyOf(set);
    }

    public synchronized Set<String> getDefeatedWorld() {
        return worldDefeated.isEmpty() ? Collections.emptySet() : Set.copyOf(worldDefeated);
    }

    private static String normalizeId(String raw) {
        return (raw == null) ? "" : raw.trim().toLowerCase(Locale.ROOT);
    }
}
