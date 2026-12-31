package de.dungeoncrawler.arena;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Ein laufendes Duell in der PvP-Arena. */
final class Duel {
    enum State { COUNTDOWN, FIGHTING, ENDING }

    final UUID a, b;
    /** Wohin die Spieler nach dem Kampf zurückkommen. */
    final Location backA, backB;
    final BossBar bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS);
    /** Spieler, die das Duell vorzeitig verlassen haben: sie werden am Ende nicht mehr angefasst. */
    final Set<UUID> gone = new HashSet<>();

    /** Der NPC, wenn {@code b} kein Spieler ist, sonst null. */
    NpcFighter npc;
    /** Belohnung für einen Sieg gegen den NPC, zu Beginn festgelegt. */
    ArenaManager.Reward npcReward;

    State state = State.COUNTDOWN;
    int timer;

    Duel(UUID a, Location backA, UUID b, Location backB, int countdown) {
        this.a = a;
        this.backA = backA;
        this.b = b;
        this.backB = backB;
        this.timer = countdown;
    }

    boolean has(UUID id) {
        return a.equals(id) || b.equals(id);
    }

    UUID other(UUID id) {
        return a.equals(id) ? b : a;
    }
}
