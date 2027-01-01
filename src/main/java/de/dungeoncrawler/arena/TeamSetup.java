package de.dungeoncrawler.arena;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.data.Profile;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Zusammenstellung eines Team-Kampfs: zwei Seiten mit Spielern, NPCs und Monstern in beliebiger Mischung. */
public final class TeamSetup {
    /** Wie stark ein Monster antritt; 1 entspricht einer Mission, die zur Ausrüstung des Gastgebers passt. */
    public enum Level {
        SCHWACH("Schwach", 0.6, 0.7), NORMAL("Normal", 1, 1), STARK("Stark", 1.6, 1.3);

        public final String label;
        public final double health, damage;

        Level(String label, double health, double damage) {
            this.label = label;
            this.health = health;
            this.damage = damage;
        }

        public Level next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    /** Gewöhnliche Monster neben den Bossen und Spezialgegnern: EntityType und Name. */
    public static final Map<String, String> COMMON = new LinkedHashMap<>();

    static {
        COMMON.put("ZOMBIE", "Zombie");
        COMMON.put("HUSK", "Wüstenzombie");
        COMMON.put("SKELETON", "Skelett");
        COMMON.put("STRAY", "Eiswanderer");
        COMMON.put("SPIDER", "Spinne");
        COMMON.put("PILLAGER", "Plünderer");
        COMMON.put("VINDICATOR", "Diener");
    }

    public static final class Member {
        /** Genau eines davon ist gesetzt. */
        public final UUID player;
        public final NpcSetup npc;
        public final String monster;
        public String name;
        /** Eingeladene Spieler müssen erst zusagen, bis {@code until} (ms). */
        public boolean accepted = true;
        public long until;
        public Level level = Level.NORMAL;

        private Member(UUID player, NpcSetup npc, String monster, String name) {
            this.player = player;
            this.npc = npc;
            this.monster = monster;
            this.name = name;
        }

        public static Member player(UUID id, String name) {
            return new Member(id, null, null, name);
        }

        public static Member npc(NpcSetup setup) {
            return new Member(null, setup, null, null);
        }

        public static Member monster(DungeonCrawler plugin, String id) {
            return new Member(null, null, id, monsterName(plugin, id));
        }

        public String label() {
            return npc != null ? npc.skill.fighter : name;
        }

        public Member copy() {
            Member m = new Member(player, npc == null ? null : npc.copy(), monster, name);
            m.accepted = accepted;
            m.until = until;
            m.level = level;
            return m;
        }

        /** Beitrag zur Stärke des Teams, verglichen mit einem Spieler (= 1). */
        public double strength(DungeonCrawler plugin, Profile host) {
            if (npc != null) return Math.max(0.05, npc.challenge(plugin, host));
            if (monster == null) return 1;
            double base = COMMON.containsKey(monster) ? 0.15 : plugin.mobs().type(monster).boss ? 1.5 : 0.4;
            return base * level.health;
        }
    }

    public final UUID host;
    private final List<List<Member>> sides = List.of(new ArrayList<>(), new ArrayList<>());

    public TeamSetup(UUID host) {
        this.host = host;
    }

    public static String monsterName(DungeonCrawler plugin, String id) {
        String common = COMMON.get(id);
        return common != null ? common : plugin.mobs().type(id).name;
    }

    public static int maxSize(DungeonCrawler plugin) {
        return Math.clamp(plugin.getConfig().getInt("arena.team.max-size", 5), 1, 6);
    }

    public List<Member> side(int i) {
        return sides.get(i);
    }

    public List<Member> all() {
        List<Member> out = new ArrayList<>(sides.get(0));
        out.addAll(sides.get(1));
        return out;
    }

    /** Eintrag eines Spielers (auch eingeladen) oder null. */
    public Member member(UUID player) {
        for (Member m : all()) if (player.equals(m.player)) return m;
        return null;
    }

    public void remove(Member m) {
        for (List<Member> s : sides) s.remove(m);
    }

    /** Alle beteiligten Spieler mit Zusage, der Gastgeber auch dann, wenn er nur zusieht. */
    public List<UUID> players() {
        List<UUID> out = new ArrayList<>();
        out.add(host);
        for (Member m : all()) if (m.player != null && m.accepted && !m.player.equals(host)) out.add(m.player);
        return out;
    }

    public TeamSetup copy() {
        TeamSetup t = new TeamSetup(host);
        for (int i = 0; i < 2; i++) for (Member m : sides.get(i)) t.sides.get(i).add(m.copy());
        return t;
    }
}
