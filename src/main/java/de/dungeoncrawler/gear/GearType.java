package de.dungeoncrawler.gear;

public enum GearType {
    MELEE("Nahkampf"), RANGED("Fernkampf"), ARMOR("Rüstung"), ARTIFACT("Artefakt");

    public final String label;

    GearType(String label) {
        this.label = label;
    }
}
