package de.dungeoncrawler.hud;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Zeichnet das HUD über die Actionbar:
 * links neben der Hotbar die große Lebenskugel (mit Zahl), rechts Stufe und Kristalle.
 *
 * Aufbau (in Pixeln, relativ zum Anfang des Textes; Gesamtbreite 272 = symmetrisch zentriert):
 *   0..40    Lebenskugel  (Bildschirm: -136 .. -96, die Hotbar beginnt bei -91)
 *   234..    rechter Block: obere Zeile Stern + Stufe, untere Zeile Kristall + Anzahl
 */
public final class HudTask extends BukkitRunnable {
    private static final int TOTAL = 272;
    private static final int RIGHT_BLOCK = 234;
    private static final int ORB_WIDTH = 40;

    /** Standard-Anzeigedauer einer Meldung über dem HUD (Millisekunden). */
    public static final long NOTICE_MS = 4000;

    private record Notice(Component text, int width, long until) {}

    private static HudTask instance;
    private final DungeonCrawler plugin;
    private final Map<UUID, Notice> notices = new HashMap<>();
    /** Spieler, deren Lebenskugel bis zum Zeitpunkt (ms) leer angezeigt wird (z. B. letzter Tod einer Mission). */
    private final Map<UUID, Long> zero = new HashMap<>();

    public HudTask(DungeonCrawler plugin) {
        this.plugin = plugin;
        instance = this;
    }

    /**
     * Zeigt eine Meldung in der Actionbar-Zeile über dem HUD. Früher wurden solche Meldungen direkt per Actionbar
     * geschickt und vom HUD (alle 2 Ticks neu) sofort überschrieben, deshalb waren sie kaum lesbar.
     * Außerhalb des Dungeons geht die Meldung als normale Actionbar raus.
     */
    public static void notice(Player p, String miniMessage) {
        notice(p, miniMessage, NOTICE_MS);
    }

    public static void notice(Player p, String miniMessage, long millis) {
        Component c = Text.mm(miniMessage);
        if (instance == null || !instance.plugin.dungeon().isActive(p)) {
            p.sendActionBar(c);
            return;
        }
        instance.notices.put(p.getUniqueId(), new Notice(c, TextWidth.of(Text.plain(c)), System.currentTimeMillis() + millis));
        p.sendActionBar(instance.build(p));
    }

    /** Lebenskugel für die angegebene Zeit leer (0) anzeigen, obwohl der Spieler technisch noch lebt. */
    public static void showZero(Player p, long millis) {
        if (instance != null) instance.zero.put(p.getUniqueId(), System.currentTimeMillis() + millis);
    }

    public static void clearZero(Player p) {
        if (instance != null) instance.zero.remove(p.getUniqueId());
    }

    @Override
    public void run() {
        notices.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
        for (UUID id : plugin.dungeon().activePlayers()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || p.isDead()) continue;
            p.sendActionBar(build(p));
        }
    }

    public Component build(Player p) {
        Profile prof = plugin.dungeon().profile(p);
        double max = plugin.dungeon().maxHealthOf(p);
        long now = System.currentTimeMillis();
        Long zeroUntil = zero.get(p.getUniqueId());
        if (zeroUntil != null && zeroUntil < now) {
            zero.remove(p.getUniqueId());
            zeroUntil = null;
        }
        double hp = zeroUntil != null ? 0 : Math.max(0, p.getHealth() + p.getAbsorptionAmount());
        long shownHp = (long) Math.ceil(hp);

        StringBuilder s = new StringBuilder();
        int cursor = 0;

        // Lebenskugel
        s.append(Glyphs.orb(hp / max));
        cursor += Glyphs.ORB_ADVANCE;

        // Zahl mittig in der Kugel
        int numW = Glyphs.digitsWidth(shownHp) - 1;
        int numStart = (ORB_WIDTH - numW) / 2;
        s.append(Glyphs.space(numStart - cursor));
        s.append(Glyphs.digits(Glyphs.DIGITS_ORB, shownHp));
        cursor = numStart + Glyphs.digitsWidth(shownHp);

        // rechter Block – obere Zeile: Stufe
        s.append(Glyphs.space(RIGHT_BLOCK - cursor));
        cursor = RIGHT_BLOCK;
        s.append(Glyphs.STAR).append(Glyphs.space(1)).append(Glyphs.digits(Glyphs.DIGITS_GOLD, prof.level));
        int w1 = Glyphs.ICON_ADVANCE + 1 + Glyphs.digitsWidth(prof.level);
        s.append(Glyphs.space(-w1));

        // untere Zeile: Kristalle
        s.append(Glyphs.CRYSTAL).append(Glyphs.space(1)).append(Glyphs.digits(Glyphs.DIGITS_CRYSTAL, prof.crystals));
        cursor += Glyphs.ICON_ADVANCE + 1 + Glyphs.digitsWidth(prof.crystals);

        // auffüllen bis zur festen Gesamtbreite, damit die Zentrierung stimmt
        s.append(Glyphs.space(TOTAL - cursor));

        Notice n = notices.get(p.getUniqueId());
        if (n != null && n.until < now) {
            notices.remove(p.getUniqueId());
            n = null;
        }
        if (n == null) return Glyphs.hud(s.toString());
        // Meldung mittig über dem HUD: Gesamtbreite bleibt TOTAL, damit die HUD-Grafik nicht verrutscht.
        int before = TOTAL / 2 - n.width / 2;
        int after = -before - n.width;
        return Component.text()
                .append(Glyphs.hud(Glyphs.space(before)))
                .append(n.text)
                .append(Glyphs.hud(Glyphs.space(after) + s))
                .build();
    }
}
