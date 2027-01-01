package de.dungeoncrawler.mission.mechanic;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.boss.ActiveMob;
import de.dungeoncrawler.core.Keys;
import de.dungeoncrawler.mission.MissionDef;
import de.dungeoncrawler.mission.MissionRun;
import de.dungeoncrawler.structure.StructureManager;
import de.dungeoncrawler.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Besonderheiten der Missionen: welche Mission welche hat, Ablauf und gemeinsame Wirkungen. */
public final class Mechanics implements Listener {
    private interface Factory {
        Mechanic create(Mechanics m, MissionRun run, Location center);
    }

    /** Name und Erklärung für Kartentisch und Missionsstart. */
    public record Info(String id, String name, String shortHint, String hint) {}

    private record Entry(Info info, Factory factory) {}

    private record Stun(long until, boolean wasAware) {}

    private static final Map<String, Entry> ALL = new LinkedHashMap<>();
    /** Mission -> Besonderheit, sofern missions.yml nichts anderes sagt. */
    private static final Map<String, String> DEFAULTS = Map.ofEntries(
            Map.entry("verlassener-hof", "erntegaben"),
            Map.entry("pilzgrotte", "sprungpilze"),
            Map.entry("raeuberlager", "signalfeuer"),
            Map.entry("verfallene-mine", "einsturz"),
            Map.entry("nebelforst", "klebenebel"),
            Map.entry("sumpfwacht", "wachfeuer"),
            Map.entry("vergessene-gruft", "ruhelose-seelen"),
            Map.entry("glutschlund", "schmiedehitze"),
            Map.entry("frostzitadelle", "schneesturm"),
            Map.entry("sturmspitze", "sturmboeen"),
            Map.entry("uhrwerkhallen", "grosse-uhr"),
            Map.entry("gezeitentempel", "flut"),
            Map.entry("sonnengrab", "mittagsglut"),
            Map.entry("kristallkluft", "kristalllied"),
            Map.entry("nebelhafen", "breitseite"));

    private static void add(String id, String name, String shortHint, String hint, Factory f) {
        ALL.put(id, new Entry(new Info(id, name, shortHint, hint), f));
    }

    static {
        add("erntegaben", "Erntegaben", "Goldene Garben stärken, wer zuerst da ist",
                "Goldene Garben wachsen auf dem Hof. Sammle sie ein, das heilt die Gruppe und stärkt dich. Erwischt sie ein Gegner, wird er stärker.",
                Erntegaben::new);
        add("sprungpilze", "Sprungpilze", "Hochspringen und auf Gegner krachen",
                "Tritt auf einen roten Pilz, er schleudert dich hoch und deine Landung trifft alle Gegner ringsum. Überreife Pilze platzen, also nutze sie rechtzeitig.",
                Sprungpilze::new);
        add("signalfeuer", "Signalfeuer", "Feuer löschen, sonst kommt Verstärkung",
                "Die Räuber entzünden Signalfeuer. Stell dich daneben, um es zu löschen, sonst ruft es Verstärkung.",
                Signalfeuer::new);
        add("einsturz", "Einsturzgefahr", "Steinschlag trifft auch Gegner",
                "Die Decke bröckelt. Verlasse die markierten Kreise und locke Gegner hinein, die Brocken treffen auch sie.",
                Einsturz::new);
        add("klebenebel", "Klebriger Nebel", "Im Nebel nicht stehen bleiben",
                "Zieht Nebel auf, bleib in Bewegung, sonst klebst du fest. Im Laternenlicht bist du sicher, und Gegner darin sind verwundbarer.",
                Klebenebel::new);
        add("wachfeuer", "Wachfeuer", "Das Feuer darf nicht ausgehen",
                "Halte das Wachfeuer am Brennen, indem du dich danebenstellst. Hell heilt und stärkt es euch, erloschen macht es die Gegner schneller und stärker.",
                Wachfeuer::new);
        add("ruhelose-seelen", "Ruhelose Seelen", "Seelen einsammeln, bevor sie aufstehen",
                "Besiegte Gegner hinterlassen Seelen. Acht gesammelte entladen sich in einem Seelensturm. Bleibt eine liegen, steht sie als Skelett wieder auf.",
                RuheloseSeelen::new);
        add("schmiedehitze", "Schmiedehitze", "Hitze stärkt dich, bis du brennst",
                "Dir wird heiß. Ab 60 % triffst du härter und setzt Gegner in Brand, bei 100 % verbrennst du. Kühle dich an den blauen Becken ab.",
                Schmiedehitze::new);
        add("schneesturm", "Schneesturm", "An Feuerschalen Schutz suchen",
                "Zieht ein Schneesturm auf, rette dich an eine Feuerschale. Jede brennt nur kurz, also wechsle rechtzeitig. Gegner am Feuer sind verwundbarer.",
                Schneesturm::new);
        add("sturmboeen", "Sturmböen", "Hinter Säulen vor dem Wind schützen",
                "Böen schieben alle vor sich her, danach schlagen Blitze ein. Hinter Säulen und Mauern stehst du im Windschatten. Blitze treffen auch Gegner.",
                Sturmboeen::new);
        add("grosse-uhr", "Die große Uhr", "Dem Zeiger ausweichen, die goldene Stunde treffen",
                "Ein Zeiger kreist über das Zifferblatt. Spring darüber oder weich aus. Berührst du die leuchtende Stunde vor dem Gongschlag, bleibt für die Gegner die Zeit stehen, sonst läuft sie für sie schneller.",
                GrosseUhr::new);
        add("flut", "Gezeiten", "Der Tempelsaal wird überflutet",
                "Der Saal läuft regelmäßig voll. Im Wasser sind Gegner gefährlicher, eine leuchtende Perle macht dich schnell und stark. Bei Ebbe sind sie kurz geschwächt.",
                Flut::new);
        add("mittagsglut", "Mittagsglut", "Zur Mittagszeit in den Schatten",
                "Steht die Sonne im Zenit, verbrennt sie alles unter freiem Himmel, auch Gegner. Such Schatten unter Dächern und Säulengängen.",
                Mittagsglut::new);
        add("kristalllied", "Kristalllied", "Die Melodie nachspielen",
                "Vier Kristalle singen eine Tonfolge. Lauf sie in derselben Reihenfolge an, dann trifft ein Klangstoß alle Gegner. Ein falscher Ton lässt Splitter regnen.",
                Kristalllied::new);
        add("breitseite", "Geisterschiff", "Kanonensalven in Bahnen ausweichen",
                "Das Geisterschiff feuert Breitseiten. Verlasse die markierten Bahnen und locke Gegner hinein, die Kugeln treffen auch sie.",
                Breitseite::new);
    }

