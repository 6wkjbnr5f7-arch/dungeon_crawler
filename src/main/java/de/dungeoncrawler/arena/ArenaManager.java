package de.dungeoncrawler.arena;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.ability.Totem;
import de.dungeoncrawler.bedrock.Bedrock;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.gear.Gear;
import de.dungeoncrawler.gear.GearType;
import de.dungeoncrawler.hud.HudTask;
import de.dungeoncrawler.mission.MissionDef;
import de.dungeoncrawler.potion.Tonic;
import de.dungeoncrawler.potion.TonicManager;
import de.dungeoncrawler.structure.StructureManager;
import de.dungeoncrawler.util.Text;
import de.dungeoncrawler.util.Titles;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * PvP-Arena: Gegnersuche, Herausforderungen, Duelle eins gegen eins, Punkte und Belohnungen.
 * Es gibt eine Arena, also läuft immer nur ein Duell; weitere Paare warten der Reihe nach.
 */
public final class ArenaManager implements Listener {
    /** Name der Arena in structures.yml und bei /dc mission struktur-... */
    public static final String ID = "pvp-arena";
    private static final int CHALLENGE_SECONDS = 30;
    private static final int ENDING_SECONDS = 5;
    private static final long CALL_COOLDOWN_MS = 60_000;

    /** Steht in Paaren an Stelle eines Gegners, wenn gegen einen NPC gekämpft wird. */
    private static final UUID NPC = new UUID(0, 0);

    private record Pair(UUID a, UUID b) {}

    private record Challenge(UUID from, long until) {}

    /** Belohnung für einen Sieg; {@code factor} ist die Gewichtung (1 = gleich starker Gegner). */
    public record Reward(double factor, int points, int crystals, int xp, double itemChance) {}

    private final DungeonCrawler plugin;
    private final ArenaScores scores;
    /** Die Arena wird wie eine Missions-Struktur errichtet und gespeichert. */
    private final MissionDef site = new MissionDef(ID, "PvP-Arena", Material.IRON_SWORD, List.of(), null, List.of(),
            0, 0, 0, 0, List.of(), "", "none");

    /** Spieler auf Gegnersuche, am längsten Wartende zuerst. */
    private final List<UUID> queue = new ArrayList<>();
    /** Feste Paare aus angenommenen Herausforderungen. */
    private final List<Pair> pairs = new ArrayList<>();
    /** Spieler, die auf einen Kampf gegen einen NPC warten, mit dessen Einstellungen. */
    private final LinkedHashMap<UUID, NpcSetup> npcOrders = new LinkedHashMap<>();
    /** Offene Herausforderungen: Herausgeforderter -> Herausforderer. */
    private final Map<UUID, Challenge> challenges = new HashMap<>();
    /** Wann ein Spieler zuletzt per Chat nach Gegnern gerufen hat. */
    private final Map<UUID, Long> lastCall = new HashMap<>();
    /** Zeitpunkte der letzten Siege pro Paar (Sieger, Verlierer), gegen Absprachen. */
    private final Map<Pair, List<Long>> recentWins = new HashMap<>();
    private Duel duel;
    /** Paar, für das gerade die Arena errichtet wird. */
    private Pair building;
    /** Welt, in der PvP nur für die Dauer des Duells eingeschaltet wurde. */
    private World pvpOpened;

    public ArenaManager(DungeonCrawler plugin) {
        this.plugin = plugin;
        this.scores = new ArenaScores(plugin);
    }

    // ------------------------------------------------------------ Einstellungen / Abfragen

    private int cfg(String path, int def) {
        return plugin.getConfig().getInt("arena." + path, def);
    }

    private double cfg(String path, double def) {
        return plugin.getConfig().getDouble("arena." + path, def);
    }

    public boolean enabled() {
        return plugin.getConfig().getBoolean("arena.enabled", true);
    }

    public MissionDef site() {
        return site;
    }

    public ArenaScores scores() {
        return scores;
    }

    public boolean running() {
        return duel != null;
    }

    /** Steckt der Spieler oder NPC gerade in einem Duell (auch Countdown und Siegerehrung)? */
    public boolean inDuel(LivingEntity p) {
        return duel != null && duel.has(p.getUniqueId()) && !duel.gone.contains(p.getUniqueId());
    }

    /** Vor dem Startsignal und nach dem Kampf sind Angriffe, Tränke und Artefakte gesperrt. */
    public boolean locked(Player p) {
        return inDuel(p) && duel.state != Duel.State.FIGHTING;
    }

    /** Gegner im laufenden Kampf (Spieler oder NPC) oder null. */
    public LivingEntity opponent(LivingEntity p) {
        if (!inDuel(p) || duel.state != Duel.State.FIGHTING) return null;
        return fighter(duel.other(p.getUniqueId()));
    }

    /** Spieler oder NPC des laufenden Duells mit dieser ID, sonst null. */
    public LivingEntity fighter(UUID id) {
        LivingEntity body = npcBody();
        return body != null && body.getUniqueId().equals(id) ? body : Bukkit.getPlayer(id);
    }

