package de.dungeoncrawler.hud;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.bedrock.Bedrock;
import de.dungeoncrawler.boss.ActiveMob;
import de.dungeoncrawler.core.Keys;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Lebensleisten über Mobs und Spielern im Dungeon: ein Text-Display pro Ziel mit einer Leiste aus der Pack-Schrift
 * dungeon:bar (21 Stufen). Die Displays sind keine Passagiere (sonst scheitern Teleports), sondern folgen alle
 * 2 Ticks mit Interpolation. Der Text wird nur neu gesetzt, wenn sich das Leben geändert hat. Die Sichtweite ist
 * begrenzt, und Spieler sehen ihre eigene Leiste nicht.
 */
public final class HealthBars implements Listener {
    private static final Key FONT = Key.key("dungeon", "bar");
    private static final char MOB = '', PLAYER = '', ELITE = '';
    private static final int STAGES = 21;

    private static final class Bar {
        final LivingEntity target;
        final TextDisplay display;
        final char base;
        final boolean player;
        double lastHp = -1, lastMax = -1;
        boolean lastHidden;
        /** Zweite Leiste ohne Pack-Schrift, nur für Bedrock-Spieler (null, solange keiner in der Nähe war). */
        TextDisplay bedrock;
        final Set<UUID> bedrockViewers = new HashSet<>();
        /** Text für die Bedrock-Leiste. */
        Component plain = Component.empty();

        Bar(LivingEntity target, TextDisplay display, char base, boolean player) {
            this.target = target;
            this.display = display;
            this.base = base;
            this.player = player;
        }
    }

    private final DungeonCrawler plugin;
    private final Map<UUID, Bar> bars = new HashMap<>();
    private final Set<UUID> pending = new HashSet<>();

    private boolean enabled, mobs, players, bosses, onlyDamaged, mobNumbers, playerNumbers;
    private float viewRange, scale;
    private Set<String> exclude = Set.of();
    private int ticks;

    public HealthBars(DungeonCrawler plugin) {
        this.plugin = plugin;
    }