    private final DungeonCrawler plugin;
    private final Map<MissionRun, Mechanic> running = new HashMap<>();
    private final Map<UUID, Stun> stuns = new HashMap<>();
    private final Map<UUID, Long> empowered = new HashMap<>();
    private final Map<UUID, Long> weakened = new HashMap<>();
    private long now;

    public Mechanics(DungeonCrawler plugin) {
        this.plugin = plugin;
    }

    DungeonCrawler plugin() {
        return plugin;
    }

    double damage() {
        return Math.max(0, plugin.getConfig().getDouble("mechanics.damage-multiplier", 1));
    }

    double interval() {
        return Math.max(0.25, plugin.getConfig().getDouble("mechanics.interval-multiplier", 1));
    }

    private Entry entry(MissionDef def) {
        if (!plugin.getConfig().getBoolean("mechanics.enabled", true)) return null;
        String id = def.mechanic() == null || def.mechanic().isBlank() ? DEFAULTS.get(def.id()) : def.mechanic().toLowerCase();
        return id == null ? null : ALL.get(id);
    }

    /** Besonderheit der Mission oder null. */
    public Info info(MissionDef def) {
        Entry e = entry(def);
        return e == null ? null : e.info;
    }

    public static boolean known(String id) {
        return ALL.containsKey(id.toLowerCase()) || id.equalsIgnoreCase("none") || id.equalsIgnoreCase("aus");
    }

    // ------------------------------------------------------------ Durchgänge

    public void start(MissionRun run) {
        Entry e = entry(run.def);
        if (e == null) return;
        StructureManager.Placed p = plugin.structures().uses(run.def) ? plugin.structures().placed(run.def.id()) : null;
        Location center = p != null && p.origin() != null && p.origin().getWorld() != null
                ? p.origin().toBlockLocation().add(0.5, 1, 0.5) : run.start.clone();
        center.setYaw(0);
        center.setPitch(0);
        running.put(run, e.factory.create(this, run, center));
    }

    /** Erklärt einem Spieler beim Betreten der Mission, was hier anders ist. */
    public void intro(MissionRun run, Player p) {
        Entry e = entry(run.def);
        if (e != null && running.containsKey(run)) Text.send(p, "<gold>" + e.info.name + ":</gold> <gray>" + e.info.hint);
    }

