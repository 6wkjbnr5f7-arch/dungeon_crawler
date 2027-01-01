package de.dungeoncrawler.arena;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.ability.Totem;
import de.dungeoncrawler.bedrock.Bedrock;
import de.dungeoncrawler.boss.ActiveMob;
import de.dungeoncrawler.core.Keys;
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
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.AbstractSkeleton;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Slime;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * PvP-Arena: Gegnersuche, Herausforderungen, Duelle eins gegen eins, Team-Kämpfe, Punkte und Belohnungen.
 * Es gibt eine Arena, also läuft immer nur ein Kampf; weitere warten der Reihe nach.
 */
public final class ArenaManager implements Listener {
    /** Name der Arena in structures.yml und bei /dc mission struktur-... */
    public static final String ID = "pvp-arena";
    private static final int CHALLENGE_SECONDS = 30;
    private static final int ENDING_SECONDS = 5;
    /** Radius des Kampfplatzes bis zur Mauer. */
    private static final double FLOOR_RADIUS = 17.6;
    private static final long CALL_COOLDOWN_MS = 60_000;

    /** Steht in Paaren an Stelle eines Gegners, wenn gegen einen NPC gekämpft wird. */
    private static final UUID NPC = new UUID(0, 0);

    private record Pair(UUID a, UUID b) {}

    private record Challenge(UUID from, long until) {}

    /** Belohnung für einen Sieg; {@code factor} ist die Gewichtung (1 = gleich starker Gegner). */
    public record Reward(double factor, int points, int crystals, int xp, double itemChance) {}

    private final DungeonCrawler plugin;
    private final ArenaScores scores;
    private final Teams teams;
    /** Die Arena wird wie eine Missions-Struktur errichtet und gespeichert. */
    private final MissionDef site = new MissionDef(ID, "PvP-Arena", Material.IRON_SWORD, List.of(), null, List.of(),
            0, 0, 0, 0, List.of(), "", "none");

    /** Spieler auf Gegnersuche, am längsten Wartende zuerst. */
    private final List<UUID> queue = new ArrayList<>();
    /** Feste Paare aus angenommenen Herausforderungen. */
    private final List<Pair> pairs = new ArrayList<>();
    /** Spieler, die auf einen Kampf gegen einen NPC warten, mit dessen Einstellungen. */
    private final LinkedHashMap<UUID, NpcSetup> npcOrders = new LinkedHashMap<>();
    /** Team-Kämpfe, die auf die Arena warten: Gastgeber -> Aufstellung. */
    private final LinkedHashMap<UUID, TeamSetup> teamOrders = new LinkedHashMap<>();
    /** Offene Herausforderungen: Herausgeforderter -> Herausforderer. */
    private final Map<UUID, Challenge> challenges = new HashMap<>();
    /** Wann ein Spieler zuletzt per Chat nach Gegnern gerufen hat. */
    private final Map<UUID, Long> lastCall = new HashMap<>();
    /** Zeitpunkte der letzten Siege pro Paar (Sieger, Verlierer), gegen Absprachen. */
    private final Map<Pair, List<Long>> recentWins = new HashMap<>();
    private Duel duel;
    /** Spieler, für deren Kampf gerade die Arena errichtet wird. */
    private Set<UUID> building;
    /** Welt, in der PvP nur für die Dauer des Duells eingeschaltet wurde. */
    private World pvpOpened;
    /** Chunks der Arena, die für den laufenden Kampf geladen bleiben. */
    private final List<Chunk> held = new ArrayList<>();