    public void load() {
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("healthbars");
        if (c == null) c = new org.bukkit.configuration.MemoryConfiguration();
        enabled = c.getBoolean("enabled", true);
        mobs = c.getBoolean("mobs", true);
        players = c.getBoolean("players", true);
        bosses = c.getBoolean("bosses", false);
        onlyDamaged = c.getBoolean("only-after-damage", false);
        mobNumbers = c.getBoolean("mob-numbers", false);
        playerNumbers = c.getBoolean("player-numbers", true);
        viewRange = (float) Math.max(4, c.getDouble("view-distance", 24));
        scale = (float) Math.max(0.2, c.getDouble("scale", 0.9));
        Set<String> ex = new HashSet<>();
        for (String s : c.getStringList("exclude")) ex.add(s.toLowerCase(Locale.ROOT));
        exclude = ex;
        clear(); // Einstellungen gelten sofort, Leisten werden neu angelegt
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 2L, 2L);
    }

    // ------------------------------------------------------------ Wer bekommt eine Leiste?

    private boolean eligibleMob(Entity e) {
        if (!enabled || !mobs || !(e instanceof LivingEntity le) || e instanceof Player || e instanceof ArmorStand) return false;
        if (le.isDead() || !plugin.dungeon().isDungeonWorld(e.getWorld())) return false;
        if (Keys.str(e, Keys.SHOP) != null || Keys.str(e, Keys.SUMMON) != null) return false;
        String custom = Keys.str(e, Keys.CUSTOM);
        if (custom == null && !(e instanceof Enemy)) return false;
        if (custom != null && exclude.contains(custom.toLowerCase(Locale.ROOT))) return false;
        if (custom == null && exclude.contains(e.getType().name().toLowerCase(Locale.ROOT))) return false;
        return bosses || Keys.str(e, Keys.BOSS) == null;
    }

    private void trackLater(Entity e) {
        if (bars.containsKey(e.getUniqueId()) || !pending.add(e.getUniqueId())) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            pending.remove(e.getUniqueId());
            if (e.isValid() && eligibleMob(e)) create((LivingEntity) e, false);
        });
    }

    private void create(LivingEntity target, boolean player) {
        if (bars.containsKey(target.getUniqueId())) return;
        char base = player ? PLAYER : Keys.str(target, Keys.CUSTOM) != null ? ELITE : MOB;
        TextDisplay d = spawnDisplay(target, player, t -> {});
        if (target instanceof Player p) p.hideEntity(plugin, d); // die eigene Leiste nicht sehen
        Bar bar = new Bar(target, d, base, player);
        bars.put(target.getUniqueId(), bar);
        update(bar);
        showToBedrock(bar);
    }

    private TextDisplay spawnDisplay(LivingEntity target, boolean player, java.util.function.Consumer<TextDisplay> extra) {
        return target.getWorld().spawn(anchor(target, player), TextDisplay.class, t -> {
            t.setPersistent(false);
            t.setBillboard(Display.Billboard.CENTER);
            t.setViewRange(viewRange / 64f);
            t.setTeleportDuration(2);
            t.setShadowed(false);
            t.setSeeThrough(false);
            t.setDefaultBackground(false);
            t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            t.setBrightness(new Display.Brightness(15, 15));
            t.setAlignment(TextDisplay.TextAlignment.CENTER);
            t.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(),
                    new Vector3f(scale, scale, scale), new AxisAngle4f()));
            t.text(Component.empty());
            t.getPersistentDataContainer().set(Keys.HEALTHBAR, PersistentDataType.STRING, target.getUniqueId().toString());
            extra.accept(t);
        });
    }

    /**
     * Bedrock-Spieler sehen statt der Leiste aus der Pack-Schrift (dort nur ein leeres Kästchen) eine aus farbigen
     * Strichen. Das zweite Display entsteht erst, wenn ein Bedrock-Spieler in der Welt ist.
     */
    private void showToBedrock(Bar b) {
        for (Player p : b.target.getWorld().getPlayers()) {
            if (!Bedrock.isBedrock(p) || !b.bedrockViewers.add(p.getUniqueId())) continue;
            p.hideEntity(plugin, b.display);
            if (p == b.target) continue;
            if (b.bedrock == null) {
                b.bedrock = spawnDisplay(b.target, b.player, t -> {
                    t.setVisibleByDefault(false);
                    t.text(b.plain);
                });
            }
            p.showEntity(plugin, b.bedrock);
        }
        b.bedrockViewers.removeIf(id -> Bukkit.getPlayer(id) == null);
    }

    /** Leiste aus 20 Strichen, z. B. „||||||||||||“ grün und der Rest dunkelgrau. */
    private static Component plainBar(Bar b, double fraction) {
        int full = (int) Math.round(fraction * 20);
        if (fraction > 0 && full == 0) full = 1;
        NamedTextColor c = b.player ? NamedTextColor.GREEN : b.base == ELITE ? NamedTextColor.GOLD : NamedTextColor.RED;
        return Component.text().append(Component.text("|".repeat(full), c))
                .append(Component.text("|".repeat(20 - full), NamedTextColor.DARK_GRAY)).build();
    }

    private static void discard(Bar b) {
        b.display.remove();
        if (b.bedrock != null) b.bedrock.remove();
    }

    /** Position über dem Kopf (über dem Namen, falls sichtbar; bei Block-Modellen über dem Modell). */
    private Location anchor(LivingEntity e, boolean player) {
        double h = e.getHeight();
        ActiveMob am = plugin.mobs().get(e);
        if (am != null && am.model != null) h = Math.max(h, am.model.height());
        if (player || e.isCustomNameVisible()) h += 0.3;
        return e.getLocation().add(0, h + 0.3, 0);
    }

    // ------------------------------------------------------------ Aktualisieren

    private void tick() {
        if (!enabled) return;
        ticks += 2;
        if (players && ticks % 20 == 0) {
            for (UUID id : plugin.dungeon().activePlayers()) {
                Player p = Bukkit.getPlayer(id);
                if (p != null && !p.isDead() && !bars.containsKey(id)) create(p, true);
            }
        }
        if (players && ticks % 20 == 0) {
            for (LivingEntity npc : plugin.arena().npcBodies()) if (!bars.containsKey(npc.getUniqueId())) create(npc, true);
        }
        Iterator<Bar> it = bars.values().iterator();
        while (it.hasNext()) {
            Bar b = it.next();
            boolean gone = !b.target.isValid() || b.target.isDead() || !b.display.isValid()
                    || !b.target.getWorld().equals(b.display.getWorld())
                    || (b.target instanceof Player p && (!p.isOnline() || !plugin.dungeon().isActive(p)));
            if (gone) {
                discard(b);
                it.remove();
                continue;
            }
            Location to = anchor(b.target, b.player);
            if (to.distanceSquared(b.display.getLocation()) > 0.0004) {
                b.display.teleport(to);
                if (b.bedrock != null) b.bedrock.teleport(to);
            }
            if (ticks % 20 == 0) showToBedrock(b);
            update(b);
        }
    }

    private void update(Bar b) {
        AttributeInstance a = b.target.getAttribute(Attribute.MAX_HEALTH);
        double max = a == null ? 20 : a.getValue();
        double hp = Math.max(0, Math.min(max, b.target.getHealth() + b.target.getAbsorptionAmount()));
        ActiveMob am = plugin.mobs().get(b.target);
        boolean hidden = (b.target.isInvisible() && (am == null || am.model == null))
                || (!b.player && onlyDamaged && hp >= max);
        if (hp == b.lastHp && max == b.lastMax && hidden == b.lastHidden) return;
        b.lastHp = hp;
        b.lastMax = max;
        b.lastHidden = hidden;
        if (hidden) {
            setText(b, Component.empty(), Component.empty());
            return;
        }
        int stage = (int) Math.round(hp / max * (STAGES - 1));
        if (hp > 0 && stage == 0) stage = 1;
        Component bar = Component.text(String.valueOf((char) (b.base + stage))).font(FONT)
                .color(NamedTextColor.WHITE).shadowColor(ShadowColor.none());
        Component plain = plainBar(b, max <= 0 ? 0 : hp / max);
        boolean numbers = b.player ? playerNumbers : mobNumbers;
        if (numbers) {
            // Spieler haben im Dungeon 100 statt 20 Leben: Anzeige wie in der Lebenskugel
            String n = (long) Math.ceil(hp) + " / " + (long) Math.ceil(max);
            Component line = Component.text().append(Component.text(n, NamedTextColor.WHITE)).append(Component.newline()).build();
            bar = line.append(bar);
            plain = line.append(plain);
        }
        setText(b, bar, plain);
    }

    private static void setText(Bar b, Component java, Component bedrock) {
        b.display.text(java);
        b.plain = bedrock;
        if (b.bedrock != null) b.bedrock.text(bedrock);
    }

    // ------------------------------------------------------------ Events

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        if (!onlyDamaged && eligibleMob(e.getEntity())) trackLater(e.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        // Vorhandene Leisten aktualisiert der Takt alle 2 Ticks; hier nur neue Ziele anlegen
        if (!bars.containsKey(e.getEntity().getUniqueId()) && eligibleMob(e.getEntity())) {
            trackLater(e.getEntity());
        }
    }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        remove(e.getEntity().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        remove(e.getPlayer().getUniqueId());
    }

    private void remove(UUID id) {
        Bar b = bars.remove(id);
        if (b != null) discard(b);
    }

    /** Alle Leisten entfernen (Reload, Plugin-Stopp). */
    public void clear() {
        for (Bar b : bars.values()) discard(b);
        bars.clear();
        // Reste nach einem Absturz (Displays sind nicht persistent, aber sicher ist sicher)
        for (var w : Bukkit.getWorlds()) {
            for (TextDisplay t : w.getEntitiesByClass(TextDisplay.class)) {
                if (t.getPersistentDataContainer().has(Keys.HEALTHBAR)) t.remove();
            }
        }
        if (enabled && mobs && !onlyDamaged) {
            for (var w : Bukkit.getWorlds()) {
                if (!plugin.dungeon().isDungeonWorld(w)) continue;
                for (LivingEntity le : w.getLivingEntities()) if (eligibleMob(le)) trackLater(le);
            }
        }
    }

    public void shutdown() {
        enabled = false;
        for (Bar b : bars.values()) discard(b);
        bars.clear();
    }
}
