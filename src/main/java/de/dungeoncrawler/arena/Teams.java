package de.dungeoncrawler.arena;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.arena.TeamSetup.Member;
import de.dungeoncrawler.bedrock.Bedrock;
import de.dungeoncrawler.gui.TeamMenu;
import de.dungeoncrawler.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Zusammenstellen der Team-Kämpfe: wer Gastgeber ist, Einladungen, Zusagen und der Start. */
public final class Teams {
    private static final int INVITE_SECONDS = 60;

    private final DungeonCrawler plugin;
    private final ArenaManager arena;
    /** Gastgeber -> Aufstellung. Bleibt nach dem Kampf für eine Revanche bestehen, bis er den Dungeon verlässt. */
    private final Map<UUID, TeamSetup> setups = new HashMap<>();

    Teams(DungeonCrawler plugin, ArenaManager arena) {
        this.plugin = plugin;
        this.arena = arena;
    }

    public boolean enabled() {
        return arena.enabled() && plugin.getConfig().getBoolean("arena.team.enabled", true);
    }

    /** Aufstellung, zu der ein Spieler gehört: zuerst eine, der er zugesagt hat, sonst seine eigene (neu angelegt, wenn es keine gibt). */
    public TeamSetup of(Player p) {
        TeamSetup joined = joined(p);
        if (joined != null) return joined;
        return setups.computeIfAbsent(p.getUniqueId(), id -> {
            TeamSetup t = new TeamSetup(id);
            t.side(0).add(Member.player(id, p.getName()));
            return t;
        });
    }

    private TeamSetup joined(Player p) {
        for (TeamSetup t : setups.values()) {
            Member m = t.member(p.getUniqueId());
            if (m != null && m.accepted && !t.host.equals(p.getUniqueId())) return t;
        }
        return null;
    }

    private TeamSetup invited(Player p) {
        for (TeamSetup t : setups.values()) {
            expire(t);
            Member m = t.member(p.getUniqueId());
            if (m != null && !m.accepted) return t;
        }
        return null;
    }

    /** Abgelaufene Einladungen entfernen. */
    public void expire(TeamSetup t) {
        long now = System.currentTimeMillis();
        for (Member m : t.all()) if (!m.accepted && m.until < now) t.remove(m);
    }

    /** Leert die eigene Aufstellung bis auf den Gastgeber. */
    public void reset(Player host) {
        TeamSetup t = setups.remove(host.getUniqueId());
        if (t != null) tellMembers(t, "<gray>" + host.getName() + " hat die Teams aufgelöst.");
    }

    // ------------------------------------------------------------ Einladungen

    public void invite(Player host, TeamSetup t, int side, Player to) {
        if (t.member(to.getUniqueId()) != null || t.side(side).size() >= TeamSetup.maxSize(plugin)) return;
        if (joined(to) != null || invited(to) != null) {
            Text.send(host, "<red>" + to.getName() + " gehört gerade schon zu einem anderen Team.");
            return;
        }
        Member m = Member.player(to.getUniqueId(), to.getName());
        m.accepted = false;
        m.until = System.currentTimeMillis() + INVITE_SECONDS * 1000L;
        t.side(side).add(m);
        Side s = Side.of(side);
        Text.send(host, "Einladung an <gold>" + to.getName() + "</gold> geschickt, " + INVITE_SECONDS + " Sekunden Zeit zum Annehmen.");
        Text.send(to, "<gold>" + host.getName() + "</gold> lädt dich zum Team-Kampf in der Arena ein: " + s.title() + ".");
        to.playSound(to.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, 1.4f);
        if (Bedrock.isBedrock(to)) { // Chat-Links lassen sich dort nicht anklicken
            to.sendMessage(Text.mm("  <green>/dc arena team annehmen</green> <gray>oder</gray> <red>/dc arena team ablehnen</red>"));
            Bedrock.ask(to, "Team-Kampf", host.getName() + " lädt dich in " + s.label + " ein. Wer verliert, verliert nichts.",
                    "Annehmen", "Ablehnen", yes -> {
                        if (yes) accept(to);
                        else decline(to);
                    });
            return;
        }
        to.sendMessage(Text.mm("  <click:run_command:'/dc arena team annehmen'><hover:show_text:'<green>Dem Team beitreten'>"
                + "<green><bold>[Annehmen]</bold></green></hover></click>   "
                + "<click:run_command:'/dc arena team ablehnen'><hover:show_text:'<red>Einladung ablehnen'>"
                + "<red><bold>[Ablehnen]</bold></red></hover></click>"));
    }

