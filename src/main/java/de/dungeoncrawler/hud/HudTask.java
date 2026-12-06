package de.dungeoncrawler.hud;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.data.Profile;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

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

    private final DungeonCrawler plugin;

    public HudTask(DungeonCrawler plugin) {
        this.plugin = plugin;
    }

    @Override
    public void run() {
        for (UUID id : plugin.dungeon().activePlayers()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || p.isDead()) continue;
            p.sendActionBar(build(p));
        }
    }

    public Component build(Player p) {
        Profile prof = plugin.dungeon().profile(p);
        double max = plugin.dungeon().maxHealthOf(p);
        double hp = Math.max(0, p.getHealth() + p.getAbsorptionAmount());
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
        return Glyphs.hud(s.toString());
    }
}
