package de.dungeoncrawler.bedrock;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.core.Keys;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Zeigt Block-Displays der Dungeon-Welten auf Bedrock an. Geyser überspringt Block-Displays komplett, deshalb steht an
 * derselben Stelle ein leeres Text-Display als Stellvertreter, das nur Bedrock-Spieler geschickt bekommen. Der
 * {@link GeyserHook} macht daraus beim Erscheinen eine eigene Bedrock-Entity mit dem Würfel aus dem Bedrock-Pack.
 *
 * Bosse, Artefakte und Händler bleiben unverändert: Alle 2 Ticks wird verglichen, was sich an den Block-Displays geändert hat.
 * Ohne Bedrock-Spieler in der Welt gibt es keine Stellvertreter und keinen Vergleich.
 */
final class BlockShadows implements Listener {
    private static final int INTERVAL = 2;

    private static final class Shadow {
        final BlockDisplay source;
        final TextDisplay display;
        final Set<UUID> shown = new HashSet<>();
        Transformation transformation;
        String material;
        float pitch;
        BlockState state;

        Shadow(BlockDisplay source, TextDisplay display) {
            this.source = source;
            this.display = display;
        }
    }

    private final DungeonCrawler plugin;
    private final Bedrock bedrock;
    private final BlockTable table;
    private final Map<UUID, BlockDisplay> sources = new HashMap<>();
    private final Map<UUID, Shadow> shadows = new HashMap<>();
    /** Zustand je Stellvertreter, wird auch aus Geyser-Threads gelesen. */
    private final Map<UUID, BlockState> states = new ConcurrentHashMap<>();
    private GeyserBridge hook;

    BlockShadows(DungeonCrawler plugin, Bedrock bedrock, BlockTable table) {
        this.plugin = plugin;
        this.bedrock = bedrock;
        this.table = table;
    }

    void start(GeyserBridge hook) {
        this.hook = hook;
        for (World w : Bukkit.getWorlds()) {
            for (TextDisplay t : w.getEntitiesByClass(TextDisplay.class)) if (Keys.str(t, Keys.BEDROCK) != null) t.remove();
            for (BlockDisplay d : w.getEntitiesByClass(BlockDisplay.class)) track(d);
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, INTERVAL, INTERVAL);
    }

    BlockState state(UUID shadow) {
        return states.get(shadow);
    }

    int count() {
        return shadows.size();
    }

    // ------------------------------------------------------------ Block-Displays merken

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAdd(EntityAddToWorldEvent e) {
        if (e.getEntity() instanceof BlockDisplay d) track(d);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveFromWorldEvent e) {
        if (e.getEntity() instanceof BlockDisplay d) sources.remove(d.getUniqueId());
    }

    private void track(BlockDisplay d) {
        if (plugin.dungeon().isDungeonWorld(d.getWorld())) sources.put(d.getUniqueId(), d);
    }

    /** Displays fremder Plugins nur, wenn das Pack den Block kennt; eigene immer (notfalls als Stein). */
    private boolean visible(BlockDisplay d) {
        if (table.contains(d.getBlock().getMaterial().name())) return true;
        if (d.getBlock().getMaterial().isAir()) return false;
        return d.getPersistentDataContainer().getKeys().stream().anyMatch(k -> Keys.NS.equals(k.getNamespace()));
    }

    // ------------------------------------------------------------ Vergleichen und senden

