package com.serverplug.rpg;

import java.util.Locale;

public enum Specialization {
    KNIGHT_STALKER(BaseClass.GUARDIAN, "рыцарь-сталкер", "Рыцарь-сталкер"),
    KNIGHT_CONQUEROR(BaseClass.GUARDIAN, "рыцарь-завоеватель", "Рыцарь-завоеватель"),

    BERSERKER(BaseClass.REAVER, "берсерк", "Берсерк"),
    EXECUTIONER(BaseClass.REAVER, "палач", "Палач"),

    DRUID(BaseClass.ACOLYTE, "друид", "Друид"),
    SAINT(BaseClass.ACOLYTE, "святой", "Святой"),

    SNIPER(BaseClass.HUNTER, "снайпер", "Снайпер"),
    RANGER(BaseClass.HUNTER, "следопыт", "Следопыт"),

    PYROMANCER(BaseClass.APPRENTICE, "пиромант", "Пиромант"),
    ICE_MAGE(BaseClass.APPRENTICE, "ледяной-маг", "Ледяной маг");

    public final BaseClass root;
    public final String key;
    public final String display;

    Specialization(BaseClass root, String key, String display) {
        this.root = root;
        this.key = key;
        this.display = display;
    }

    public static Specialization fromInput(String input) {
        String normalized = input.toLowerCase(Locale.ROOT);
        for (Specialization value : values()) {
            if (value.key.equals(normalized) || value.name().equalsIgnoreCase(normalized)) {
                return value;
            }
        }
        return null;
    }
}