    public void leave(MissionRun run, Player p) {
        Mechanic m = running.get(run);
        if (m != null) m.drop(p);
        empowered.remove(p.getUniqueId());
    }

    public void end(MissionRun run) {
        Mechanic m = running.remove(run);
        if (m == null) return;
        guard(m, m::halt);
        for (UUID id : run.players) empowered.remove(id);
    }

    public void tick() {
        now += Mechanic.STEP;
        for (Mechanic m : new ArrayList<>(running.values())) {
            guard(m, m.run.state == MissionRun.State.FIGHTING ? m::step : m::halt);
        }
        Iterator<Map.Entry<UUID, Stun>> it = stuns.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Stun> e = it.next();
            if (e.getValue().until > now) continue;
            it.remove();
            if (e.getValue().wasAware && Bukkit.getEntity(e.getKey()) instanceof Mob mob) mob.setAware(true);
        }
        weakened.values().removeIf(t -> t <= now);
        empowered.values().removeIf(t -> t <= now);
    }

    /** Ein Fehler in einer Besonderheit darf nie die Mission aufhalten: melden und nur sie abschalten. */
    private void guard(Mechanic m, Runnable r) {
        try {
            r.run();
        } catch (Exception ex) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "Fehler in der Besonderheit von '" + m.run.def.id() + "', sie wird abgeschaltet", ex);
            running.remove(m.run);
            try {
                m.halt();
            } catch (Exception ignored) {
                // schon gemeldet
            }
        }
    }

    // ------------------------------------------------------------ Wirkungen

    /** Gegner für einige Ticks anhalten. Bosse und Gegner mitten in einem Angriff werden nur langsamer. */
    void stun(LivingEntity e, int ticks) {
        e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, Mechanic.boss(e) ? 2 : 6, false, false));
        ActiveMob am = plugin.mobs().get(e);
        if (Mechanic.boss(e) || am != null && am.busy || !(e instanceof Mob mob)) return;
        Stun old = stuns.get(e.getUniqueId());
        stuns.put(e.getUniqueId(), new Stun(Math.max(now + ticks, old == null ? 0 : old.until), old == null ? mob.isAware() : old.wasAware));
        mob.setAware(false);
    }

    /** Angehaltene Spezialgegner setzen auch ihre Fähigkeiten aus. */
    public boolean stunned(UUID id) {
        return !stuns.isEmpty() && stuns.containsKey(id);
    }

    /** Spieler macht für einige Ticks 25 % mehr Schaden. */
    void empower(Player p, int ticks) {
        empowered.put(p.getUniqueId(), now + ticks);
    }

    /** Gegner nimmt für einige Ticks 25 % mehr Schaden. */
    void weaken(LivingEntity e, int ticks) {
        weakened.put(e.getUniqueId(), now + ticks);
    }

    // ------------------------------------------------------------ Ereignisse

    /** Vor den Berechnungen im CombatListener, die den Schaden nur noch mit Faktoren malnehmen. */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (running.isEmpty()) return;
        Entity d = e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Entity sh ? sh : e.getDamager();
        if (d instanceof Player p && e.getEntity() instanceof LivingEntity target && Keys.str(target, Keys.RUN) != null) {
            Mechanic m = of(p);
            if (m == null || !m.active) return;
            double f = m.outgoing(p, target);
            if (empowered.containsKey(p.getUniqueId())) f *= 1.25;
            if (weakened.containsKey(target.getUniqueId())) f *= 1.25;
            if (f != 1) e.setDamage(e.getDamage() * f);
        } else if (e.getEntity() instanceof Player p && Keys.str(d, Keys.RUN) != null) {
            Mechanic m = of(p);
            if (m == null || !m.active) return;
            double f = m.incoming(p);
            if (f != 1) e.setDamage(e.getDamage() * f);
        }
    }

    private Mechanic of(Player p) {
        for (Mechanic m : running.values()) if (m.run.players.contains(p.getUniqueId())) return m;
        return null;
    }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        stuns.remove(e.getEntity().getUniqueId());
        String id = Keys.str(e.getEntity(), Keys.RUN);
        if (id == null) return;
        for (Mechanic m : new ArrayList<>(running.values())) {
            if (m.active && m.run.id.toString().equals(id)) guard(m, () -> m.onMobDeath(e.getEntity()));
        }
    }

    /** Das Wasser der Flut soll stehen, nicht aus dem Saal laufen. */
    @EventHandler(ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) {
        for (Mechanic m : running.values()) if (m instanceof Flut f && f.contains(e.getBlock())) e.setCancelled(true);
    }
}
