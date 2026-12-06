package de.dungeoncrawler.gear;

public enum Rarity {
    COMMON("Gewöhnlich", "<white>", 1.0, 2, 0.60),
    RARE("Selten", "<#4fc3ff>", 1.8, 3, 0.30),
    UNIQUE("Einzigartig", "<#ff9a3c>", 3.0, 3, 0.10);

    public final String label;
    public final String color;
    public final double priceFactor;
    public final int enchantSlots;
    /** Gewicht bei zufälligen Ziehungen (Shop, Glückskiste, Belohnung). */
    public final double weight;

    Rarity(String label, String color, double priceFactor, int enchantSlots, double weight) {
        this.label = label;
        this.color = color;
        this.priceFactor = priceFactor;
        this.enchantSlots = enchantSlots;
        this.weight = weight;
    }
}
