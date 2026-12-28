package de.dungeoncrawler.ability;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.bedrock.Bedrock;
import de.dungeoncrawler.gear.Gear;
import de.dungeoncrawler.gear.GearType;
import de.dungeoncrawler.gui.GearMenu;
import de.dungeoncrawler.potion.TonicManager;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/** Rechtsklick mit Heiltrank, Trankgürtel, Artefakt oder Ausrüstungs-Item. */
public final class AbilityListener implements Listener {
    private final DungeonCrawler plugin;

    public AbilityListener(DungeonCrawler plugin) {
        this.plugin = plugin;
    }

    /**
     * LOWEST, damit das Event schon abgebrochen ist, bevor andere Plugins (z. B. Banknoten/Schecks) es sehen.
     * Plugins mit ignoreCancelled überspringen es dann.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        if (!plugin.dungeon().isActive(p)) return;
        if (e.getHand() != EquipmentSlot.HAND) {
            // Nebenhand (Trankgürtel-Platz 3): nur abbrechen, damit kein anderes Plugin das Item verarbeitet
            if (e.getHand() == EquipmentSlot.OFF_HAND && Gear.isSpecial(p.getInventory().getItemInOffHand(), TonicManager.SPECIAL)) {
                e.setCancelled(true);
            }
            return;
        }
        ItemStack item = p.getInventory().getItemInMainHand();
        if (plugin.arena().locked(p) && Gear.isDungeonItem(item)) { // Duell noch nicht gestartet oder schon entschieden
            e.setCancelled(true);
            return;
        }

        if (Gear.isSpecial(item, "potion")) {
            e.setCancelled(true);
            drinkPotion(p);
            return;
        }
        if (Gear.isSpecial(item, TonicManager.SPECIAL)) {
            e.setCancelled(true);
            plugin.tonics().use(p, plugin.tonics().beltIndex(item, p.getInventory().getHeldItemSlot()));
            return;
        }
        if (Gear.isSpecial(item, "menu")) {
            e.setCancelled(true);
            // Bedrock kennt keine Taste zum Handwechsel: Trankgürtel-Platz 3 über dieses Item
            if (p.isSneaking() && Bedrock.isBedrock(p) && plugin.tonics().isTonic(p.getInventory().getItemInOffHand())) {
                plugin.tonics().use(p, 2);
                return;
            }
            if (plugin.arena().inDuel(p)) { // sonst ließen sich mitten im Kampf Artefakte ohne Abklingzeit einwechseln
                de.dungeoncrawler.hud.HudTask.notice(p, "<gray>Ausrüstung wechseln geht im Duell nicht.");
                return;
            }
            new GearMenu(plugin, p).open();
            return;
        }
        Gear g = Gear.read(item, plugin.catalog());
        if (g == null || g.def.type() != GearType.ARTIFACT) return;
        e.setCancelled(true);

        NamespacedKey key = Gear.cooldownKey(g.def.id());
        if (p.getCooldown(key) > 0) {
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.5f, 0.6f);
            return;
        }
        if (plugin.abilities().activate(p, g)) {
            double seconds = plugin.catalog().artifactCooldown(g.def.id()) * plugin.dungeon().cooldownFactor(p);
            p.setCooldown(key, (int) Math.round(seconds * 20));
        }
    }

    private void drinkPotion(Player p) {
        NamespacedKey key = Gear.cooldownKey("heiltrank");
        if (p.getCooldown(key) > 0) {
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.5f, 0.6f);
            return;
        }
        double max = plugin.dungeon().maxHealthOf(p);
        double heal = max * plugin.getConfig().getDouble("potion.heal-percent", 45) / 100.0;
        p.setHealth(Math.min(max, p.getHealth() + heal));
        p.setFireTicks(0);
        p.playSound(p.getLocation(), Sound.ENTITY_GENERIC_DRINK, 1f, 1f);
        p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 1.8, 0), 5, 0.4, 0.3, 0.4);
        p.setCooldown(key, plugin.getConfig().getInt("potion.cooldown-seconds", 25) * 20);
    }
}
