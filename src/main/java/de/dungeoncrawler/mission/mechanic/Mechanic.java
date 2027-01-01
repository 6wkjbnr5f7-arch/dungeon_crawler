package de.dungeoncrawler.mission.mechanic;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.boss.Fx;
import de.dungeoncrawler.core.Keys;
import de.dungeoncrawler.hud.HudTask;
import de.dungeoncrawler.mission.MissionRun;
import de.dungeoncrawler.util.Text;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Besonderheit einer Mission. Läuft nur, solange eine Welle gekämpft wird: {@link #tick()} alle {@link #STEP} Ticks,
 * zwischen den Wellen räumt {@link #pause()} alles weg. Positionen sind wie in den Bauplänen relativ zur Mitte.
 */
abstract class Mechanic {
    static final int STEP = 2;

    protected final DungeonCrawler plugin;
    protected final Mechanics mechanics;
    protected final MissionRun run;
    /** Mitte der Struktur auf Standhöhe (Blockmitte). */
    protected final Location center;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final List<BlockDisplay> props = new ArrayList<>();
    boolean active;

    Mechanic(Mechanics mechanics, MissionRun run, Location center) {
        this.mechanics = mechanics;
        this.plugin = mechanics.plugin();
        this.run = run;
        this.center = center;
    }

    /** Eine Welle beginnt. */
    void begin() {}

    abstract void tick();

    /** Welle vorbei: laufende Wirkungen beenden. Requisiten entfernt der Aufrufer. */
    void pause() {}

    void leave(Player p) {}

    void onMobDeath(LivingEntity mob) {}

    /** Faktor auf Schaden, den ein Spieler dieser Mission einem Gegner zufügt. */
    double outgoing(Player p, LivingEntity target) {
        return 1;
    }

    /** Faktor auf Schaden, den ein Gegner einem Spieler dieser Mission zufügt. */
    double incoming(Player p) {
        return 1;
    }

    // ------------------------------------------------------------ Ablauf

    final void step() {
        if (!active) {
            active = true;
            begin();
        }
        tick();
    }

    final void halt() {
        if (!active) return;
        active = false;
        clearProps();
        for (Player p : players()) hideBar(p);
        bars.clear();
        pause();
    }

    final void drop(Player p) {
        hideBar(p);
        bars.remove(p.getUniqueId());
        leave(p);
    }

    private void hideBar(Player p) {
        BossBar b = bars.get(p.getUniqueId());
        if (b != null) p.hideBossBar(b);
    }

    /** Zeit bis zum nächsten Ereignis in Ticks (Vielfaches von {@link #STEP}); in Bosswellen etwas mehr Luft. */
    protected int delay(double seconds) {
        boolean boss = run.def.waves().get(run.wave).boss() != null;
        return (int) (seconds * 20 * mechanics.interval() * (boss ? 1.3 : 1)) / STEP * STEP;
    }

    // ------------------------------------------------------------ Anzeige

    /** Zustandsleiste der Mechanik unter der Missionsleiste. */
    protected void bar(Player p, String text, double progress, BossBar.Color color) {
        BossBar b = bars.get(p.getUniqueId());
        if (b == null) {
            b = BossBar.bossBar(Text.mm(text), 1f, color, BossBar.Overlay.PROGRESS);
            bars.put(p.getUniqueId(), b);
            p.showBossBar(b);
        }
        b.name(Text.mm(text));
        b.progress((float) Math.max(0, Math.min(1, progress)));
        b.color(color);
    }

    protected void bar(String text, double progress, BossBar.Color color) {
        for (Player p : players()) bar(p, text, progress, color);
    }

    protected void say(String text) {
        for (Player p : players()) HudTask.notice(p, text);
    }

    protected void sound(Sound s, float volume, float pitch) {
        for (Player p : players()) p.playSound(p.getLocation(), s, volume, pitch);
    }

    protected static void sound(Location l, Sound s, float volume, float pitch) {
        l.getWorld().playSound(l, s, volume, pitch);
    }

    // ------------------------------------------------------------ Beteiligte

    protected List<Player> players() {
        List<Player> out = new ArrayList<>();
        for (UUID id : run.players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && !p.isDead() && p.getWorld().equals(center.getWorld())) out.add(p);
        }
        return out;
    }

    protected List<LivingEntity> mobs() {
        List<LivingEntity> out = new ArrayList<>();
        for (UUID id : run.mobs) {
            Entity e = Bukkit.getEntity(id);
            if (e instanceof LivingEntity le && le.isValid() && !le.isDead()) out.add(le);
        }
        return out;
    }

    protected static boolean boss(Entity e) {
        return Keys.str(e, Keys.BOSS) != null;
    }

    /** Nah in der Ebene und ungefähr auf derselben Höhe. */
    protected static boolean near(Entity e, Location l, double r) {
        Location a = e.getLocation();
        double dx = a.getX() - l.getX(), dz = a.getZ() - l.getZ();
        return dx * dx + dz * dz <= r * r && Math.abs(a.getY() - l.getY()) < 3.5;
    }

    /** Umgebungsschaden an einem Spieler; Rüstung und Missionsschwierigkeit zählen. 1 sind rund 4 Lebenspunkte. */
    protected void hurt(Player p, double amount) {
        if (p.isDead()) return;
        p.setNoDamageTicks(0);
        p.damage(amount * mechanics.damage() * run.difficulty.mobDamage() * (1 + run.def.power() * 0.015));
    }

    /** Schaden als Anteil der größten Lebenspunkte. Bosse trifft nur ein Fünftel. Der nächste Spieler bekommt den Kill. */
    protected void hurt(LivingEntity mob, double share) {
        AttributeInstance max = mob.getAttribute(Attribute.MAX_HEALTH);
        if (max == null || mob.isDead()) return;
        Player best = null;
        for (Player p : players()) {
            if (best == null || p.getLocation().distanceSquared(mob.getLocation()) < best.getLocation().distanceSquared(mob.getLocation())) best = p;
        }
        if (best != null) mob.setKiller(best);
        mob.setNoDamageTicks(0);
        mob.damage(max.getValue() * share * (boss(mob) ? 0.2 : 1));
    }

    /** Heilt einen Anteil der größten Lebenspunkte. */
    protected void heal(Player p, double share) {
        double max = plugin.dungeon().maxHealthOf(p);
        p.setHealth(Math.min(max, p.getHealth() + max * share));
    }

    // ------------------------------------------------------------ Orte

    protected Location at(double x, double z) {
        return center.clone().add(x, 0, z);
    }

    private static boolean free(Block feet) {
        return feet.isPassable() && !feet.isLiquid() && feet.getRelative(0, 1, 0).isPassable() && !feet.getRelative(0, 1, 0).isLiquid();
    }

    /** Stehplatz in dieser Säule (höchstens einen Block über dem Boden der Struktur) oder null. */
    protected Location floor(double x, double z) {
        Location l = at(x, z);
        World w = l.getWorld();
        for (int dy = 0; dy <= 1; dy++) {
            Block b = w.getBlockAt(l.getBlockX(), l.getBlockY() + dy, l.getBlockZ());
            if (free(b) && b.getRelative(0, -1, 0).getType().isSolid()) return b.getLocation().add(0.5, 0, 0.5);
        }
        return null;
    }

    /** Stehplatz, um den herum auch die Nachbarfelder frei sind. */
    private Location open(double x, double z) {
        Location l = floor(x, z);
        if (l == null) return null;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) if (!free(l.getBlock().getRelative(dx, 0, dz))) return null;
        return l;
    }

    /** Freier Platz möglichst nah an der gewünschten Stelle. */
    protected Location spot(double x, double z) {
        for (int r = 0; r <= 6; r++) {
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    Location l = open(x + dx, z + dz);
                    if (l != null) return l;
                }
        }
        return run.start.clone();
    }

    /** Zufälliger freier Platz im Ring um die Mitte. */
    protected Location randomSpot(double rMin, double rMax) {
        for (int i = 0; i < 40; i++) {
            double a = rnd().nextDouble(Math.PI * 2), d = rnd().nextDouble(rMin, rMax);
            Location l = open(Math.cos(a) * d, Math.sin(a) * d);
            if (l != null) return l;
        }
        return spot(0, rMin);
    }

    /** Mehrere freie Plätze, gleichmäßig im Kreis verteilt, mit zufälliger Drehung. */
    protected List<Location> spotsAround(int count, double r) {
        List<Location> out = new ArrayList<>();
        double turn = rnd().nextDouble(Math.PI * 2);
        for (int i = 0; i < count; i++) {
            double a = turn + Math.PI * 2 * i / count;
            out.add(spot(Math.round(Math.cos(a) * r), Math.round(Math.sin(a) * r)));
        }
        return out;
    }

    protected static ThreadLocalRandom rnd() {
        return ThreadLocalRandom.current();
    }

    // ------------------------------------------------------------ Requisiten

    /** Block-Display bis zum Ende der Welle; Maße in Blöcken, unten mittig auf {@code l}. */
    protected BlockDisplay prop(Location l, Material m, float sx, float sy, float sz) {
        Location at = l.clone();
        at.setYaw(0);
        at.setPitch(0);
        BlockDisplay prop = at.getWorld().spawn(at, BlockDisplay.class, d -> {
            d.setBlock(m.createBlockData());
            d.setPersistent(false);
            d.setTeleportDuration(3);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformationMatrix(box(sx, sy, sz));
            d.getPersistentDataContainer().set(Keys.SUMMON, PersistentDataType.STRING, "model");
        });
        props.add(prop);
        return prop;
    }

    protected static Matrix4f box(float sx, float sy, float sz) {
        return new Matrix4f().translate(-sx / 2, 0, -sz / 2).scale(sx, sy, sz);
    }

    protected static void resize(BlockDisplay d, float sx, float sy, float sz, int ticks) {
        if (!d.isValid()) return;
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(ticks);
        d.setTransformationMatrix(box(sx, sy, sz));
    }

    protected void clearProps() {
        for (BlockDisplay d : props) d.remove();
        props.clear();
    }

    protected void remove(BlockDisplay... ds) {
        for (BlockDisplay d : ds) {
            if (d == null) continue;
            d.remove();
            props.remove(d);
        }
    }

    /** Kreis am Boden, sparsam gezeichnet. */
    protected static void circle(Location l, double r, org.bukkit.Color c) {
        int n = Math.max(12, (int) (r * 6));
        double turn = rnd().nextDouble(1);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * (i + turn) / n;
            Fx.dust(l.clone().add(Math.cos(a) * r, 0.15, Math.sin(a) * r), c, 1.1f, 1, 0);
        }
    }
}
