package de.dungeoncrawler.hud;

/**
 * Ungefähre Pixelbreite eines Textes in der Standardschrift von Minecraft (inklusive 1 Pixel Abstand).
 * Reicht, um Meldungen über dem HUD zu zentrieren; ein paar Pixel Abweichung fallen nicht auf.
 */
public final class TextWidth {
    private TextWidth() {}

    public static int of(String s) {
        int w = 0;
        for (int i = 0; i < s.length(); i++) w += of(s.charAt(i));
        return w;
    }

    public static int of(char c) {
        return switch (c) {
            case 'i', '!', '.', ',', ':', ';', '|', '\'', '¡' -> 2;
            case 'l', '`' -> 3;
            case 't', 'I', '[', ']', ' ' -> 4;
            case 'f', 'k', '<', '>', '"', '(', ')', '*', '{', '}' -> 5;
            case '@', '~', '❤', '★' -> 7;
            default -> 6;
        };
    }
}