    /** Der NPC, zu dem diese Figur gehört, oder null. */
    public NpcFighter npc(Entity e) {
        LivingEntity body = npcBody();
        return body != null && body.equals(e) ? duel.npc : null;
    }

    /** Figur des NPCs im laufenden Duell oder null. */
    public LivingEntity npcBody() {
        return duel == null || duel.npc == null ? null : duel.npc.body();
    }

    public boolean canHit(LivingEntity attacker, LivingEntity victim) {
        return victim.equals(opponent(attacker));
    }

    /** Faktor auf Schaden zwischen Spielern. */
    public double damageMultiplier() {
        return Math.max(0, cfg("damage-multiplier", 0.5));
    }

    /** Darf das Totem der Wiederkehr diesen Spieler retten? */
    public boolean totemAllowed(Player p) {
        return !inDuel(p) || plugin.getConfig().getBoolean("arena.totem", false);
    }

    public boolean searching(Player p) {
        return queue.contains(p.getUniqueId());
    }

    /** Wartet der Spieler mit festem Gegner darauf, dass die Arena frei oder fertig wird? */
    public boolean paired(Player p) {
        UUID id = p.getUniqueId();
        if (npcOrders.containsKey(id)) return true;
        if (building != null && (building.a.equals(id) || building.b.equals(id))) return true;
        for (Pair pair : pairs) if (pair.a.equals(id) || pair.b.equals(id)) return true;
        return false;
    }

    /** Grund, warum der Spieler gerade nicht kämpfen kann, sonst null. */
    private String blocker(Player p) {
        if (!plugin.dungeon().isActive(p)) return "nicht im Dungeon-Modus";
        if (plugin.missions().inRun(p)) return "in einer Mission";
        if (inDuel(p)) return "in einem Duell";
        if (p.isDead()) return "tot";
        if (p.getGameMode() != GameMode.SURVIVAL && p.getGameMode() != GameMode.ADVENTURE) return "nicht im Überlebensmodus";
        return null;
    }

