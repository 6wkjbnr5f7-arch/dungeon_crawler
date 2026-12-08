package de.dungeoncrawler.gear;

import org.bukkit.Material;

/** Eigene Verzauberungen (Stufe 1–3). Wirkung siehe CombatListener / DungeonManager / Abilities. */
public enum Ench {
    // Nahkampf
    SCHAERFE(GearType.MELEE, "Schärfe", "+%d%% Schaden", 10, Material.IRON_SWORD),
    LEBENSRAUB(GearType.MELEE, "Lebensraub", "Heilt %d%% Leben pro Kill", 4, Material.GHAST_TEAR),
    FEUERKLINGE(GearType.MELEE, "Feuerklinge", "Setzt Gegner %ds in Brand", 2, Material.BLAZE_POWDER),
    DONNERSCHLAG(GearType.MELEE, "Donnerschlag", "%d%% Chance auf Blitzschlag", 12, Material.LIGHTNING_ROD),
    FROSTBISS(GearType.MELEE, "Frostbiss", "Verlangsamt Gegner %ds", 1, Material.BLUE_ICE),
    ERSCHUETTERUNG(GearType.MELEE, "Erschütterung", "%d%% Chance auf eine Schockwelle", 10, Material.PISTON),
    HINRICHTUNG(GearType.MELEE, "Hinrichtung", "+%d%% Schaden gegen Gegner unter 30 %% Leben", 20, Material.IRON_AXE),
    // Fernkampf
    KRAFT(GearType.RANGED, "Kraft", "+%d%% Pfeilschaden", 12, Material.SPECTRAL_ARROW),
    MEHRFACHSCHUSS(GearType.RANGED, "Mehrfachschuss", "%d%% Chance auf 3 Pfeile", 20, Material.ARROW),
    DURCHBOHREN(GearType.RANGED, "Durchbohren", "Pfeile durchdringen %d Gegner", 1, Material.TIPPED_ARROW),
    FROSTPFEIL(GearType.RANGED, "Frostpfeil", "Verlangsamt Gegner %ds", 1, Material.SNOWBALL),
    SPRENGPFEIL(GearType.RANGED, "Sprengpfeil", "%d%% Chance, dass ein Pfeil explodiert", 15, Material.TNT),
    ABPRALLER(GearType.RANGED, "Abpraller", "Pfeile springen zu %d weiteren Gegnern", 1, Material.SLIME_BALL),
    // Rüstung
    VITALITAET(GearType.ARMOR, "Vitalität", "+%d%% maximales Leben", 10, Material.GOLDEN_APPLE),
    ABKLINGEN(GearType.ARMOR, "Abklingen", "-%d%% Artefakt-Abklingzeit", 8, Material.CLOCK),
    SCHNELLIGKEIT(GearType.ARMOR, "Schnelligkeit", "+%d%% Bewegungstempo", 5, Material.FEATHER),
    DORNEN(GearType.ARMOR, "Dornen", "Wirft %d%% Schaden zurück", 15, Material.CACTUS),
    LETZTES_GEFECHT(GearType.ARMOR, "Letztes Gefecht", "-%d%% Schaden unter 40 %% Leben", 10, Material.TOTEM_OF_UNDYING),
    KRISTALLMAGNET(GearType.ARMOR, "Kristallmagnet", "Zieht Kristalle aus %d Blöcken an", 3, Material.LODESTONE);

    public static final int MAX_LEVEL = 3;

    public final GearType type;
    public final String label;
    private final String effect;
    public final int perLevel;
    public final Material icon;

    Ench(GearType type, String label, String effect, int perLevel, Material icon) {
        this.type = type;
        this.label = label;
        this.effect = effect;
        this.perLevel = perLevel;
        this.icon = icon;
    }

    public String describe(int level) {
        return String.format(effect, perLevel * Math.max(1, level));
    }

    public static Ench parse(String s) {
        try {
            return valueOf(s.trim().toUpperCase());
        } catch (Exception e) {
            return null;
        }
    }
}
