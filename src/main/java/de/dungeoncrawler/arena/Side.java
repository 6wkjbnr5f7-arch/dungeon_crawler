package de.dungeoncrawler.arena;

import org.bukkit.Color;
import org.bukkit.Material;

/** Die beiden Seiten der Arena, in den Farben der Startplätze. */
public enum Side {
    ORANGE("Team Orange", "<#ff9a3c>", Color.fromRGB(255, 154, 60), Material.ORANGE_BANNER, Material.ORANGE_STAINED_GLASS_PANE),
    TUERKIS("Team Türkis", "<#3cd0d0>", Color.fromRGB(60, 208, 208), Material.CYAN_BANNER, Material.CYAN_STAINED_GLASS_PANE);

    public final String label, color;
    public final Color dust;
    public final Material banner, pane;

    Side(String label, String color, Color dust, Material banner, Material pane) {
        this.label = label;
        this.color = color;
        this.dust = dust;
        this.banner = banner;
        this.pane = pane;
    }

    /** Name in der Farbe der Seite. */
    public String title() {
        return color + label + "</" + color.substring(1);
    }

    public static Side of(int i) {
        return values()[i];
    }
}
