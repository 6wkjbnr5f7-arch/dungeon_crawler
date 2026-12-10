package de.dungeoncrawler.util;

import de.dungeoncrawler.hud.HudTask;
import de.dungeoncrawler.hud.TextWidth;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;

import java.time.Duration;

/**
 * Titel, die auch bei großer GUI-Skalierung auf den Bildschirm passen. Der Haupttitel wird von Minecraft
 * vierfach vergrößert; längere Texte (z. B. "Mission gescheitert") liefen dadurch über den Rand.
 * Längere Titel erscheinen deshalb in der halb so großen Untertitel-Zeile, der bisherige Untertitel
 * rutscht in die Meldungszeile über dem HUD.
 */
public final class Titles {
    /** Höchstbreite des großen Titels in Pixeln der Standardschrift (ca. 10 Zeichen). */
    public static final int MAX_BIG_WIDTH = 64;

    private Titles() {}

    public static void show(Player p, String title, String sub, int fadeInMs, int stayMs, int fadeOutMs) {
        Title.Times times = Title.Times.times(Duration.ofMillis(fadeInMs), Duration.ofMillis(stayMs), Duration.ofMillis(fadeOutMs));
        Component t = Text.mm(title);
        boolean hasSub = sub != null && !sub.isBlank();
        if (TextWidth.of(Text.plain(t)) * boldFactor(title) <= MAX_BIG_WIDTH) {
            p.showTitle(Title.title(t, hasSub ? Text.mm(sub) : Component.empty(), times));
            return;
        }
        p.showTitle(Title.title(Component.empty(), t, times));
        if (hasSub) HudTask.notice(p, sub, fadeInMs + stayMs + fadeOutMs);
    }

    public static void show(Player p, String title, String sub) {
        show(p, title, sub, 300, 2000, 500);
    }

    private static double boldFactor(String mm) {
        return mm.contains("<b>") || mm.contains("<bold>") ? 1.17 : 1.0;
    }
}
