package de.dungeoncrawler.mission;

public record Difficulty(String id, String name, double mobHealth, double mobDamage, double rewards, int powerBonus) {
    public static final Difficulty DEFAULT = new Difficulty("normal", "<green>Normal", 1, 1, 1, 0);
}
