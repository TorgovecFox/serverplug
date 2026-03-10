package com.serverplug.rpg;

import org.bukkit.Material;

import java.util.Locale;

public enum BaseClass {
    GUARDIAN("страж", "Страж", Material.IRON_SWORD, Material.SHIELD),
    REAVER("рубака", "Рубака", Material.IRON_AXE, null),
    ACOLYTE("послушник", "Послушник", Material.BLAZE_ROD, Material.BOOK),
    HUNTER("охотник", "Охотник", Material.BOW, null),
    APPRENTICE("подмастерье", "Подмастерье", Material.STICK, null);

    public final String key;
    public final String display;
    public final Material primary;
    public final Material offhand;

    BaseClass(String key, String display, Material primary, Material offhand) {
        this.key = key;
        this.display = display;
        this.primary = primary;
        this.offhand = offhand;
    }

    public static BaseClass fromInput(String input) {
        String normalized = input.toLowerCase(Locale.ROOT);
        for (BaseClass value : values()) {
            if (value.key.equals(normalized) || value.name().equalsIgnoreCase(normalized)) {
                return value;
            }
        }
        return null;
    }
}