    private void tick() {
        Map<World, List<Player>> viewers = new HashMap<>();
        if (hook.modelsReady()) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (bedrock.is(p) && plugin.dungeon().isDungeonWorld(p.getWorld())) {
                    viewers.computeIfAbsent(p.getWorld(), k -> new ArrayList<>()).add(p);
                }
            }
        }
        if (viewers.isEmpty() && shadows.isEmpty()) return;

        Iterator<Shadow> it = shadows.values().iterator();
        while (it.hasNext()) {
            Shadow s = it.next();
            if (!s.source.isValid() || !s.display.isValid() || !viewers.containsKey(s.source.getWorld())
                    || s.source.getWorld() != s.display.getWorld() || !visible(s.source)) {
                discard(s);
                it.remove();
            }
        }
        for (BlockDisplay d : sources.values().toArray(new BlockDisplay[0])) {
            List<Player> players = viewers.get(d.getWorld());
            if (players == null || !d.isValid()) continue;
            Shadow s = shadows.get(d.getUniqueId());
            if (s == null) {
                if (!visible(d)) continue;
                s = create(d);
                shadows.put(d.getUniqueId(), s);
            } else {
                follow(s);
                if (refresh(s)) for (Player p : s.display.getTrackedBy()) hook.update(s.display.getUniqueId(), p.getUniqueId(), s.state);
            }
            for (Player p : players) if (s.shown.add(p.getUniqueId())) p.showEntity(plugin, s.display);
        }
    }

    private static Location place(BlockDisplay d) {
        Location l = d.getLocation();
        l.setYaw(0); // die Drehung steckt im BlockState
        l.setPitch(0);
        return l;
    }

    private Shadow create(BlockDisplay d) {
        Shadow[] made = new Shadow[1];
        d.getWorld().spawn(place(d), TextDisplay.class, t -> {
            t.setPersistent(false);
            t.setVisibleByDefault(false);
            t.setTeleportDuration(INTERVAL);
            t.getPersistentDataContainer().set(Keys.BEDROCK, PersistentDataType.STRING, d.getUniqueId().toString());
            made[0] = new Shadow(d, t);
            refresh(made[0]); // vor dem Erscheinen, damit der GeyserHook den Zustand schon kennt
        });
        return made[0];
    }

    private void follow(Shadow s) {
        Location to = place(s.source);
        if (to.distanceSquared(s.display.getLocation()) > 1e-6) s.display.teleport(to);
    }

    /** @return true, wenn sich der Zustand geändert hat */
    private boolean refresh(Shadow s) {
        BlockDisplay d = s.source;
        String material = d.getBlock().getMaterial().name();
        BlockTable.Entry entry = table.get(material);
        Transformation t = d.getTransformation();
        var brightness = d.getBrightness();
        boolean glow = d.isGlowing() || (brightness != null && Math.max(brightness.getBlockLight(), brightness.getSkyLight()) >= 12);
        float yaw = Pose.wrap(d.getLocation().getYaw()), pitch = d.getLocation().getPitch();
        BlockState old = s.state;

        boolean moved = old == null || !t.equals(s.transformation) || pitch != s.pitch || !material.equals(s.material);
        if (!moved && glow == old.glow() && Math.abs(Pose.wrap(yaw - old.yaw())) < 0.5f) return false;
        if (moved) {
            Pose pose = Pose.of(t.getTranslation(), t.getLeftRotation(), t.getScale(), t.getRightRotation(), pitch, entry,
                    old == null ? null : old.pose());
            // Gleiten wie auf Java, mindestens aber bis zum nächsten Vergleich
            float seconds = old == null ? 0 : Math.max(INTERVAL, d.getInterpolationDuration()) / 20f;
            s.state = new BlockState(entry.index(), glow, pose, yaw, old == null ? 1 : old.seq() % BlockState.MAX_SEQ + 1, seconds);
        } else {
            s.state = new BlockState(old.block(), glow, old.pose(), yaw, old.seq(), old.time());
        }
        s.transformation = t;
        s.material = material;
        s.pitch = pitch;
        states.put(s.display.getUniqueId(), s.state);
        return true;
    }

    private void discard(Shadow s) {
        states.remove(s.display.getUniqueId());
        hook.forget(s.display.getUniqueId());
        s.display.remove();
    }

    void forgetPlayer(UUID player) {
        for (Shadow s : shadows.values()) s.shown.remove(player);
    }

    void shutdown() {
        for (Shadow s : shadows.values()) s.display.remove();
        shadows.clear();
        states.clear();
        sources.clear();
    }
}
