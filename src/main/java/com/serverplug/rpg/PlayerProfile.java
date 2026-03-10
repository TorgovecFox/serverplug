package com.serverplug.rpg;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class PlayerProfile {
    public final UUID uuid;
    public BaseClass baseClass;
    public Specialization specialization;
    public int level = 1;
    public int xp = 0;
    public long berserkModeUntil = 0;
    public final Map<String, Long> cooldowns = new HashMap<>();

    public PlayerProfile(UUID uuid) {
        this.uuid = uuid;
    }

    public int specializationTier() {
        if (level >= 25) return 4;
        if (level >= 20) return 3;
        if (level >= 15) return 2;
        if (level >= 11) return 1;
        return 0;
    }

    public boolean hasUnlockedTier(int tier) {
        return specialization != null && specializationTier() >= tier;
    }

    public boolean onCooldown(String id) {
        return cooldowns.getOrDefault(id, 0L) > System.currentTimeMillis();
    }

    public long cooldownLeft(String id) {
        long ms = cooldowns.getOrDefault(id, 0L) - System.currentTimeMillis();
        return Math.max(ms, 0L);
    }

    public void setCooldown(String id, long millis) {
        cooldowns.put(id, System.currentTimeMillis() + millis);
    }
}
