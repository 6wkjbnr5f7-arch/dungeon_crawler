package de.dungeoncrawler.hud;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * Zeichen aus der Resource-Pack-Schrift "dungeon:hud" (siehe tools/build_pack.py).
 * Alle Breiten sind fest (Glyphbreite + 1 Pixel Abstand).
 */
public final class Glyphs {
    public static final Key FONT = Key.key("dungeon", "hud");

    public static final int ORB_STAGES = 21;
    public static final int ORB_ADVANCE = 41;
    public static final int ICON_ADVANCE = 10;
    public static final int DIGIT_ADVANCE = 7;
    public static final int GUI_ADVANCE = 177;

    public static final char CRYSTAL = '';
    public static final char STAR = '';
    public static final int DIGITS_ORB = 0xE100;
    public static final int DIGITS_CRYSTAL = 0xE110;
    public static final int DIGITS_GOLD = 0xE120;

    /** Erstes Zeichen der Symbole im Bedrock-Pack (font/glyph_E4.png), dort ohne eigene Schrift nutzbar. */
    private static final int BEDROCK = 0xE400;
    public static final char BEDROCK_CRYSTAL = (char) (BEDROCK + 0x20);
    public static final char BEDROCK_STAR = (char) (BEDROCK + 0x21);

    private Glyphs() {}

    public static char bedrockOrb(double fraction) {
        return (char) (orb(fraction) - 0xE000 + BEDROCK);
    }

    public static char orb(double fraction) {
        int stage = (int) Math.round(Math.max(0, Math.min(1, fraction)) * (ORB_STAGES - 1));
        if (stage == 0 && fraction > 0) stage = 1; // nicht leer anzeigen, solange man lebt
        return (char) (0xE000 + stage);
    }

    /** Horizontale Verschiebung um px Pixel (negativ = nach links). */
    public static String space(int px) {
        StringBuilder sb = new StringBuilder();
        int base = px < 0 ? 0xF801 : 0xF811;
        int v = Math.abs(px);
        for (int bit = 8; bit >= 0; bit--) {
            int amount = 1 << bit;
            while (v >= amount) {
                sb.append((char) (base + bit));
                v -= amount;
            }
        }
        return sb.toString();
    }

    public static String digits(int base, long number) {
        String s = Long.toString(Math.max(0, number));
        StringBuilder sb = new StringBuilder(s.length());
        for (char c : s.toCharArray()) sb.append((char) (base + (c - '0')));
        return sb.toString();
    }

    public static int digitsWidth(long number) {
        return Long.toString(Math.max(0, number)).length() * DIGIT_ADVANCE;
    }

    public static char gui(GuiTheme theme) {
        return (char) (0xE200 + theme.ordinal());
    }

    /** Text in der HUD-Schrift, weiß und ohne Schatten (sonst wird die Grafik eingefärbt). */
    public static Component hud(String s) {
        return Component.text(s).font(FONT).color(NamedTextColor.WHITE).shadowColor(ShadowColor.none());
    }

    /** Menü-Titel mit Hintergrundbild aus dem Resource Pack. */
    public static Component guiTitle(GuiTheme theme, String title) {
        Component bg = Component.text(space(-8) + gui(theme) + space(-(GUI_ADVANCE - 8)))
                .font(FONT).color(NamedTextColor.WHITE).shadowColor(ShadowColor.none());
        return Component.text().append(bg)
                .append(Component.text(title, TextColor.color(0xF2E6C9)))
                .build();
    }

    /** Reihenfolge = Reihenfolge der GUI-Hintergründe im Pack (0xE200 ...). */
    public enum GuiTheme { SHOP, ARTIFACTS, ENCHANT, MISSIONS, GEAR, GIFTS;
        public static GuiTheme of(String s) {
            return switch (s == null ? "" : s.toLowerCase()) {
                case "artifacts" -> ARTIFACTS;
                case "enchant" -> ENCHANT;
                case "missions" -> MISSIONS;
                case "gear" -> GEAR;
                case "gifts" -> GIFTS;
                default -> SHOP;
            };
        }
    }
}
