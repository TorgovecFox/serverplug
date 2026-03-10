package com.serverplug.rpg;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ProfileManager {
    private final ServerPlugRPGPlugin plugin;
    private final File file;
    private final Map<UUID, PlayerProfile> profiles = new HashMap<>();

    public ProfileManager(ServerPlugRPGPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "players.yml");
    }

    public PlayerProfile get(UUID uuid) {
        return profiles.computeIfAbsent(uuid, PlayerProfile::new);
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
        for (String key : yml.getKeys(false)) {
            UUID uuid = UUID.fromString(key);
            PlayerProfile p = new PlayerProfile(uuid);
            String base = yml.getString(key + ".class");
            if (base != null) p.baseClass = BaseClass.fromInput(base);
            String spec = yml.getString(key + ".spec");
            if (spec != null) p.specialization = Specialization.fromInput(spec);
            p.level = yml.getInt(key + ".level", 1);
            p.xp = yml.getInt(key + ".xp", 0);
            profiles.put(uuid, p);
        }
    }

    public void save() {
        if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
        YamlConfiguration yml = new YamlConfiguration();
        profiles.forEach((uuid, p) -> {
            String k = uuid.toString();
            if (p.baseClass != null) yml.set(k + ".class", p.baseClass.key);
            if (p.specialization != null) yml.set(k + ".spec", p.specialization.key);
            yml.set(k + ".level", p.level);
            yml.set(k + ".xp", p.xp);
        });
        try {
            yml.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Не удалось сохранить players.yml: " + e.getMessage());
        }
    }

    public boolean addXp(PlayerProfile profile, int amount) {
        profile.xp += amount;
        boolean leveled = false;
        while (profile.level < 100 && profile.xp >= xpToNext(profile.level)) {
            profile.xp -= xpToNext(profile.level);
            profile.level++;
            leveled = true;
        }
        return leveled;
    }

    public int xpToNext(int level) {
        return 100 + (level - 1) * 20;
    }
}