    /** Mögliche Gegner für das Menü: alle anderen, die gerade kämpfen könnten. */
    public List<Player> available(Player viewer) {
        List<Player> out = new ArrayList<>();
        for (UUID id : plugin.dungeon().activePlayers()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && !p.equals(viewer) && blocker(p) == null && !paired(p)) out.add(p);
        }
        out.sort((x, y) -> scores.score(y.getUniqueId()) - scores.score(x.getUniqueId()));
        return out;
    }

    // ------------------------------------------------------------ Gewichtung

    /**
     * Gewichtung eines Sieges nach Score-Abstand: 1 bei gleichem Score, bis knapp 2 gegen einen viel stärkeren
     * Gegner, gegen einen schwächeren weniger (nie unter {@code min}).
     */
    static double weight(int own, int opponent, double spread, double min) {
        double w = 2 / (1 + Math.pow(10, (own - opponent) / Math.max(1, spread)));
        return Math.max(Math.max(0, min), w);
    }

    /** Was {@code winner} für einen Sieg gegen {@code loser} gerade bekäme. */
    public Reward reward(UUID winner, UUID loser) {
        double f = weight(scores.score(winner), scores.score(loser), cfg("score.spread", 200.0), cfg("min-factor", 0.1));
        f *= repeatFactor(new Pair(winner, loser));
        return scaled(f, Math.max(1, (int) Math.round(cfg("score.points", 20) * f)));
    }

    private Reward scaled(double f, int points) {
        return new Reward(f, points, (int) Math.round(cfg("reward.crystals", 60) * f), (int) Math.round(cfg("reward.xp", 40) * f),
                Math.min(1, cfg("reward.item-chance", 0.2) * f));
    }

    /** Was {@code p} für einen Sieg gegen diesen NPC bekäme: keine Punkte, der Rest nach Können und Ausrüstung des NPCs. */
    public Reward npcReward(Player p, NpcSetup setup) {
        double f = Math.max(0, cfg("npc.reward-factor", 0.5)) * setup.challenge(plugin, plugin.dungeon().profile(p));
        return scaled(f * repeatFactor(new Pair(p.getUniqueId(), NPC)), 0);
    }

    /** Weniger Belohnung für wiederholte Siege gegen denselben Gegner. */
    private double repeatFactor(Pair pair) {
        int over = recentWins(pair).size() + 1 - Math.max(0, cfg("repeat.free-wins", 3));
        return over <= 0 ? 1 : Math.pow(Math.max(0, Math.min(1, cfg("repeat.factor", 0.5))), over);
    }

    private List<Long> recentWins(Pair pair) {
        List<Long> list = recentWins.get(pair);
        if (list == null) return List.of();
        long since = System.currentTimeMillis() - cfg("repeat.minutes", 60) * 60_000L;
        list.removeIf(t -> t < since);
        return list;
    }

    // ------------------------------------------------------------ Gegnersuche

    /** Prüft die Voraussetzungen und sagt dem Spieler, was fehlt. */
    private boolean ready(Player p) {
        if (!enabled()) {
            Text.send(p, "<red>Die PvP-Arena ist auf diesem Server abgeschaltet.");
            return false;
        }
        String why = blocker(p);
        if (why != null) {
            Text.send(p, "<red>Du kannst gerade nicht in die Arena: du bist " + why + ".");
            return false;
        }
        if (paired(p)) {
            Text.send(p, "<gray>Dein Gegner steht schon fest, das Duell beginnt gleich.");
            return false;
        }
        return true;
    }

    public void search(Player p) {
        if (!ready(p)) return;
        if (searching(p)) {
            Text.send(p, "<gray>Du suchst schon einen Gegner. Abbrechen: /dc arena abbrechen");
            return;
        }
        queue.add(p.getUniqueId());
        Text.send(p, "Gegnersuche gestartet. <gray>Du kannst so lange weiterspielen; eine Mission beendet die Suche.");
        long now = System.currentTimeMillis();
        Long last = lastCall.get(p.getUniqueId());
        if (queue.size() > 1 || (last != null && now - last < CALL_COOLDOWN_MS)) return;
        lastCall.put(p.getUniqueId(), now);
        for (Player o : available(p)) {
            Text.send(o, "<gold>" + p.getName() + "</gold> <gray>(Score " + scores.score(p.getUniqueId())
                    + ")</gray> sucht einen Gegner in der PvP-Arena.");
            o.sendMessage(Text.mm(Bedrock.isBedrock(o) ? "  <gray>Mitkämpfen: <green>/dc arena suchen"
                    : "  <click:run_command:'/dc arena suchen'><hover:show_text:'<green>In der Arena antreten'>"
                    + "<green><bold>[Mitkämpfen]</bold></green></hover></click>"));
        }
    }

    public void cancelSearch(Player p) {
        if (queue.remove(p.getUniqueId())) Text.send(p, "Gegnersuche beendet.");
        else if (npcOrders.remove(p.getUniqueId()) != null) Text.send(p, "Kampf gegen den NPC abgesagt.");
        else Text.send(p, "<gray>Du suchst gerade keinen Gegner.");
    }

    // ------------------------------------------------------------ NPC-Gegner

    public boolean npcsEnabled() {
        return enabled() && plugin.getConfig().getBoolean("arena.npc.enabled", true);
    }

    /** Kampf gegen einen NPC mit diesen Einstellungen, sobald die Arena frei ist. */
    public void fightNpc(Player p, NpcSetup setup) {
        if (!npcsEnabled()) {
            Text.send(p, "<red>NPC-Gegner sind auf diesem Server abgeschaltet.");
            return;
        }
        if (!ready(p)) return;
        queue.remove(p.getUniqueId());
        npcOrders.put(p.getUniqueId(), setup);
        if (duel == null && building == null) next();
        if (npcOrders.containsKey(p.getUniqueId())) {
            Text.send(p, "Die Arena ist gerade belegt, du kommst danach dran. <gray>Abbrechen: /dc arena abbrechen");
        }
    }

    // ------------------------------------------------------------ Herausforderungen

    public void challenge(Player from, Player to) {
        if (!ready(from)) return;
        if (from.equals(to)) {
            Text.send(from, "<red>Du kannst dich nicht selbst herausfordern.");
            return;
        }
        String why = blocker(to);
        if (why == null && paired(to)) why = "schon verabredet";
        if (why != null) {
            Text.send(from, "<red>" + to.getName() + " kann gerade nicht kämpfen (" + why + ").");
            return;
        }
        Challenge back = open(from);
        if (back != null && back.from.equals(to.getUniqueId())) { // beide wollen gegeneinander
            accept(from);
            return;
        }
        Challenge pending = open(to);
        if (pending != null) {
            Text.send(from, "<gray>" + to.getName() + " hat schon eine offene Herausforderung. Versuch es gleich noch einmal.");
            return;
        }
        challenges.put(to.getUniqueId(), new Challenge(from.getUniqueId(), System.currentTimeMillis() + CHALLENGE_SECONDS * 1000L));
        Text.send(from, "Herausforderung an <gold>" + to.getName() + "</gold> geschickt, " + CHALLENGE_SECONDS + " Sekunden Zeit zum Annehmen.");
        Reward r = reward(to.getUniqueId(), from.getUniqueId());
        Text.send(to, "<gold>" + from.getName() + "</gold> <gray>(Score " + scores.score(from.getUniqueId())
                + ")</gray> fordert dich zum Duell! Bei einem Sieg: <yellow>+" + r.points() + " Punkte</yellow>, <#7ff0dc>"
                + r.crystals() + " Kristalle</#7ff0dc>. Wer verliert, verliert nichts.");
        to.playSound(to.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, 1.4f);
        if (Bedrock.isBedrock(to)) { // Chat-Links lassen sich dort nicht anklicken
            to.sendMessage(Text.mm("  <green>/dc arena annehmen</green> <gray>oder</gray> <red>/dc arena ablehnen</red>"));
            Bedrock.ask(to, "PvP-Arena", from.getName() + " fordert dich zum Duell. Wer verliert, verliert nichts.",
                    "Annehmen", "Ablehnen", yes -> {
                        if (yes) accept(to);
                        else decline(to);
                    });
            return;
        }
        to.sendMessage(Text.mm("  <click:run_command:'/dc arena annehmen'><hover:show_text:'<green>Duell annehmen'>"
                + "<green><bold>[Annehmen]</bold></green></hover></click>   "
                + "<click:run_command:'/dc arena ablehnen'><hover:show_text:'<red>Duell ablehnen'>"
                + "<red><bold>[Ablehnen]</bold></red></hover></click>   "
                + "<dark_gray>läuft in " + CHALLENGE_SECONDS + " s ab"));
    }

    /** Offene, noch nicht abgelaufene Herausforderung an diesen Spieler. */
    private Challenge open(Player p) {
        Challenge c = challenges.get(p.getUniqueId());
        if (c == null) return null;
        if (c.until >= System.currentTimeMillis()) return c;
        challenges.remove(p.getUniqueId());
        return null;
    }

    public void accept(Player p) {
        Challenge c = open(p);
        Player from = c == null ? null : Bukkit.getPlayer(c.from);
        if (from == null) {
            Text.send(p, "<gray>Du hast keine offene Herausforderung.");
            return;
        }
        if (!ready(p)) return;
        challenges.remove(p.getUniqueId());
        if (blocker(from) != null || paired(from)) {
            Text.send(p, "<gray>" + from.getName() + " kann gerade nicht mehr kämpfen.");
            return;
        }
        queue.remove(p.getUniqueId());
        queue.remove(from.getUniqueId());
        pairs.add(new Pair(from.getUniqueId(), p.getUniqueId()));
        if (duel != null || building != null || pairs.size() > 1) {
            for (Player o : List.of(from, p)) Text.send(o, "Duell vereinbart. <gray>Die Arena ist noch belegt, ihr kommt danach dran.");
        } else {
            next();
        }
    }

    public void decline(Player p) {
        Challenge c = open(p);
        if (c == null) {
            Text.send(p, "<gray>Du hast keine offene Herausforderung.");
            return;
        }
        challenges.remove(p.getUniqueId());
        Text.send(p, "Herausforderung abgelehnt.");
        Player from = Bukkit.getPlayer(c.from);
        if (from != null) Text.send(from, "<gray>" + p.getName() + " hat die Herausforderung abgelehnt.");
    }

    // ------------------------------------------------------------ Ablauf

    /** Jede Sekunde. */
    public void tick() {
        if (duel == null) {
            if (building == null) next();
            return;
        }
        Duel d = duel;
        d.timer--;
        switch (d.state) {
            case COUNTDOWN -> {
                if (d.timer <= 0) {
                    fight(d);
                    return;
                }
                for (Player p : players(d)) {
                    Titles.show(p, "<gold>" + d.timer, "<gray>Mach dich bereit", 0, 1100, 100);
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.8f, 1f);
                }
            }
            case FIGHTING -> {
                if (d.npc != null && !d.npc.body().isValid()) { // von außen entfernt, z. B. durch einen Befehl
                    finish(d, null, "<gray>Der NPC ist verschwunden");
                    return;
                }
                for (Player p : players(d)) {
                    if (inside(p.getLocation())) continue;
                    leaveDuel(p, "<gold>" + p.getName() + "</gold> hat die Arena verlassen.");
                    return;
                }
                if (d.timer <= 0) timeUp(d);
                else updateBar(d);
            }
            case ENDING -> {
                if (d.timer <= 0) end(d);
            }
        }
    }

    /** Nächstes Paar in die Arena schicken: zuerst Verabredungen, dann die Gegnersuche. */
    private void next() {
        if (!enabled()) return;
        while (!pairs.isEmpty()) {
            Pair pair = pairs.removeFirst();
            Player a = Bukkit.getPlayer(pair.a), b = Bukkit.getPlayer(pair.b);
            if (a != null && b != null && blocker(a) == null && blocker(b) == null) {
                prepare(a, b, null);
                return;
            }
            for (Player p : new Player[]{a, b}) {
                if (p != null) Text.send(p, "<gray>Das Duell fällt aus, weil nicht beide bereit sind.");
            }
        }
        queue.removeIf(id -> {
            Player p = Bukkit.getPlayer(id);
            if (p != null && blocker(p) == null) return false;
            if (p != null) Text.send(p, "<gray>Deine Gegnersuche wurde beendet.");
            return true;
        });
        if (queue.size() < 2) {
            nextNpc();
            return;
        }
        // Wer am längsten wartet, bekommt den Gegner mit dem ähnlichsten Score
        UUID first = queue.getFirst(), best = null;
        for (UUID id : queue) {
            if (id.equals(first)) continue;
            if (best == null || distance(first, id) < distance(first, best)) best = id;
        }
        queue.remove(first);
        queue.remove(best);
        prepare(Bukkit.getPlayer(first), Bukkit.getPlayer(best), null);
    }

    /** Nächsten wartenden Kampf gegen einen NPC starten. */
    private void nextNpc() {
        while (!npcOrders.isEmpty()) {
            var order = npcOrders.pollFirstEntry();
            Player p = Bukkit.getPlayer(order.getKey());
            if (p != null && blocker(p) == null) {
                prepare(p, null, order.getValue());
                return;
            }
            if (p != null) Text.send(p, "<gray>Der Kampf gegen den NPC fällt aus, weil du nicht bereit bist.");
        }
    }

    private int distance(UUID a, UUID b) {
        return Math.abs(scores.score(a) - scores.score(b));
    }

    /**
     * Sorgt dafür, dass die Arena steht (beim ersten Duell wird sie errichtet), und startet dann das Duell.
     *
     * @param b   zweiter Spieler oder null, wenn gegen einen NPC gekämpft wird
     * @param npc Einstellungen des NPCs, sonst null
     */
    private void prepare(Player a, Player b, NpcSetup npc) {
        Pair pair = new Pair(a.getUniqueId(), b == null ? NPC : b.getUniqueId());
        building = pair;
        StructureManager structures = plugin.structures();
        if (structures.placed(ID) == null) {
            for (Player p : b == null ? List.of(a) : List.of(a, b)) {
                Text.send(p, "<gold>Das erste Duell!</gold> <gray>Die Arena wird errichtet, einen Moment ...");
            }
        }
        structures.ensure(site, () -> {
            building = null;
            Player pa = Bukkit.getPlayer(pair.a), pb = Bukkit.getPlayer(pair.b);
            if (pa != null && blocker(pa) == null && (npc != null || pb != null && blocker(pb) == null)) {
                begin(pa, pb, npc);
                return;
            }
            for (Player p : new Player[]{pa, pb}) {
                if (p != null) Text.send(p, "<gray>Das Duell fällt aus, weil nicht beide bereit sind.");
            }
        }, err -> {
            building = null;
            for (UUID id : new UUID[]{pair.a, pair.b}) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) Text.send(p, "<red>" + err);
            }
        });
    }

    private void begin(Player a, Player b, NpcSetup setup) {
        StructureManager.Placed arena = plugin.structures().placed(ID);
        if (arena == null || arena.spawns().isEmpty()) return;
        int countdown = Math.max(1, cfg("countdown-seconds", 5)) + 1;
        if (setup != null) {
            beginNpc(a, setup, arena, countdown);
            return;
        }
        queue.remove(a.getUniqueId());
        queue.remove(b.getUniqueId());
        duel = new Duel(a.getUniqueId(), a.getLocation(), b.getUniqueId(), b.getLocation(), countdown);
        World w = arena.start().getWorld();
        if (Boolean.FALSE.equals(w.getGameRuleValue(GameRules.PVP))) {
            w.setGameRule(GameRules.PVP, true);
            pvpOpened = w;
        }
        for (Player p : List.of(a, b)) {
            enter(p, p.equals(a) ? arena.start() : arena.spawns().getFirst());
            Player other = p.equals(a) ? b : a;
            Reward r = reward(p.getUniqueId(), other.getUniqueId());
            Text.send(p, "Duell gegen <gold>" + other.getName() + "</gold> <gray>(Score " + scores.score(other.getUniqueId())
                    + ", deiner " + scores.score(p.getUniqueId()) + ")</gray>. Sieg: <yellow>+" + r.points() + " Punkte</yellow>, <#7ff0dc>"
                    + r.crystals() + " Kristalle</#7ff0dc>, " + r.xp() + " EP.");
        }
        updateBar(duel);
    }

    private void beginNpc(Player p, NpcSetup setup, StructureManager.Placed arena, int countdown) {
        queue.remove(p.getUniqueId());
        Location spot = arena.spawns().getFirst(), origin = arena.origin();
        Location back = p.getLocation();
        p.closeInventory();
        p.leaveVehicle();
        p.teleport(arena.start()); // zuerst, damit die Arena geladen ist
        ArenaGrid grid = new ArenaGrid(spot.getWorld(), origin.getBlockX(), spot.getBlockY(), origin.getBlockZ(),
                plugin.structures().design(site).half());
        NpcFighter npc = new NpcFighter(plugin, spot, p, setup, grid);
        duel = new Duel(p.getUniqueId(), back, npc.body().getUniqueId(), spot, countdown);
        duel.npc = npc;
        duel.npcReward = npcReward(p, setup);
        npc.prepare();
        enter(p, arena.start());
        Text.send(p, "Kampf gegen <gold>" + npc.name() + "</gold> <gray>(NPC, " + setup.skill.label + ")</gray>. Sieg: <#7ff0dc>"
                + duel.npcReward.crystals() + " Kristalle</#7ff0dc>, " + duel.npcReward.xp() + " EP. <gray>Dein Score bleibt gleich.");
        updateBar(duel);
    }

    /** Stellt einen Spieler mit vollem Leben an seinen Startplatz. */
    private void enter(Player p, Location at) {
        p.closeInventory();
        p.leaveVehicle();
        p.teleport(at);
        restore(p);
        p.showBossBar(duel.bar);
        p.playSound(p.getLocation(), Sound.EVENT_RAID_HORN, 0.6f, 1f);
    }

    /** Jeden Tick: der NPC handelt nur, solange gekämpft wird. */
    public void tickNpc() {
        if (duel != null && duel.npc != null && duel.state == Duel.State.FIGHTING) duel.npc.tick();
    }

    private void fight(Duel d) {
        d.state = Duel.State.FIGHTING;
        d.timer = Math.max(10, cfg("max-seconds", 300));
        d.bar.color(BossBar.Color.RED);
        for (Player p : players(d)) {
            Titles.show(p, "<red>Kampf!", "", 0, 800, 300);
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.4f, 1.6f);
        }
        updateBar(d);
    }

    private void updateBar(Duel d) {
        String time = d.state == Duel.State.FIGHTING ? " <dark_gray>| <white>" + d.timer / 60 + ":" + String.format("%02d", d.timer % 60) : "";
        d.bar.name(Text.mm("<gold>" + label(d.a) + " <gray>gegen</gray> " + label(d.b) + "</gold>" + time));
        d.bar.progress(d.state == Duel.State.FIGHTING ? Math.clamp(d.timer / (float) Math.max(10, cfg("max-seconds", 300)), 0f, 1f) : 1f);
    }

    private String label(UUID id) {
        if (duel != null && duel.npc != null && duel.b.equals(id)) return duel.npc.name() + " <gray>(NPC)</gray>";
        Player p = Bukkit.getPlayer(id);
        return (p == null ? "?" : p.getName()) + " <gray>(" + scores.score(id) + ")</gray>";
    }

    /** Beide Spieler, soweit sie noch dabei sind. */
    private List<Player> players(Duel d) {
        List<Player> out = new ArrayList<>(2);
        for (UUID id : new UUID[]{d.a, d.b}) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && !d.gone.contains(id)) out.add(p);
        }
        return out;
    }

    /** Volle Lebenspunkte, keine Wirkungen, alle Abklingzeiten frei: gleiche Bedingungen für beide, und danach fehlt niemandem etwas. */
    private void restore(Player p) {
        calm(p);
        p.setCooldown(Gear.cooldownKey("heiltrank"), 0);
        Profile prof = plugin.dungeon().profile(p);
        for (ItemStack it : prof.artifacts) {
            Gear g = Gear.read(it, plugin.catalog());
            if (g != null && !Totem.ID.equals(g.def.id())) p.setCooldown(Gear.cooldownKey(g.def.id()), 0);
        }
        for (Tonic t : plugin.tonics().all()) p.setCooldown(TonicManager.cooldownKey(t), 0);
        if (!p.isDead()) p.setHealth(plugin.dungeon().maxHealthOf(p));
    }

    /** Beendet Tränke, Beschwörungen, Schilde, Feuer und alle Trankeffekte. */
    private void calm(Player p) {
        plugin.tonics().cleanup(p);
        plugin.abilities().cleanup(p);
        plugin.totem().cleanup(p);
        for (PotionEffect e : new ArrayList<>(p.getActivePotionEffects())) p.removePotionEffect(e.getType());
        p.setFireTicks(0);
        p.setFreezeTicks(0);
        p.setFallDistance(0);
        p.setVelocity(new Vector());
    }

    // ------------------------------------------------------------ Ende

    private void timeUp(Duel d) {
        LivingEntity a = fighter(d.a), b = fighter(d.b);
        double ha = a.getHealth() / plugin.dungeon().maxHealthOf(a), hb = b.getHealth() / plugin.dungeon().maxHealthOf(b);
        if (Math.abs(ha - hb) < 0.01) {
            finish(d, null, "<gray>Zeit abgelaufen, beide gleichauf");
        } else {
            finish(d, ha > hb ? a : b, "<gray>Zeit abgelaufen, mehr Leben übrig");
        }
    }

    /** Beendet den Kampf. {@code winner} null = unentschieden, dann ändert sich für niemanden etwas. */
    private void finish(Duel d, LivingEntity winner, String how) {
        if (d.state == Duel.State.ENDING) return;
        d.state = Duel.State.ENDING;
        d.timer = ENDING_SECONDS;
        d.bar.color(BossBar.Color.YELLOW);
        for (Player p : players(d)) calm(p);
        if (d.npc != null) d.npc.stop(winner != null && winner != d.npc.body());
        if (winner == null) {
            for (Player p : players(d)) Titles.show(p, "<yellow>Unentschieden", how, 200, 3000, 500);
            d.bar.name(Text.mm("<yellow>Unentschieden"));
            return;
        }
        UUID loserId = d.other(winner.getUniqueId());
        Player loser = Bukkit.getPlayer(loserId);
        boolean npcLost = d.npc != null && winner instanceof Player;
        String loserName = npcLost ? d.npc.name() : loser == null ? "?" : loser.getName();
        String winnerName = winner instanceof Player ? winner.getName() : d.npc.name();
        d.bar.name(Text.mm("<gold>" + winnerName + " gewinnt!"));
        if (winner instanceof Player p) payOut(p, npcLost ? NPC : loserId, loserName, npcLost ? d.npcReward : reward(p.getUniqueId(), loserId), how);
        if (loser != null && !d.gone.contains(loserId)) {
            Titles.show(loser, "<red>Besiegt", "<gray>Du verlierst nichts", 200, 3000, 500);
            Text.send(loser, "<gold>" + winnerName + "</gold> hat das Duell gewonnen. <gray>Du verlierst nichts, dein Score bleibt bei "
                    + scores.score(loserId) + ".");
            loser.playSound(loser.getLocation(), Sound.ENTITY_WITHER_DEATH, 0.3f, 1.4f);
        }
    }

    private void payOut(Player winner, UUID loserId, String loserName, Reward r, String how) {
        UUID id = winner.getUniqueId();
        boolean npc = NPC.equals(loserId);
        Pair pair = new Pair(id, loserId);
        boolean repeated = recentWins(pair).size() >= Math.max(0, cfg("repeat.free-wins", 3));
        recentWins.computeIfAbsent(pair, k -> new ArrayList<>()).add(System.currentTimeMillis());
        if (!npc) scores.record(id, winner.getName(), r.points(), loserId, loserName);
        plugin.dungeon().addCrystals(winner, r.crystals());
        plugin.dungeon().addXp(winner, r.xp());

        String item = "";
        if (ThreadLocalRandom.current().nextDouble() < r.itemChance()) {
            Profile prof = plugin.dungeon().profile(winner);
            ItemStack it = plugin.shops().rollItem(winner, EnumSet.allOf(GearType.class), 1);
            if (it != null && !prof.stashFull()) {
                prof.stash.add(it);
                prof.dirty = true;
                item = ", " + Text.plain(it.getItemMeta().itemName()) + " <dark_gray>(Lager)</dark_gray>";
            } else if (it != null) {
                plugin.dungeon().addCrystals(winner, 25);
                item = ", 25 Kristalle <dark_gray>(Lager voll)</dark_gray>";
            }
        }
        Titles.show(winner, "<gold>Sieg!", how, 200, 3000, 500);
        Text.send(winner, "<gold>Sieg gegen " + loserName + "!</gold> " + (npc ? "" : "<yellow>+" + r.points() + " Punkte</yellow> <gray>(Score "
                + scores.score(id) + ", Platz " + scores.rank(id) + ")</gray>, ") + "<#7ff0dc>" + r.crystals() + " Kristalle</#7ff0dc>, "
                + r.xp() + " EP" + item);
        if (repeated) {
            Text.send(winner, "<dark_gray>Weniger Belohnung, weil du " + (npc ? "NPCs" : loserName) + " in der letzten Zeit schon mehrmals besiegt hast.");
        }
        winner.playSound(winner.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1f);
        plugin.quests().onArenaWin(winner, npc);
        winner.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, winner.getLocation().add(0, 1, 0), 60, 0.6, 1, 0.6, 0.3);
    }

    /** Räumt auf und bringt beide dorthin zurück, wo sie vor dem Duell waren. */
    private void end(Duel d) {
        List<Player> present = players(d);
        if (d.npc != null) d.npc.remove();
        duel = null;
        if (pvpOpened != null) {
            pvpOpened.setGameRule(GameRules.PVP, false);
            pvpOpened = null;
        }
        for (Player p : present) {
            p.hideBossBar(d.bar);
            HudTask.clearZero(p);
            if (!plugin.dungeon().isActive(p)) continue;
            restore(p);
            p.teleport(p.getUniqueId().equals(d.a) ? d.backA : d.backB);
        }
    }

    /** Spieler ist aus dem Duell raus: der andere gewinnt, vor dem Startsignal wird nur abgebrochen. */
    private void leaveDuel(Player p, String msg) {
        Duel d = duel;
        d.gone.add(p.getUniqueId());
        p.hideBossBar(d.bar);
        HudTask.clearZero(p);
        for (Player o : players(d)) Text.send(o, msg);
        if (d.state == Duel.State.COUNTDOWN) {
            for (Player o : players(d)) Text.send(o, "<gray>Das Duell ist abgebrochen.");
            end(d);
        } else if (d.state == Duel.State.FIGHTING) {
            finish(d, fighter(d.other(p.getUniqueId())), "<gray>" + p.getName() + " hat aufgegeben");
        }
        if (duel != null && players(d).isEmpty()) end(d);
    }

    /** /dc verlassen im Duell: aufgeben. */
    public void giveUp(Player p) {
        Location back = p.getUniqueId().equals(duel.a) ? duel.backA : duel.backB;
        leaveDuel(p, "<gold>" + p.getName() + "</gold> hat aufgegeben.");
        restore(p);
        p.teleport(back);
        Text.send(p, "Du hast das Duell verlassen. <gray>Du verlierst nichts.");
    }

    /** Spieler verlässt den Dungeon-Modus (Logout, Weltwechsel, Baumodus). */
    public void onLeave(Player p) {
        UUID id = p.getUniqueId();
        queue.remove(id);
        npcOrders.remove(id);
        challenges.remove(id);
        lastCall.remove(id);
        if (inDuel(p)) leaveDuel(p, "<gold>" + p.getName() + "</gold> hat die Arena verlassen.");
    }

    public void shutdown() {
        if (duel == null) return;
        for (Player p : players(duel)) Text.send(p, "<red>Duell abgebrochen: Server wird neu gestartet.");
        end(duel);
    }

    /** Liegt der Ort im Gebiet der Arena? */
    private boolean inside(Location l) {
        StructureManager.Placed arena = plugin.structures().placed(ID);
        if (arena == null || arena.origin() == null || !l.getWorld().equals(arena.origin().getWorld())) return false;
        int r = plugin.structures().design(site).half() + 1;
        return Math.abs(l.getBlockX() - arena.origin().getBlockX()) <= r && Math.abs(l.getBlockZ() - arena.origin().getBlockZ()) <= r;
    }

    // ------------------------------------------------------------ Events

    /** Vor dem Startsignal und nach dem Kampf keinen Schaden; PvP außerhalb der Duelle bleibt aus, auch wenn die Welt es kurz erlaubt. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (npc(e.getEntity()) != null && duel.state != Duel.State.FIGHTING) {
            e.setCancelled(true);
            return;
        }
        if (!(e.getEntity() instanceof Player p)) return;
        if (locked(p)) {
            e.setCancelled(true);
            return;
        }
        if (pvpOpened == null || !pvpOpened.equals(p.getWorld()) || !(e instanceof EntityDamageByEntityEvent hit)) return;
        Player attacker = hit.getDamager() instanceof Player a ? a
                : hit.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player s ? s : null;
        if (attacker != null && !canHit(attacker, p)) e.setCancelled(true);
    }

    /** Tödlicher Treffer: niemand stirbt, das Duell ist entschieden. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLethal(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof LivingEntity p) || !inDuel(p) || e.getFinalDamage() < p.getHealth()) return;
        e.setCancelled(true);
        if (duel.state != Duel.State.FIGHTING) return; // schon durch einen Zusatztreffer im selben Schlag entschieden
        p.setHealth(1);
        if (p instanceof Player pl) HudTask.showZero(pl, (ENDING_SECONDS + 1) * 1000L);
        finish(duel, fighter(duel.other(p.getUniqueId())), "<gray>" + (p instanceof Player ? p.getName() : duel.npc.name()) + " ist besiegt");
    }

    /** NPC an der Schadensberechnung vorbei getötet (z. B. /kill): ohne Wertung. */
    @EventHandler
    public void onNpcDeath(EntityDeathEvent e) {
        if (npc(e.getEntity()) == null) return;
        e.getDrops().clear();
        finish(duel, null, "<gray>Der NPC ist verschwunden");
    }

    /** Tod an der Schadensberechnung vorbei (z. B. durch ein anderes Plugin): zählt als Niederlage. */
    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        if (inDuel(e.getPlayer())) leaveDuel(e.getPlayer(), "<gold>" + e.getPlayer().getName() + "</gold> ist gestorben.");
    }

    /** Während des Countdowns bleiben beide auf ihrem Platz (umsehen geht). */
    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (duel == null || duel.state != Duel.State.COUNTDOWN || !inDuel(e.getPlayer())) return;
        Location from = e.getFrom(), to = e.getTo();
        if (from.getX() == to.getX() && from.getZ() == to.getZ()) return;
        Location stay = to.clone();
        stay.setX(from.getX());
        stay.setZ(from.getZ());
        e.setTo(stay);
    }

    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (e.getEntity() instanceof Player p && locked(p)) e.setCancelled(true);
    }

    /** Wer im Duell die Verbindung verloren hat (oder nach einem Absturz), käme sonst in der umschlossenen Arena wieder an. */
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Player p = e.getPlayer();
            Location camp = plugin.dungeon().camp();
            if (p.isOnline() && camp != null && plugin.dungeon().isActive(p) && !inDuel(p) && inside(p.getLocation())) p.teleport(camp);
        }, 10L);
    }
}