    public void accept(Player p) {
        TeamSetup t = invited(p);
        if (t == null) {
            Text.send(p, "<gray>Du hast keine offene Team-Einladung.");
            return;
        }
        t.member(p.getUniqueId()).accepted = true;
        Text.send(p, "Du bist dabei. <gray>Der Gastgeber startet den Kampf. Ansehen oder verlassen: /dc arena team");
        tellHost(t, "<gold>" + p.getName() + "</gold> ist deinem Team-Kampf beigetreten.");
        refresh(t);
    }

    public void decline(Player p) {
        TeamSetup t = invited(p);
        if (t == null) {
            Text.send(p, "<gray>Du hast keine offene Team-Einladung.");
            return;
        }
        t.remove(t.member(p.getUniqueId()));
        Text.send(p, "Einladung abgelehnt.");
        tellHost(t, "<gray>" + p.getName() + " hat die Einladung abgelehnt.");
        refresh(t);
    }

    /** Zugesagten Kampf wieder verlassen. */
    public void leave(Player p) {
        TeamSetup t = joined(p);
        if (t == null) {
            Text.send(p, "<gray>Du bist gerade in keinem fremden Team.");
            return;
        }
        arena.cancelTeams(t.host, "<gray>" + p.getName() + " hat das Team verlassen.");
        t.remove(t.member(p.getUniqueId()));
        Text.send(p, "Du hast das Team verlassen.");
        tellHost(t, "<gray>" + p.getName() + " hat dein Team verlassen.");
        refresh(t);
    }

    /** Gastgeber nimmt jemanden aus der Aufstellung. */
    public void kick(TeamSetup t, Member m) {
        t.remove(m);
        Player p = m.player == null || m.player.equals(t.host) ? null : Bukkit.getPlayer(m.player);
        if (p != null) Text.send(p, "<gray>Du bist nicht mehr im Team-Kampf.");
    }

    // ------------------------------------------------------------ Start

    /** @return Grund, warum der Kampf noch nicht starten kann, sonst null. */
    public String missing(TeamSetup t) {
        expire(t);
        for (int i = 0; i < 2; i++) if (t.side(i).isEmpty()) return Side.of(i).label + " ist noch leer.";
        for (Member m : t.all()) {
            if (m.npc != null && !arena.npcsEnabled()) return "NPC-Gegner sind auf diesem Server abgeschaltet.";
            if (!m.accepted) return m.name + " hat noch nicht zugesagt.";
        }
        for (UUID id : t.players()) {
            Player p = Bukkit.getPlayer(id);
            String why = p == null ? "nicht da" : arena.paired(p) ? "schon für einen Kampf eingeplant" : arena.blocker(p);
            if (why != null) return (p == null ? t.member(id).name : p.getName()) + " ist " + why + ".";
        }
        return null;
    }

    public void start(Player host) {
        TeamSetup t = setups.get(host.getUniqueId());
        if (t == null || joined(host) != null) return;
        String why = enabled() ? missing(t) : "Team-Kämpfe sind auf diesem Server abgeschaltet.";
        if (why != null) {
            Text.send(host, "<red>" + why);
            return;
        }
        if (host.getWorld().getDifficulty() == org.bukkit.Difficulty.PEACEFUL && t.all().stream().anyMatch(m -> m.monster != null)) {
            Text.send(host, "<red>In dieser Welt ist die Schwierigkeit „Friedlich“ eingestellt, Monster verschwinden dort sofort.");
            return;
        }
        arena.fightTeams(t.copy());
    }

    // ------------------------------------------------------------ Aufräumen und Melden

    /** Spieler verlässt den Dungeon-Modus. */
    void onLeave(Player p) {
        UUID id = p.getUniqueId();
        TeamSetup own = setups.remove(id);
        if (own != null) tellMembers(own, "<gray>" + p.getName() + " ist weg, der Team-Kampf ist aufgelöst.");
        for (TeamSetup t : setups.values()) {
            Member m = t.member(id);
            if (m == null) continue;
            t.remove(m);
            tellHost(t, "<gray>" + p.getName() + " ist nicht mehr da und aus deinem Team raus.");
            refresh(t);
        }
    }

    private static void tellHost(TeamSetup t, String msg) {
        Player host = Bukkit.getPlayer(t.host);
        if (host != null) Text.send(host, msg);
    }

    private static void tellMembers(TeamSetup t, String msg) {
        for (UUID id : t.players()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && !id.equals(t.host)) Text.send(p, msg);
        }
    }

    /** Offene Team-Menüs der Beteiligten neu zeichnen. */
    private static void refresh(TeamSetup t) {
        for (UUID id : t.players()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.getOpenInventory().getTopInventory().getHolder() instanceof TeamMenu menu) menu.refresh();
        }
    }
}
