package de.dungeoncrawler.arena;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Ein laufender Kampf in der PvP-Arena: zwei Seiten mit je einem oder mehreren Spielern, NPCs und Monstern. */
final class Duel {
    enum State { COUNTDOWN, FIGHTING, ENDING }

    /** Ein Teilnehmer. Seite 0 oder 1, -1 = schaut nur zu. */
    static final class Fighter {
        final UUID id;
        final String name;
        final int side;
        /** Wie viel der Kämpfer zur Stärke seines Teams beiträgt (Spieler = 1). */
        final double strength;
        /** Wohin ein Spieler nach dem Kampf zurückkommt. */
        final Location back;
        /** Figur eines NPCs oder Monsters, bei Spielern null. */
        final LivingEntity body;
        final NpcFighter npc;
        /** Besiegt: kämpft nicht mehr mit, gehört aber weiter zum Team. */
        boolean out;
        /** Spieler hat die Arena vorzeitig verlassen und wird am Ende nicht mehr angefasst. */
        boolean gone;

        private Fighter(UUID id, String name, int side, double strength, Location back, LivingEntity body, NpcFighter npc) {
            this.id = id;
            this.name = name;
            this.side = side;
            this.strength = strength;
            this.back = back;
            this.body = body;
            this.npc = npc;
            this.out = side < 0;
        }

        static Fighter player(Player p, int side, Location back) {
            return new Fighter(p.getUniqueId(), p.getName(), side, 1, back, null, null);
        }

        static Fighter npc(NpcFighter npc, int side, double strength) {
            return new Fighter(npc.body().getUniqueId(), npc.name(), side, strength, null, npc.body(), npc);
        }

        static Fighter monster(LivingEntity body, String name, int side, double strength) {
            return new Fighter(body.getUniqueId(), name, side, strength, null, body, null);
        }

        boolean isPlayer() {
            return body == null;
        }

        boolean isMonster() {
            return body != null && npc == null;
        }

        LivingEntity entity() {
            return body != null ? body : Bukkit.getPlayer(id);
        }
    }

    /** Team-Kampf; sonst ein Duell eins gegen eins. */
    final boolean team;
    final Map<UUID, Fighter> fighters = new LinkedHashMap<>();
    /** Beschwörungen der Monster und ihre Seite. */
    final Map<UUID, Integer> summoned = new HashMap<>();
    /** Lebende Beschwörungen auf dem Kampfplatz, regelmäßig neu gesucht. */
    List<LivingEntity> summons = List.of();
    /** Gegner, deren Schutz zuletzt einen Treffer abgewehrt hat: bis zu diesem Takt sind andere Ziele lohnender. */
    final Map<UUID, Integer> shielded = new HashMap<>();
    /** Belohnung bei einem Sieg, zu Beginn festgelegt. */
    final Map<UUID, ArenaManager.Reward> rewards = new HashMap<>();
    final BossBar bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS);

    State state = State.COUNTDOWN;
    /** Sekunden bis zum nächsten Abschnitt; Ticks seit Beginn. */
    int timer, ticks;

    Duel(boolean team, int countdown) {
        this.team = team;
        this.timer = countdown;
    }

    void add(Fighter f) {
        fighters.put(f.id, f);
    }

    Fighter get(UUID id) {
        return fighters.get(id);
    }

    List<Fighter> side(int side) {
        List<Fighter> out = new ArrayList<>();
        for (Fighter f : fighters.values()) if (f.side == side) out.add(f);
        return out;
    }

    List<Fighter> standing(int side) {
        List<Fighter> out = side(side);
        out.removeIf(f -> f.out);
        return out;
    }
}
