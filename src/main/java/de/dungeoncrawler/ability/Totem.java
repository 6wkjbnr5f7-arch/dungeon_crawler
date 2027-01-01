package de.dungeoncrawler.ability;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.gear.Gear;
import de.dungeoncrawler.hud.HudTask;
import de.dungeoncrawler.util.Titles;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Totem der Wiederkehr: steckt es in einem Artefakt-Platz und ist bereit, fängt es tödlichen Schaden ab
 * (wie ein Totem der Unsterblichkeit), heilt auf einen Teil des Lebens und macht kurz unverwundbar.
 * Danach hat es eine lange Abklingzeit. Es löst vor dem Verlust eines Missionslebens aus.
 * <p>
 * Muss VOR dem MissionManager registriert werden: beide hören mit Priorität HIGHEST auf tödlichen Schaden.
 */
public final class Totem implements Listener {
    public static final String ID = "totem_der_wiederkehr";

    private final DungeonCrawler plugin;
    /** Unverwundbar bis (ms). */
    private final Map<UUID, Long> invulnerable = new HashMap<>();

    public Totem(DungeonCrawler plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 10L, 5L);
    }

    public boolean isInvulnerable(Player p) {
        Long until = invulnerable.get(p.getUniqueId());
        return until != null && until > System.currentTimeMillis();
    }

    /** Während der Unverwundbarkeit jeden Schaden abfangen. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onAnyDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !isInvulnerable(p)) return;
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID || e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLethal(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !plugin.dungeon().isActive(p)) return;
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID || e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        if (e.getFinalDamage() < p.getHealth()) return;
        NamespacedKey key = Gear.cooldownKey(ID);
        if (!hasTotem(p) || p.getCooldown(key) > 0 || !plugin.arena().totemAllowed(p)) return;
        e.setCancelled(true);
        ConfigurationSection c = plugin.catalog().artifact(ID);
        double max = plugin.dungeon().maxHealthOf(p);
        p.setHealth(Math.max(1, Math.min(max, max * c.getDouble("heal-percent", 50) / 100.0)));
        p.setFireTicks(0);
        p.setFallDistance(0);
        int seconds = Math.max(0, c.getInt("invulnerable-seconds", 10));
        invulnerable.put(p.getUniqueId(), System.currentTimeMillis() + seconds * 1000L);
        double cd = plugin.catalog().artifactCooldown(ID) * plugin.dungeon().cooldownFactor(p);
        p.setCooldown(key, (int) Math.round(cd * 20));
        Location l = p.getLocation().add(0, 1, 0);
        p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, l, 80, 0.5, 0.9, 0.5, 0.45);
        p.getWorld().playSound(l, Sound.ITEM_TOTEM_USE, 0.9f, 1.1f);
        Titles.show(p, "<gold>Gerettet!", "<yellow>Das Totem der Wiederkehr fängt deinen Fall ab", 100, 1500, 400);
        HudTask.notice(p, "<gold>" + seconds + " Sekunden unverwundbar!", seconds * 1000L);
    }

    private boolean hasTotem(Player p) {
        Profile prof = plugin.dungeon().profile(p);
        for (ItemStack it : prof.artifacts) {
            Gear g = Gear.read(it, plugin.catalog());
            if (g != null && ID.equals(g.def.id())) return true;
        }
        return false;
    }

    private void tick() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Long>> it = invulnerable.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            Player p = Bukkit.getPlayer(e.getKey());
            if (p == null || e.getValue() < now) {
                if (p != null) p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 0.6f, 1.4f);
                it.remove();
                continue;
            }
            p.getWorld().spawnParticle(Particle.WAX_ON, p.getLocation().add(0, 1, 0), 4, 0.4, 0.7, 0.4, 0);
        }
    }

    public void cleanup(Player p) {
        invulnerable.remove(p.getUniqueId());
    }
}