    public ArenaManager(DungeonCrawler plugin) {
        this.plugin = plugin;
        this.scores = new ArenaScores(plugin);
        this.teams = new Teams(plugin, this);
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

    public Teams teams() {
        return teams;
    }

    public boolean running() {
        return duel != null;
    }

    /** Nimmt der Spieler, NPC oder das Monster gerade an einem Kampf teil (auch Countdown, Siegerehrung, besiegt oder als Zuschauer)? */
    public boolean inDuel(LivingEntity p) {
        Duel.Fighter f = duel == null ? null : duel.get(p.getUniqueId());
        return f != null && !f.gone;
    }

    /** Vor dem Startsignal, nach dem Kampf und auf den Rängen sind Angriffe, Tränke und Artefakte gesperrt. */
    public boolean locked(Player p) {
        return inDuel(p) && (duel.state != Duel.State.FIGHTING || duel.get(p.getUniqueId()).out);
    }

    /** Ruht der Kampf gerade (Countdown, Siegerehrung, keiner im Gange)? */
    public boolean frozen() {
        return duel == null || duel.state != Duel.State.FIGHTING;
    }

    /** Seite (0 oder 1), zu der ein Kämpfer, ein gerufener Begleiter oder eine Beschwörung gehört; -1 = keine. */
    public int side(Entity e) {
        if (duel == null || e == null) return -1;
        Duel.Fighter f = duel.get(e.getUniqueId());
        if (f != null) return f.side;
        if (e instanceof Player) return -1;
        Integer known = duel.summoned.get(e.getUniqueId());
        if (known != null) return known;
        String owner = Keys.str(e, Keys.SUMMONER);
        if (owner == null) owner = Keys.str(e, Keys.SUMMON);
        if (owner == null || owner.length() != 36) return -1;
        UUID id = UUID.fromString(owner);
        Duel.Fighter of = duel.get(id);
        int side = of != null ? of.side : duel.summoned.getOrDefault(id, -1); // auch Beschwörungen rufen Beschwörungen
        if (side >= 0) duel.summoned.put(e.getUniqueId(), side);
        return side;
    }

    /** Spieler, NPC oder Monster des laufenden Kampfs mit dieser ID, sonst der Spieler oder null. */
    public LivingEntity fighter(UUID id) {
        Duel.Fighter f = duel == null ? null : duel.get(id);
        return f != null ? f.entity() : Bukkit.getPlayer(id);
    }

    /** Der NPC, zu dem diese Figur gehört, oder null. */
    public NpcFighter npc(Entity e) {
        Duel.Fighter f = duel == null ? null : duel.get(e.getUniqueId());
        return f == null ? null : f.npc;
    }

    /** Figuren aller NPCs, die noch kämpfen. */
    public List<LivingEntity> npcBodies() {
        List<LivingEntity> out = new ArrayList<>();
        if (duel != null) for (Duel.Fighter f : duel.fighters.values()) if (f.npc != null && !f.out && f.body.isValid()) out.add(f.body);
        return out;
    }

    /** Darf {@code attacker} gerade {@code victim} verletzen? Nur im Kampf und nur über die Teams hinweg. */
    public boolean canHit(LivingEntity attacker, LivingEntity victim) {
        if (frozen()) return false;
        int a = side(attacker), b = side(victim);
        if (a < 0 || b < 0 || a == b) return false;
        Duel.Fighter f = duel.get(victim.getUniqueId()), g = duel.get(attacker.getUniqueId());
        // Ein besiegtes Monster darf seinen letzten Angriff noch zu Ende bringen
        return (f == null || !f.out) && (g == null || !g.out || g.isMonster());
    }

    /** Alle, die auf einer Seite noch stehen, samt Beschwörungen der Monster. */
    private List<LivingEntity> combatants(int side) {
        List<LivingEntity> out = new ArrayList<>();
        for (Duel.Fighter f : duel.standing(side)) if (f.entity() != null && f.entity().isValid()) out.add(f.entity());
        for (LivingEntity e : duel.summons) if (e.isValid() && !e.isDead() && side(e) == side) out.add(e);
        return out;
    }

    private List<LivingEntity> around(int side, Location l, double radius) {
        if (frozen() || side < 0) return new ArrayList<>();
        List<LivingEntity> out = combatants(side);
        out.removeIf(e -> !e.getWorld().equals(l.getWorld()) || e.getLocation().distanceSquared(l) > radius * radius);
        return out;
    }

    /** Wen {@code e} im Umkreis bekämpft. */
    public List<LivingEntity> enemiesNear(LivingEntity e, Location l, double radius) {
        int side = side(e);
        return around(side < 0 ? -1 : 1 - side, l, radius);
    }

    /** Das eigene Team im Umkreis, {@code e} eingeschlossen. */
    public List<LivingEntity> alliesNear(LivingEntity e, Location l, double radius) {
        return around(side(e), l, radius);
    }

    /** Lohnendster Gegner für einen NPC oder ein Monster: der nächste, möglichst der bisherige, möglichst kein unverwundbarer. */
    public LivingEntity nearestEnemy(LivingEntity e, LivingEntity current) {
        LivingEntity best = null;
        double least = Double.MAX_VALUE;
        boolean boss = Keys.str(e, Keys.BOSS) != null;
        for (LivingEntity o : enemiesNear(e, e.getLocation(), 64)) {
            if (plugin.tonics().stealthed(o) && !boss && o != current) continue;
            double d = 1 + o.getLocation().distance(e.getLocation());
            if (o == current) d *= 0.7;
            if (o.isInvulnerable() || duel.shielded.getOrDefault(o.getUniqueId(), 0) > duel.ticks) d += 40;
            if (d < least) {
                least = d;
                best = o;
            }
        }
        return best;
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
        if (building != null && building.contains(id)) return true;
        for (TeamSetup t : teamOrders.values()) if (t.players().contains(id)) return true;
        for (Pair pair : pairs) if (pair.a.equals(id) || pair.b.equals(id)) return true;
        return false;
    }

    /** Grund, warum der Spieler gerade nicht kämpfen kann, sonst null. */
    String blocker(Player p) {
        if (!plugin.dungeon().isActive(p)) return "nicht im Dungeon-Modus";
        if (plugin.missions().inRun(p)) return "in einer Mission";
        if (inDuel(p)) return "in einem Kampf der Arena";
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
        else if (cancelTeams(p.getUniqueId(), "<gray>" + p.getName() + " hat abgebrochen.")) return;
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

    // ------------------------------------------------------------ Team-Kämpfe

    /** Kampf mit dieser Aufstellung, sobald die Arena frei ist. Geprüft ist sie schon ({@link Teams#missing}). */
    void fightTeams(TeamSetup setup) {
        for (UUID id : setup.players()) queue.remove(id);
        teamOrders.put(setup.host, setup);
        if (duel == null && building == null) next();
        if (!teamOrders.containsKey(setup.host)) return;
        for (Player p : online(setup.players())) Text.send(p, "Die Arena ist gerade belegt, euer Team-Kampf kommt danach dran.");
    }

    /** Wartenden Team-Kampf dieses Gastgebers absagen. @return false, wenn keiner wartet */
    boolean cancelTeams(UUID host, String why) {
        TeamSetup setup = teamOrders.remove(host);
        if (setup == null) return false;
        for (Player p : online(setup.players())) Text.send(p, why + " <gray>Der Team-Kampf ist abgesagt.");
        return true;
    }

    /**
     * Was ein Spieler auf {@code side} für den Sieg dieser Aufstellung bekäme. Gewichtet nach der Stärke beider Teams;
     * Score-Punkte gibt es nur, wenn im anderen Team Spieler stehen, dann zählt auch der Score-Abstand.
     */
    public Reward teamReward(UUID player, int side, TeamSetup setup, Profile host) {
        double[] strength = new double[2];
        for (int i = 0; i < 2; i++) for (TeamSetup.Member m : setup.side(i)) strength[i] += m.strength(plugin, host);
        double ratio = strength[side] <= 0 ? 0 : Math.min(2, strength[1 - side] / strength[side]);
        List<UUID> own = new ArrayList<>(), others = new ArrayList<>();
        for (TeamSetup.Member m : setup.side(side)) if (m.player != null) own.add(m.player);
        for (TeamSetup.Member m : setup.side(1 - side)) if (m.player != null) others.add(m.player);
        if (others.isEmpty()) {
            return scaled(Math.max(0, cfg("npc.reward-factor", 0.5)) * ratio * repeatFactor(new Pair(player, NPC)), 0);
        }
        double f = ratio * weight(average(own), average(others), cfg("score.spread", 200.0), cfg("min-factor", 0.1));
        double repeat = 1;
        for (UUID o : others) repeat = Math.min(repeat, repeatFactor(new Pair(player, o)));
        f = Math.min(2, f) * repeat;
        return scaled(f, Math.max(1, (int) Math.round(cfg("score.points", 20) * f)));
    }

    private int average(List<UUID> ids) {
        return (int) Math.round(ids.stream().mapToInt(scores::score).average().orElse(0));
    }

    private static List<Player> online(Collection<UUID> ids) {
        List<Player> out = new ArrayList<>();
        for (UUID id : ids) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) out.add(p);
        }
        return out;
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
                    Titles.show(p, "<gold>" + d.timer, d.get(p.getUniqueId()).side < 0 ? "<gray>Gleich geht es los" : "<gray>Mach dich bereit", 0, 1100, 100);
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.8f, 1f);
                }
            }
            case FIGHTING -> {
                for (Duel.Fighter f : d.fighters.values()) {
                    if (f.body == null || f.out || f.body.isValid()) continue;
                    // von außen entfernt, z. B. durch einen Befehl
                    f.out = true;
                    if (!d.team) {
                        finish(d, -1, "<gray>Der NPC ist verschwunden");
                        return;
                    }
                }
                if (over(d, "")) return;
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

    /** Nächsten Kampf starten: zuerst Verabredungen und Teams, dann die Gegnersuche, dann Kämpfe gegen einen NPC. */
    private void next() {
        if (!enabled()) return;
        while (!pairs.isEmpty()) {
            Pair pair = pairs.removeFirst();
            if (prepare(List.of(pair.a, pair.b), ps -> begin(ps.get(0), ps.get(1)))) return;
        }
        while (!teamOrders.isEmpty()) {
            TeamSetup setup = teamOrders.pollFirstEntry().getValue();
            if (prepare(setup.players(), ps -> beginTeams(ps, setup))) return;
        }
        queue.removeIf(id -> {
            Player p = Bukkit.getPlayer(id);
            if (p != null && blocker(p) == null) return false;
            if (p != null) Text.send(p, "<gray>Deine Gegnersuche wurde beendet.");
            return true;
        });
        if (queue.size() >= 2) {
            // Wer am längsten wartet, bekommt den Gegner mit dem ähnlichsten Score
            UUID first = queue.getFirst(), best = null;
            for (UUID id : queue) {
                if (id.equals(first)) continue;
                if (best == null || distance(first, id) < distance(first, best)) best = id;
            }
            queue.remove(first);
            queue.remove(best);
            if (prepare(List.of(first, best), ps -> begin(ps.get(0), ps.get(1)))) return;
        }
        while (!npcOrders.isEmpty()) {
            var order = npcOrders.pollFirstEntry();
            if (prepare(List.of(order.getKey()), ps -> beginNpc(ps.getFirst(), order.getValue()))) return;
        }
    }

    private int distance(UUID a, UUID b) {
        return Math.abs(scores.score(a) - scores.score(b));
    }

    /** Die Spieler, wenn alle kämpfen können; sonst erfahren sie, dass nichts daraus wird, und das Ergebnis ist null. */
    private List<Player> allReady(List<UUID> ids) {
        List<Player> present = online(ids);
        if (present.size() == ids.size() && present.stream().allMatch(p -> blocker(p) == null)) return present;
        for (Player p : present) Text.send(p, "<gray>Der Kampf fällt aus, weil nicht alle bereit sind.");
        return null;
    }

    /**
     * Sorgt dafür, dass die Arena steht (beim ersten Kampf wird sie errichtet), und startet dann den Kampf.
     *
     * @return false, wenn nicht alle bereit sind
     */
    private boolean prepare(List<UUID> ids, Consumer<List<Player>> start) {
        List<Player> now = allReady(ids);
        if (now == null) return false;
        building = Set.copyOf(ids);
        StructureManager structures = plugin.structures();
        if (structures.placed(ID) == null) {
            for (Player p : now) Text.send(p, "<gold>Der erste Kampf!</gold> <gray>Die Arena wird errichtet, einen Moment ...");
        }
        structures.ensure(site, () -> {
            building = null;
            StructureManager.Placed arena = structures.placed(ID);
            List<Player> ready = allReady(ids);
            if (ready == null || arena == null || arena.spawns().isEmpty()) return;
            for (UUID id : ids) queue.remove(id);
            start.accept(ready);
        }, err -> {
            building = null;
            for (Player p : online(ids)) Text.send(p, "<red>" + err);
        });
        return true;
    }

    private Duel create(boolean team) {
        Duel d = new Duel(team, Math.max(1, cfg("countdown-seconds", 5)) + 1);
        duel = d;
        keepLoaded(true);
        return d;
    }

    /**
     * Hält die Arena während des Kampfs geladen. Ohne das nimmt der Server sie beim Hinteleportieren für einen Moment
     * wieder aus dem Spiel, und gerade aufgestellte Monster gelten als verschwunden.
     */
    private void keepLoaded(boolean on) {
        for (Chunk c : held) c.removePluginChunkTicket(plugin);
        held.clear();
        if (!on) return;
        Location o = plugin.structures().placed(ID).origin();
        int half = plugin.structures().design(site).half();
        for (int x = o.getBlockX() - half >> 4; x <= o.getBlockX() + half >> 4; x++) {
            for (int z = o.getBlockZ() - half >> 4; z <= o.getBlockZ() + half >> 4; z++) {
                Chunk c = o.getWorld().getChunkAt(x, z);
                c.addPluginChunkTicket(plugin);
                held.add(c);
            }
        }
    }

    /** PvP in der Welt für die Dauer des Kampfs erlauben. */
    private void openPvp(World w) {
        if (!Boolean.FALSE.equals(w.getGameRuleValue(GameRules.PVP))) return;
        w.setGameRule(GameRules.PVP, true);
        pvpOpened = w;
    }

    /** Startplatz: {@code i} von {@code n} Kämpfern der Seite nebeneinander. */
    private Location place(int side, int i, int n) {
        StructureManager.Placed arena = plugin.structures().placed(ID);
        return (side == 0 ? arena.start() : arena.spawns().getFirst()).clone().add((i - (n - 1) / 2.0) * 2.8, 0, 0);
    }

    private ArenaGrid grid() {
        StructureManager.Placed arena = plugin.structures().placed(ID);
        Location spot = arena.spawns().getFirst(), origin = arena.origin();
        return new ArenaGrid(spot.getWorld(), origin.getBlockX(), spot.getBlockY(), origin.getBlockZ(), plugin.structures().design(site).half());
    }

    private void begin(Player a, Player b) {
        Duel d = create(false);
        d.add(Duel.Fighter.player(a, 0, a.getLocation()));
        d.add(Duel.Fighter.player(b, 1, b.getLocation()));
        openPvp(place(0, 0, 1).getWorld());
        for (Player p : List.of(a, b)) {
            enter(p, place(p.equals(a) ? 0 : 1, 0, 1));
            Player other = p.equals(a) ? b : a;
            Reward r = reward(p.getUniqueId(), other.getUniqueId());
            d.rewards.put(p.getUniqueId(), r);
            Text.send(p, "Duell gegen <gold>" + other.getName() + "</gold> <gray>(Score " + scores.score(other.getUniqueId())
                    + ", deiner " + scores.score(p.getUniqueId()) + ")</gray>. Sieg: <yellow>+" + r.points() + " Punkte</yellow>, <#7ff0dc>"
                    + r.crystals() + " Kristalle</#7ff0dc>, " + r.xp() + " EP.");
        }
        updateBar(d);
    }

    private void beginNpc(Player p, NpcSetup setup) {
        Duel d = create(false);
        d.add(Duel.Fighter.player(p, 0, p.getLocation()));
        enter(p, place(0, 0, 1)); // zuerst, damit die Arena geladen ist
        Profile prof = plugin.dungeon().profile(p);
        NpcFighter npc = new NpcFighter(plugin, place(1, 0, 1), prof, setup, grid());
        d.add(Duel.Fighter.npc(npc, 1, setup.challenge(plugin, prof)));
        npc.prepare();
        Reward r = npcReward(p, setup);
        d.rewards.put(p.getUniqueId(), r);
        Text.send(p, "Kampf gegen <gold>" + npc.name() + "</gold> <gray>(NPC, " + setup.skill.label + ")</gray>. Sieg: <#7ff0dc>"
                + r.crystals() + " Kristalle</#7ff0dc>, " + r.xp() + " EP. <gray>Dein Score bleibt gleich.");
        updateBar(d);
    }

    /** {@code players}: zuerst der Gastgeber. Wer in keinem Team steht, sieht von den Rängen aus zu. */
    private void beginTeams(List<Player> players, TeamSetup setup) {
        Duel d = create(true);
        Profile host = plugin.dungeon().profile(players.getFirst());
        openPvp(place(0, 0, 1).getWorld());
        for (Player p : players) {
            for (int side = 0; side < 2; side++) {
                List<TeamSetup.Member> members = setup.side(side);
                for (int i = 0; i < members.size(); i++) {
                    if (!p.getUniqueId().equals(members.get(i).player)) continue;
                    d.add(Duel.Fighter.player(p, side, p.getLocation()));
                    enter(p, place(side, i, members.size()));
                    Reward r = teamReward(p.getUniqueId(), side, setup, host);
                    d.rewards.put(p.getUniqueId(), r);
                    Text.send(p, "Du kämpfst für " + Side.of(side).title() + ". Sieg: " + (r.points() > 0 ? "<yellow>+" + r.points()
                            + " Punkte</yellow>, " : "") + "<#7ff0dc>" + r.crystals() + " Kristalle</#7ff0dc>, " + r.xp() + " EP.");
                }
            }
            if (d.get(p.getUniqueId()) != null) continue;
            d.add(Duel.Fighter.player(p, -1, p.getLocation()));
            enter(p, seat());
            Text.send(p, "Du siehst dem Kampf von den Rängen aus zu.");
        }
        ArenaGrid grid = grid();
        int power = NpcSetup.ownPower(plugin, host);
        for (int side = 0; side < 2; side++) {
            List<TeamSetup.Member> members = setup.side(side);
            for (int i = 0; i < members.size(); i++) {
                TeamSetup.Member m = members.get(i);
                Location at = place(side, i, members.size());
                if (m.npc != null) {
                    NpcFighter npc = new NpcFighter(plugin, at, host, m.npc, grid);
                    d.add(Duel.Fighter.npc(npc, side, m.strength(plugin, host)));
                    npc.prepare();
                    mark(npc.body(), side);
                } else if (m.monster != null) {
                    LivingEntity body = monster(m, at, power);
                    d.add(Duel.Fighter.monster(body, m.name, side, m.strength(plugin, host)));
                    ActiveMob am = plugin.mobs().get(body);
                    if (am != null) {
                        am.arena = true;
                        if (am.bar != null) am.bar.color(side == 0 ? BossBar.Color.YELLOW : BossBar.Color.BLUE);
                    }
                    if (body instanceof Mob mob) mob.setAware(false);
                    mark(body, side);
                }
            }
        }
        updateBar(d);
    }

    /** Farbe des Teams vor dem Namen über dem Kopf. */
    private static void mark(LivingEntity body, int side) {
        Component name = body.customName();
        if (name != null) body.customName(Text.mm(Side.of(side).color + "■ ").append(name));
        body.setCustomNameVisible(true);
    }

    /** Lässt ein Monster antreten: Werte wie in einer Mission, die zur Ausrüstung des Gastgebers passt, ohne Beute. */
    private LivingEntity monster(TeamSetup.Member m, Location at, int power) {
        double health = (1 + power * 0.04) * m.level.health, damage = (1 + power * 0.03) * m.level.damage;
        Consumer<LivingEntity> adapt = e -> {
            var pdc = e.getPersistentDataContainer();
            pdc.set(Keys.NOLOOT, PersistentDataType.STRING, "1");
            pdc.set(Keys.DMG_MULT, PersistentDataType.DOUBLE, damage);
            AttributeInstance hp = e.getAttribute(Attribute.MAX_HEALTH);
            if (hp != null) hp.addModifier(new AttributeModifier(Keys.MOD_MOB_HEALTH, health - 1, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        };
        if (plugin.mobs().has(m.monster)) return plugin.mobs().spawn(m.monster, at, adapt).entity;
        LivingEntity body = (LivingEntity) at.getWorld().spawn(at, EntityType.valueOf(m.monster).getEntityClass(), e -> {
            LivingEntity le = (LivingEntity) e;
            le.setPersistent(false);
            le.setRemoveWhenFarAway(false);
            le.setCanPickupItems(false);
            if (le instanceof Ageable a) a.setAdult();
            if (le instanceof Zombie z) z.setShouldBurnInDay(false);
            if (le instanceof AbstractSkeleton s) s.setShouldBurnInDay(false);
            le.customName(Text.mm("<white>" + m.name));
            adapt.accept(le);
        });
        for (Entity rider : body.getPassengers()) rider.remove(); // z. B. Skelett auf einer Spinne
        if (body.getVehicle() != null) body.getVehicle().remove();
        body.setHealth(plugin.dungeon().maxHealthOf(body));
        return body;
    }

    /** Platz auf den Rängen neben dem Kampfplatz. */
    private Location seat() {
        StructureManager.Placed arena = plugin.structures().placed(ID);
        Location middle = arena.origin().clone().add(0.5, 0, 0.5);
        middle.setY(arena.start().getY() + 5);
        for (int tries = 0; tries < 20; tries++) {
            double a = (ThreadLocalRandom.current().nextBoolean() ? 0 : Math.PI) + ThreadLocalRandom.current().nextDouble(-0.8, 0.8);
            Location at = middle.clone().add(Math.cos(a) * 21.5, 0, Math.sin(a) * 21.5);
            at = at.toBlockLocation().add(0.5, 0, 0.5);
            if (!at.getBlock().isPassable() || !at.clone().add(0, 1, 0).getBlock().isPassable() || at.clone().add(0, -1, 0).getBlock().isPassable()) continue;
            return at.setDirection(middle.toVector().subtract(at.toVector()).setY(-5));
        }
        return arena.start().clone();
    }

    /** Stellt einen Spieler mit vollem Leben an seinen Platz. */
    private void enter(Player p, Location at) {
        p.closeInventory();
        p.leaveVehicle();
        p.teleport(at);
        restore(p);
        p.showBossBar(duel.bar);
        p.playSound(p.getLocation(), Sound.EVENT_RAID_HORN, 0.6f, 1f);
    }

    /** Jeden Tick: NPCs und Monster handeln nur, solange gekämpft wird. */
    public void tickFight() {
        Duel d = duel;
        if (d == null) return;
        d.ticks++;
        if (d.team && d.ticks % 4 == 0) ringAll(d);
        if (d.state != Duel.State.FIGHTING) return;
        if (d.ticks % 5 == 0) findSummons(d);
        for (Duel.Fighter f : List.copyOf(d.fighters.values())) {
            if (d != duel || d.state != Duel.State.FIGHTING) return; // dieser Takt hat den Kampf entschieden
            if (f.npc != null && !f.out) f.npc.tick();
        }
        for (int side = 0; side < 2; side++) {
            for (LivingEntity e : combatants(side)) {
                if (d.ticks % 5 == 0 && !(e instanceof Player)) keepIn(e);
                if (e instanceof Mob mob) command(d, mob);
            }
        }
    }

    /** Holt NPCs und Monster zurück, die ein Sprung oder Stoß vom Kampfplatz getragen hat (Geister fliegen auch durch Mauern). */
    private void keepIn(LivingEntity e) {
        StructureManager.Placed arena = plugin.structures().placed(ID);
        Vector off = e.getLocation().toVector().subtract(arena.origin().toVector().add(new Vector(0.5, 0, 0.5)));
        double up = e.getLocation().getY() - arena.start().getY(), out = Math.hypot(off.getX(), off.getZ());
        if (out <= FLOOR_RADIUS && up > -2 && up < 13) return;
        double f = out <= 13 ? 1 : 13 / out;
        Location back = arena.origin().clone().add(0.5 + off.getX() * f, 0, 0.5 + off.getZ() * f);
        back.setY(arena.start().getY());
        back.setDirection(e.getLocation().getDirection());
        e.teleport(back);
        e.setFallDistance(0);
    }

    /** Sucht einem Monster ein Ziel im anderen Team. */
    private void command(Duel d, Mob mob) {
        LivingEntity cur = mob.getTarget();
        if (cur instanceof ArmorStand && cur.isValid()) return; // lässt sich von einem Köder täuschen
        boolean lost = cur == null || !cur.isValid() || cur.isDead() || !canHit(mob, cur);
        if ((d.ticks + mob.getEntityId()) % (lost ? 5 : 40) == 0) {
            LivingEntity best = nearestEnemy(mob, lost ? null : cur);
            if (best != cur) mob.setTarget(best);
        }
        // Schleime verletzen von sich aus nur Spieler, die sie berühren
        if (mob instanceof Slime && !lost && !(cur instanceof Player) && (d.ticks + mob.getEntityId()) % 10 == 0
                && mob.getBoundingBox().expand(0.25).overlaps(cur.getBoundingBox())) {
            AttributeInstance dmg = mob.getAttribute(Attribute.ATTACK_DAMAGE);
            cur.damage(dmg == null ? 3 : dmg.getValue(), mob);
        }
    }

    private void findSummons(Duel d) {
        StructureManager.Placed arena = plugin.structures().placed(ID);
        int half = plugin.structures().design(site).half();
        List<LivingEntity> found = new ArrayList<>();
        for (Entity e : arena.start().getWorld().getNearbyEntities(arena.origin(), half, 20, half)) {
            if (e instanceof LivingEntity le && Keys.str(e, Keys.SUMMONER) != null && side(e) >= 0) found.add(le);
        }
        d.summons = found;
    }

    /** Farbiger Ring um die Füße: wer gehört zu wem? */
    private void ringAll(Duel d) {
        for (int side = 0; side < 2; side++) {
            Particle.DustOptions dust = new Particle.DustOptions(Side.of(side).dust, 0.8f);
            for (LivingEntity e : combatants(side)) {
                double r = Math.max(0.45, e.getWidth() * 0.75);
                for (int i = 0; i < 6; i++) {
                    double a = Math.PI * 2 * i / 6 + d.ticks * 0.1;
                    e.getWorld().spawnParticle(Particle.DUST, e.getLocation().add(Math.cos(a) * r, 0.1, Math.sin(a) * r), 1, 0, 0, 0, 0, dust);
                }
            }
        }
    }

    private void fight(Duel d) {
        d.state = Duel.State.FIGHTING;
        d.timer = Math.max(10, cfg("max-seconds", 300));
        d.bar.color(BossBar.Color.RED);
        for (Duel.Fighter f : d.fighters.values()) if (f.isMonster() && f.body instanceof Mob m) m.setAware(true);
        for (Player p : players(d)) {
            Titles.show(p, "<red>Kampf!", "", 0, 800, 300);
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.4f, 1.6f);
        }
        updateBar(d);
    }

    private void updateBar(Duel d) {
        String time = d.state == Duel.State.FIGHTING ? " <dark_gray>| <white>" + d.timer / 60 + ":" + String.format("%02d", d.timer % 60) : "";
        d.bar.name(Text.mm("<gold>" + label(d, 0) + " <gray>gegen</gray> " + label(d, 1) + "</gold>" + time));
        d.bar.progress(d.state == Duel.State.FIGHTING ? Math.clamp(d.timer / (float) Math.max(10, cfg("max-seconds", 300)), 0f, 1f) : 1f);
    }

    private String label(Duel d, int side) {
        if (d.team) return Side.of(side).title() + " <white>" + d.standing(side).size() + "</white>";
        Duel.Fighter f = d.side(side).getFirst();
        return f.name + " <gray>(" + (f.isPlayer() ? String.valueOf(scores.score(f.id)) : "NPC") + ")</gray>";
    }

    /** Alle Spieler, soweit sie noch dabei sind, auch besiegte und Zuschauer. */
    private List<Player> players(Duel d) {
        List<Player> out = new ArrayList<>();
        for (Duel.Fighter f : d.fighters.values()) if (!f.gone && f.isPlayer() && f.entity() instanceof Player p) out.add(p);
        return out;
    }

    /** Volle Lebenspunkte, keine Wirkungen, alle Abklingzeiten frei: gleiche Bedingungen für alle, und danach fehlt niemandem etwas. */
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

    /** Beendet den Kampf, sobald auf einer Seite niemand mehr steht. */
    private boolean over(Duel d, String how) {
        boolean a = !d.standing(0).isEmpty(), b = !d.standing(1).isEmpty();
        if (a && b) return false;
        finish(d, a ? 0 : b ? 1 : -1, how);
        return true;
    }

    /** Ein Kämpfer ist besiegt. Bei Spielern und NPCs ist der tödliche Treffer schon abgefangen. */
    private void knockOut(Duel d, Duel.Fighter f) {
        if (f.out) return;
        f.out = true;
        String how = "<gray>" + f.name + " ist besiegt";
        if (over(d, how)) return;
        for (Player p : players(d)) {
            Text.send(p, Side.of(f.side).color + f.name + "</" + Side.of(f.side).color.substring(1) + "> <gray>ist ausgeschieden. Noch im Kampf: "
                    + d.standing(0).size() + " gegen " + d.standing(1).size() + ".");
        }
        updateBar(d);
        if (f.npc != null) {
            f.npc.stop(true);
            Bukkit.getScheduler().runTaskLater(plugin, f.npc::remove, 40L);
        }
        if (f.isPlayer() && f.entity() instanceof Player p) {
            calm(p);
            Bukkit.getScheduler().runTask(plugin, () -> { // nicht mitten im Schadensereignis versetzen
                if (duel != d || f.gone || !p.isOnline()) return;
                restore(p);
                p.teleport(seat());
                Titles.show(p, "<red>Ausgeschieden", "<gray>Dein Team kämpft weiter", 200, 2500, 500);
            });
        }
    }

    private void timeUp(Duel d) {
        double a = healthLeft(d, 0), b = healthLeft(d, 1);
        if (Math.abs(a - b) < 0.01) finish(d, -1, "<gray>Zeit abgelaufen, beide gleichauf");
        else finish(d, a > b ? 0 : 1, "<gray>Zeit abgelaufen, mehr Leben übrig");
    }

    /** Anteil des Lebens, den eine Seite noch hat; Besiegte zählen als 0. */
    private double healthLeft(Duel d, int side) {
        double sum = 0;
        for (Duel.Fighter f : d.standing(side)) if (f.entity() != null) sum += f.entity().getHealth() / plugin.dungeon().maxHealthOf(f.entity());
        return sum / Math.max(1, d.side(side).size());
    }

    /** Beendet den Kampf. {@code winner} -1 = unentschieden, dann ändert sich für niemanden etwas. */
    private void finish(Duel d, int winner, String how) {
        if (d.state == Duel.State.ENDING) return;
        d.state = Duel.State.ENDING;
        d.timer = ENDING_SECONDS;
        d.bar.color(BossBar.Color.YELLOW);
        for (Player p : players(d)) calm(p);
        for (Duel.Fighter f : d.fighters.values()) {
            if (f.npc != null) f.npc.stop(f.out || winner >= 0 && f.side != winner);
        }
        for (int side = 0; side < 2; side++) for (LivingEntity e : combatants(side)) if (e instanceof Mob m) {
            m.setTarget(null);
            m.setAware(false);
        }
        if (winner < 0) {
            for (Player p : players(d)) Titles.show(p, "<yellow>Unentschieden", how, 200, 3000, 500);
            d.bar.name(Text.mm("<yellow>Unentschieden"));
            return;
        }
        List<Duel.Fighter> losers = d.side(1 - winner);
        String winnerName = d.team ? Side.of(winner).title() : d.side(winner).getFirst().name;
        String loserName = d.team ? Side.of(1 - winner).title() : losers.getFirst().name;
        d.bar.name(Text.mm("<gold>" + winnerName + " gewinnt!"));
        List<Duel.Fighter> beaten = losers.stream().filter(Duel.Fighter::isPlayer).toList();
        for (Duel.Fighter f : d.side(winner)) {
            if (f.isPlayer() && !f.gone && f.entity() instanceof Player p) payOut(p, beaten, loserName, d.rewards.get(f.id), how);
        }
        boolean counted = d.side(winner).stream().anyMatch(Duel.Fighter::isPlayer);
        for (Duel.Fighter f : beaten) {
            if (counted) scores.loss(f.id, f.name);
            if (f.gone || !(f.entity() instanceof Player loser)) continue;
            Titles.show(loser, "<red>Besiegt", "<gray>Du verlierst nichts", 200, 3000, 500);
            Text.send(loser, "<gold>" + winnerName + "</gold> hat " + (d.team ? "den Kampf" : "das Duell")
                    + " gewonnen. <gray>Du verlierst nichts, dein Score bleibt bei " + scores.score(f.id) + ".");
            loser.playSound(loser.getLocation(), Sound.ENTITY_WITHER_DEATH, 0.3f, 1.4f);
        }
        for (Player p : players(d)) {
            if (d.get(p.getUniqueId()).side < 0) Titles.show(p, winnerName + " gewinnt!", how, 200, 3000, 500);
        }
    }

    /** {@code beaten}: besiegte Spieler, leer bei einem Sieg nur über NPCs und Monster (dann ohne Score-Punkte). */
    private void payOut(Player winner, List<Duel.Fighter> beaten, String loserName, Reward r, String how) {
        UUID id = winner.getUniqueId();
        boolean npc = beaten.isEmpty(), repeated = false;
        for (UUID loser : npc ? List.of(NPC) : beaten.stream().map(f -> f.id).toList()) {
            Pair pair = new Pair(id, loser);
            repeated |= recentWins(pair).size() >= Math.max(0, cfg("repeat.free-wins", 3));
            recentWins.computeIfAbsent(pair, k -> new ArrayList<>()).add(System.currentTimeMillis());
        }
        if (!npc) scores.win(id, winner.getName(), r.points());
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
            Text.send(winner, "<dark_gray>Weniger Belohnung, weil du " + (npc ? "NPCs und Monster" : beaten.size() > 1 ? "diese Gegner" : beaten.getFirst().name)
                    + " in der letzten Zeit schon mehrmals besiegt hast.");
        }
        winner.playSound(winner.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1f);
        plugin.quests().onArenaWin(winner, npc);
        winner.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, winner.getLocation().add(0, 1, 0), 60, 0.6, 1, 0.6, 0.3);
    }

    /** Räumt auf und bringt alle dorthin zurück, wo sie vor dem Kampf waren. */
    private void end(Duel d) {
        List<Player> present = players(d);
        findSummons(d);
        for (LivingEntity e : d.summons) e.remove();
        for (Duel.Fighter f : d.fighters.values()) {
            if (f.npc != null) f.npc.remove();
            else if (f.body != null) f.body.remove();
        }
        duel = null;
        keepLoaded(false);
        if (pvpOpened != null) {
            pvpOpened.setGameRule(GameRules.PVP, false);
            pvpOpened = null;
        }
        for (Player p : present) {
            p.hideBossBar(d.bar);
            HudTask.clearZero(p);
            if (!plugin.dungeon().isActive(p)) continue;
            restore(p);
            p.teleport(d.get(p.getUniqueId()).back);
        }
    }

    /** Spieler ist aus dem Kampf raus. Steht danach auf seiner Seite niemand mehr, gewinnt die andere; vor dem Startsignal wird nur abgebrochen. */
    private void leaveDuel(Player p, String msg) {
        Duel d = duel;
        Duel.Fighter f = d.get(p.getUniqueId());
        boolean stood = !f.out;
        f.gone = true;
        f.out = true;
        p.hideBossBar(d.bar);
        HudTask.clearZero(p);
        for (Player o : players(d)) Text.send(o, msg);
        if (players(d).isEmpty()) { // niemand mehr da, der zusieht
            if (d.state == Duel.State.FIGHTING && stood && !d.team) over(d, "");
            end(d);
        } else if (stood && d.state == Duel.State.COUNTDOWN && (d.standing(0).isEmpty() || d.standing(1).isEmpty())) {
            for (Player o : players(d)) Text.send(o, "<gray>Der Kampf ist abgebrochen.");
            end(d);
        } else if (stood && d.state == Duel.State.FIGHTING) {
            over(d, "<gray>" + p.getName() + " hat aufgegeben");
        }
    }

    /** /dc verlassen im Kampf: aufgeben. */
    public void giveUp(Player p) {
        Location back = duel.get(p.getUniqueId()).back;
        leaveDuel(p, "<gold>" + p.getName() + "</gold> hat aufgegeben.");
        restore(p);
        p.teleport(back);
        Text.send(p, "Du hast den Kampf verlassen. <gray>Du verlierst nichts.");
    }

    /** Spieler verlässt den Dungeon-Modus (Logout, Weltwechsel, Baumodus). */
    public void onLeave(Player p) {
        UUID id = p.getUniqueId();
        queue.remove(id);
        npcOrders.remove(id);
        for (TeamSetup t : List.copyOf(teamOrders.values())) {
            if (t.players().contains(id)) cancelTeams(t.host, "<gray>" + p.getName() + " ist nicht mehr da.");
        }
        teams.onLeave(p);
        challenges.remove(id);
        lastCall.remove(id);
        if (inDuel(p)) leaveDuel(p, "<gold>" + p.getName() + "</gold> hat die Arena verlassen.");
    }

    public void shutdown() {
        if (duel == null) return;
        for (Player p : players(duel)) Text.send(p, "<red>Kampf abgebrochen: Server wird neu gestartet.");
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

    private static LivingEntity source(Entity damager) {
        if (damager instanceof Projectile pr) return pr.getShooter() instanceof LivingEntity s ? s : null;
        if (damager instanceof AreaEffectCloud c) return c.getSource() instanceof LivingEntity s ? s : null;
        return damager instanceof LivingEntity le ? le : null;
    }

    /**
     * Vor dem Startsignal und nach dem Kampf keinen Schaden, im Kampf nur zwischen den Teams. PvP außerhalb der Arena
     * bleibt aus, auch wenn die Welt es kurz erlaubt.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (duel == null || !(e.getEntity() instanceof LivingEntity victim)) return;
        LivingEntity attacker = e instanceof EntityDamageByEntityEvent hit ? source(hit.getDamager()) : null;
        Duel.Fighter f = duel.get(victim.getUniqueId());
        boolean member = f != null && !f.gone;
        if (member && (duel.state != Duel.State.FIGHTING || f.out)) {
            e.setCancelled(true);
            return;
        }
        if (attacker == null) return;
        boolean fromArena = side(attacker) >= 0;
        if (member || side(victim) >= 0) {
            if ((fromArena || attacker instanceof Player) && !canHit(attacker, victim)) e.setCancelled(true);
        } else if (victim instanceof Player && (fromArena || attacker instanceof Player && pvpOpened != null && pvpOpened.equals(victim.getWorld()))) {
            e.setCancelled(true);
        }
    }

    /** Merkt sich, wessen Schutz Treffer ganz abwehrt (Eisschild, geschlossene Schale), damit NPCs und Monster andere Ziele vorziehen. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onShielded(EntityDamageByEntityEvent e) {
        if (!e.isCancelled() || frozen() || !(e.getEntity() instanceof Mob victim)) return;
        LivingEntity attacker = source(e.getDamager());
        if (attacker != null && canHit(attacker, victim)) duel.shielded.put(victim.getUniqueId(), duel.ticks + 60);
    }

    /** Monster greifen nur das andere Team an. */
    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetEvent e) {
        if (e.getTarget() == null || !(e.getEntity() instanceof LivingEntity mob) || side(mob) < 0) return;
        if (!(e.getTarget() instanceof LivingEntity target) || !canHit(mob, target)) e.setCancelled(true);
    }

    /** Wurftränke der Monster wirken nicht auf das eigene Team. */
    @EventHandler(ignoreCancelled = true)
    public void onSplash(PotionSplashEvent e) {
        if (!(e.getPotion().getShooter() instanceof LivingEntity s) || side(s) < 0) return;
        for (LivingEntity le : e.getAffectedEntities()) if (!canHit(s, le)) e.setIntensity(le, 0);
    }

    @EventHandler(ignoreCancelled = true)
    public void onCloud(AreaEffectCloudApplyEvent e) {
        if (e.getEntity().getSource() instanceof LivingEntity s && side(s) >= 0) e.getAffectedEntities().removeIf(le -> !canHit(s, le));
    }

    /** Tödlicher Treffer: Spieler und NPCs sterben nicht, sie sind ausgeschieden. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLethal(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof LivingEntity p) || !inDuel(p) || e.getFinalDamage() < p.getHealth()) return;
        Duel.Fighter f = duel.get(p.getUniqueId());
        if (f.isMonster()) return; // stirbt wie in einer Mission, mit seinem letzten Angriff
        e.setCancelled(true);
        if (duel.state != Duel.State.FIGHTING || f.out) return; // schon durch einen Zusatztreffer im selben Schlag entschieden
        p.setHealth(1);
        if (p instanceof Player pl && duel.standing(f.side).size() == 1) HudTask.showZero(pl, (ENDING_SECONDS + 1) * 1000L);
        knockOut(duel, f);
    }

    /** Monster besiegt, oder ein NPC an der Schadensberechnung vorbei getötet (z. B. /kill): im Duell dann ohne Wertung. */
    @EventHandler
    public void onBodyDeath(EntityDeathEvent e) {
        Duel.Fighter f = duel == null ? null : duel.get(e.getEntity().getUniqueId());
        if (f == null || f.isPlayer()) return;
        e.getDrops().clear();
        if (!duel.team) finish(duel, -1, "<gray>Der NPC ist verschwunden");
        else if (duel.state == Duel.State.FIGHTING) knockOut(duel, f);
        else f.out = true;
    }

    /** Tod an der Schadensberechnung vorbei (z. B. durch ein anderes Plugin): zählt als Niederlage. */
    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        if (inDuel(e.getPlayer())) leaveDuel(e.getPlayer(), "<gold>" + e.getPlayer().getName() + "</gold> ist gestorben.");
    }

    /** Während des Countdowns bleiben alle auf ihrem Platz (umsehen geht). */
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

    /** Wer im Kampf die Verbindung verloren hat (oder nach einem Absturz), käme sonst in der umschlossenen Arena wieder an. */
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Player p = e.getPlayer();
            Location camp = plugin.dungeon().camp();
            if (p.isOnline() && camp != null && plugin.dungeon().isActive(p) && !inDuel(p) && inside(p.getLocation())) p.teleport(camp);
        }, 10L);
    }
}
