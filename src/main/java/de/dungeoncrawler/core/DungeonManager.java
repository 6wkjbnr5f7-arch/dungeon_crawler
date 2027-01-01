package de.dungeoncrawler.core;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.arena.NpcFighter;
import de.dungeoncrawler.bedrock.Bedrock;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.gear.Catalog;
import de.dungeoncrawler.gear.Ench;
import de.dungeoncrawler.gear.Gear;
import de.dungeoncrawler.gear.GearType;
import de.dungeoncrawler.gear.ItemDef;
import de.dungeoncrawler.gui.Menu;
import de.dungeoncrawler.util.Serial;
import de.dungeoncrawler.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;

import java.time.Duration;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Schaltet den Dungeon-Modus beim Betreten/Verlassen der Dungeon-Welten um,
 * verwaltet feste Slots, Lebenspunkte, Stufen und Kristalle.
 */
public final class DungeonManager implements Listener {
    public static final int SLOT_MELEE = 0, SLOT_RANGED = 1, SLOT_ART = 2, SLOT_POTION = 5, SLOT_TONIC = 6, SLOT_TONIC2 = 7, SLOT_MENU = 8, SLOT_ARROWS = 9;

    private final DungeonCrawler plugin;
    private final Set<UUID> active = new HashSet<>();
    private final Set<String> worlds = new LinkedHashSet<>();
    private final Random random = new Random();

    private double maxHealth;
    private boolean naturalRegen, disableHunger, lockInventory, protectWorld;

    public DungeonManager(DungeonCrawler plugin) {
        this.plugin = plugin;
    }

    public void loadSettings() {
        var c = plugin.getConfig();
        worlds.clear();
        for (String w : c.getStringList("worlds")) worlds.add(w.toLowerCase());
        maxHealth = Math.max(1, c.getDouble("player.max-health", 100));
        naturalRegen = c.getBoolean("player.natural-regeneration", false);
        disableHunger = c.getBoolean("player.disable-hunger", true);
        lockInventory = c.getBoolean("player.lock-inventory", true);
        protectWorld = c.getBoolean("player.protect-world", true);
    }

    public Set<String> worlds() {
        return worlds;
    }

    public boolean isDungeonWorld(World w) {
        return w != null && worlds.contains(w.getName().toLowerCase());
    }

    public boolean isActive(Player p) {
        return active.contains(p.getUniqueId());
    }

    public Set<UUID> activePlayers() {
        return active;
    }

    public boolean isBuilding(Player p) {
        return profile(p).building;
    }

    public Profile profile(Player p) {
        return plugin.profiles().get(p.getUniqueId());
    }

    // ------------------------------------------------------------ Lager

    public Location camp() {
        Location l = Serial.location(plugin.getConfig().getString("camp", ""));
        if (l != null) return l;
        for (String name : worlds) {
            for (World w : Bukkit.getWorlds()) if (w.getName().equalsIgnoreCase(name)) return w.getSpawnLocation();
        }
        return null;
    }

    public void setCamp(Location l) {
        plugin.getConfig().set("camp", Serial.location(l));
        plugin.saveConfig();
    }

    // ------------------------------------------------------------ Betreten / Verlassen

    /** Prüft Welt + Baumodus und schaltet den Modus passend um. */
    public void refresh(Player p) {
        boolean should = isDungeonWorld(p.getWorld()) && !isBuilding(p);
        if (should && !isActive(p)) enter(p);
        else if (!should && (isActive(p) || profile(p).inDungeon)) leave(p, !isDungeonWorld(p.getWorld()));
        else if (!should) cleanInventory(p);
    }

    public void enter(Player p) {
        Profile prof = profile(p);
        if (!prof.inDungeon) {
            // normalen Zustand sichern
            prof.backupInventory = withoutDungeonItems(p.getInventory().getContents());
            prof.backupHealth = p.getHealth();
            prof.backupFood = p.getFoodLevel();
            prof.backupSaturation = p.getSaturation();
            prof.backupLevel = p.getLevel();
            prof.backupExp = p.getExp();
            prof.backupHealthScaled = p.isHealthScaled();
            prof.backupHealthScale = p.getHealthScale();
            prof.inDungeon = true;
        }
        ensureStarterGear(prof);
        plugin.profiles().save(prof);
        active.add(p.getUniqueId());

        applyLoadout(p);
        p.setHealthScaled(true);
        p.setHealthScale(20);
        p.setHealth(maxHealthOf(p));
        p.setFoodLevel(20);
        p.setSaturation(5);
        p.setLevel(0);
        p.setExp(0);
        p.setFireTicks(0);
        plugin.pack().send(p);
        de.dungeoncrawler.util.Titles.show(p, "<gold>Dungeon", "<gray>Viel Glück, Abenteurer!", 300, 1500, 500);
    }

    public void leave(Player p, boolean removePack) {
        Profile prof = profile(p);
        boolean wasActive = active.remove(p.getUniqueId());
        plugin.missions().onLeave(p);
        plugin.arena().onLeave(p);
        plugin.abilities().cleanup(p);
        plugin.tonics().cleanup(p);
        if (!wasActive && !prof.inDungeon) return;

        removeModifier(p, Attribute.MAX_HEALTH, Keys.MOD_HEALTH);
        removeModifier(p, Attribute.MOVEMENT_SPEED, Keys.MOD_SPEED);
        p.getInventory().clear();
        if (prof.inDungeon) {
            if (prof.backupInventory != null) p.getInventory().setContents(withoutDungeonItems(prof.backupInventory));
            p.setHealthScaled(prof.backupHealthScaled);
            p.setHealthScale(Math.max(1, prof.backupHealthScale));
            AttributeInstance mh = p.getAttribute(Attribute.MAX_HEALTH);
            double max = mh == null ? 20 : mh.getValue();
            if (!p.isDead()) p.setHealth(Math.max(1, Math.min(max, prof.backupHealth)));
            p.setFoodLevel(prof.backupFood);
            p.setSaturation(prof.backupSaturation);
            p.setLevel(prof.backupLevel);
            p.setExp(prof.backupExp);
        }
        // Spielerdatei sofort schreiben, bevor die Sicherung verfällt. Sonst stünde nach einem Absturz noch die
        // Dungeon-Ausrüstung in der Spielerdatei und würde beim nächsten Betreten als normales Inventar gesichert.
        p.saveData();
        ItemStack[] restored = prof.backupInventory;
        prof.inDungeon = false;
        prof.backupInventory = null;
        plugin.profiles().save(prof);
        if (removePack) plugin.pack().remove(p);
        recheckInventory(p, restored);
    }

    /**
     * Inventar-Plugins mit eigenem Inventar pro Welt oder Spielmodus (z. B. Multiverse-Inventories) laden ihren Stand
     * erst nach uns. Steckt darin noch Dungeon-Ausrüstung, kommt sie wieder heraus; bleibt dann nichts übrig,
     * gilt das gesicherte normale Inventar ({@code fallback}, darf null sein).
     */
    private void recheckInventory(Player p, ItemStack[] fallback) {
        if (!plugin.isEnabled()) return; // beim Herunterfahren lassen sich keine Aufgaben mehr planen
        for (long delay : new long[]{1L, 20L}) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!p.isOnline() || isActive(p) || !cleanInventory(p) || fallback == null) return;
                for (ItemStack it : p.getInventory().getContents()) if (it != null && !it.getType().isAir()) return;
                p.getInventory().setContents(withoutDungeonItems(fallback));
            }, delay);
        }
    }

    /** Entfernt Dungeon-Items, die außerhalb des Dungeon-Modus im Inventar liegen (Reste früherer Versionen). @return true, wenn etwas dabei war */
    private boolean cleanInventory(Player p) {
        ItemStack[] contents = p.getInventory().getContents();
        ItemStack[] clean = withoutDungeonItems(contents);
        if (clean == contents) return false;
        p.getInventory().setContents(clean);
        return true;
    }

    /**
     * Normales Inventar ohne Dungeon-Items. Diese sind immer nur Anzeige-Kopien, die echte Ausrüstung liegt im Profil,
     * es geht also nichts verloren. Ohne Fund kommt dasselbe Array zurück.
     */
    static ItemStack[] withoutDungeonItems(ItemStack[] contents) {
        ItemStack[] out = null;
        for (int i = 0; i < contents.length; i++) {
            if (!Gear.isDungeonItem(contents[i])) continue;
            if (out == null) out = contents.clone();
            out[i] = null;
        }
        if (out == null) return contents;
        // Bis 1.6.0 waren die Dungeon-Pfeile nicht markiert: neben dem Menü-Item gehören sie zur Dungeon-Hotbar
        if (contents.length > SLOT_ARROWS && Gear.isSpecial(contents[SLOT_MENU], "menu")
                && contents[SLOT_ARROWS] != null && contents[SLOT_ARROWS].getType() == Material.ARROW) out[SLOT_ARROWS] = null;
        return out;
    }

    public void toggleBuild(Player p) {
        Profile prof = profile(p);
        prof.building = !prof.building;
        refresh(p);
        plugin.profiles().save(prof);
        Text.send(p, isBuilding(p) ? "<yellow>Baumodus an.</yellow> Normales Inventar, Dungeon-Regeln aus."
                : "<green>Baumodus aus.</green> Dungeon-Modus wieder aktiv (falls in Dungeon-Welt).");
    }

    // ------------------------------------------------------------ Ausrüstung

    private void ensureStarterGear(Profile prof) {
        boolean empty = prof.melee == null && prof.ranged == null && prof.armor == null && prof.stash.isEmpty()
                && prof.artifacts[0] == null && prof.artifacts[1] == null && prof.artifacts[2] == null;
        if (!empty) return;
        Catalog c = plugin.catalog();
        prof.melee = make(c.get(c.starterMelee()), 1);
        prof.ranged = make(c.get(c.starterRanged()), 1);
        prof.armor = make(c.get(c.starterArmor()), 1);
        List<String> arts = c.starterArtifacts();
        for (int i = 0; i < Math.min(Profile.ARTIFACT_SLOTS, arts.size()); i++) prof.artifacts[i] = make(c.get(arts.get(i)), 1);
        prof.dirty = true;
    }

    public ItemStack make(ItemDef def, int power) {
        if (def == null) return null;
        return Gear.roll(def, power, random).toItem(plugin.catalog());
    }

    /** Baut Hotbar und Rüstung aus dem Profil neu auf und aktualisiert Werte. */
    public void applyLoadout(Player p) {
        if (!isActive(p)) return;
        Profile prof = profile(p);
        PlayerInventory inv = p.getInventory();
        inv.clear();
        inv.setItem(SLOT_MELEE, rebuild(prof.melee));
        inv.setItem(SLOT_RANGED, rebuild(prof.ranged));
        for (int i = 0; i < Profile.ARTIFACT_SLOTS; i++) inv.setItem(SLOT_ART + i, rebuild(prof.artifacts[i]));
        inv.setItem(SLOT_POTION, potionItem());
        plugin.tonics().refreshSlot(p);
        inv.setItem(SLOT_MENU, menuItem(p));
        inv.setItem(SLOT_ARROWS, arrowItem());
        inv.setChestplate(rebuild(prof.armor));
        // Ganzes Set anzeigen: Helm, Hose und Stiefel im Look der Rüstung (config: player.full-armor-set)
        Gear armor = Gear.read(prof.armor, plugin.catalog());
        if (armor != null && plugin.getConfig().getBoolean("player.full-armor-set", true)) {
            inv.setHelmet(Gear.armorPiece(armor.def, org.bukkit.inventory.EquipmentSlot.HEAD));
            inv.setLeggings(Gear.armorPiece(armor.def, org.bukkit.inventory.EquipmentSlot.LEGS));
            inv.setBoots(Gear.armorPiece(armor.def, org.bukkit.inventory.EquipmentSlot.FEET));
        }
        updateStats(p);
    }

    /** Baut ein gespeichertes Item mit aktuellen Werten (Lore, Abklingzeiten) neu. */
    private ItemStack rebuild(ItemStack stored) {
        Gear g = Gear.read(stored, plugin.catalog());
        return g == null ? stored : g.toItem(plugin.catalog());
    }

    /** Ausgerüstetes Teil eines Spielers oder Arena-NPCs. */
    public Gear gear(LivingEntity e, GearType type) {
        if (!(e instanceof Player p)) {
            NpcFighter npc = plugin.arena().npc(e);
            return npc == null ? null : npc.gear(type);
        }
        Profile prof = profile(p);
        return switch (type) {
            case MELEE -> Gear.read(prof.melee, plugin.catalog());
            case RANGED -> Gear.read(prof.ranged, plugin.catalog());
            case ARMOR -> Gear.read(prof.armor, plugin.catalog());
            case ARTIFACT -> null;
        };
    }

    public int enchantLevel(LivingEntity p, GearType type, Ench e) {
        Gear g = gear(p, type);
        return g == null ? 0 : g.level(e);
    }

    /** Werte aus der Rüstung: maximales Leben und Tempo. Gilt für Spieler und Arena-NPCs. */
    public void updateStats(LivingEntity p) {
        int vit = enchantLevel(p, GearType.ARMOR, Ench.VITALITAET);
        int spd = enchantLevel(p, GearType.ARMOR, Ench.SCHNELLIGKEIT);
        double target = maxHealth * (1 + vit * Ench.VITALITAET.perLevel / 100.0);
        setModifier(p, Attribute.MAX_HEALTH, Keys.MOD_HEALTH, target - 20.0, AttributeModifier.Operation.ADD_NUMBER);
        setModifier(p, Attribute.MOVEMENT_SPEED, Keys.MOD_SPEED, spd * Ench.SCHNELLIGKEIT.perLevel / 100.0,
                AttributeModifier.Operation.ADD_SCALAR);
        if (p.getHealth() > maxHealthOf(p)) p.setHealth(maxHealthOf(p));
    }

    public double maxHealthOf(LivingEntity p) {
        AttributeInstance a = p.getAttribute(Attribute.MAX_HEALTH);
        return a == null ? 20 : a.getValue();
    }

    public double armorReduction(LivingEntity p) {
        Gear g = gear(p, GearType.ARMOR);
        return g == null ? 0 : g.armorPercent() / 100.0;
    }

    public double cooldownFactor(LivingEntity p) {
        return Math.max(0.3, 1 - enchantLevel(p, GearType.ARMOR, Ench.ABKLINGEN) * Ench.ABKLINGEN.perLevel / 100.0);
    }

    private static void setModifier(LivingEntity p, Attribute attr, org.bukkit.NamespacedKey key, double value,
                                    AttributeModifier.Operation op) {
        AttributeInstance inst = p.getAttribute(attr);
        if (inst == null) return;
        inst.removeModifier(key);
        if (value != 0) inst.addModifier(new AttributeModifier(key, value, op));
    }

    private static void removeModifier(Player p, Attribute attr, org.bukkit.NamespacedKey key) {
        AttributeInstance inst = p.getAttribute(attr);
        if (inst != null) inst.removeModifier(key);
    }

    public ItemStack potionItem() {
        int heal = plugin.getConfig().getInt("potion.heal-percent", 45);
        int cd = plugin.getConfig().getInt("potion.cooldown-seconds", 25);
        ItemStack it = Gear.special(Gear.BASE, "dungeon:heiltrank", "potion", "<#ff5a6e>Heiltrank",
                List.of("<gray>Heilt <white>" + heal + "%</white> deines Lebens.", "<gray>Abklingzeit: <white>" + cd + "s",
                        "", "<dark_gray>Rechtsklick zum Trinken"));
        var meta = it.getItemMeta();
        var comp = meta.getUseCooldown();
        comp.setCooldownSeconds(cd);
        comp.setCooldownGroup(Gear.cooldownKey("heiltrank"));
        meta.setUseCooldown(comp);
        it.setItemMeta(meta);
        return it;
    }

    public ItemStack menuItem(Player p) {
        List<String> lore = Bedrock.isBedrock(p)
                ? List.of("<gray>Benutzen: Ausrüstung & Lager öffnen", "<gray>Schleichen + Benutzen: Trank in der Nebenhand trinken")
                : List.of("<gray>Rechtsklick: Ausrüstung & Lager öffnen");
        return Gear.special(Gear.BASE, "minecraft:bundle", "menu", "<gold>Ausrüstung", lore);
    }

    /** Pfeilvorrat für Bogen und Armbrust, markiert wie alle Dungeon-Items. */
    public ItemStack arrowItem() {
        ItemStack it = new ItemStack(Material.ARROW, 64);
        var meta = it.getItemMeta();
        meta.getPersistentDataContainer().set(Keys.SPECIAL, PersistentDataType.STRING, "arrows");
        it.setItemMeta(meta);
        return it;
    }

    // ------------------------------------------------------------ Fortschritt

    public void addCrystals(Player p, long amount) {
        Profile prof = profile(p);
        prof.crystals = Math.max(0, prof.crystals + amount);
        prof.dirty = true;
    }

    public int xpNeeded(int level) {
        return plugin.getConfig().getInt("leveling.base", 60) + level * plugin.getConfig().getInt("leveling.per-level", 30);
    }

    public void addXp(Player p, int amount) {
        Profile prof = profile(p);
        prof.xp += amount;
        boolean up = false;
        while (prof.xp >= xpNeeded(prof.level)) {
            prof.xp -= xpNeeded(prof.level);
            prof.level++;
            prof.points += plugin.getConfig().getInt("leveling.points-per-level", 1);
            up = true;
        }
        prof.dirty = true;
        if (up) {
            de.dungeoncrawler.util.Titles.show(p, "<gold>Stufe " + prof.level, "<aqua>+ Verzauberungspunkt", 200, 1500, 400);
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.1f);
            Text.send(p, "Stufe <gold>" + prof.level + "</gold> erreicht! Verzauberungspunkte: <aqua>" + prof.points);
        }
    }

    // ------------------------------------------------------------ Events

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Player p = e.getPlayer();
            if (!p.isOnline()) return;
            // Ohne Admin-Recht ließe sich ein gespeicherter Baumodus nicht mehr ausschalten
            if (isBuilding(p) && !p.hasPermission("dungeoncrawler.admin")) {
                profile(p).building = false;
                profile(p).dirty = true;
            }
            refresh(p);
            if (isBuilding(p) && isDungeonWorld(p.getWorld())) {
                Text.send(p, "<yellow>Baumodus ist noch an.</yellow> <gray>Ausschalten mit /dc bauen");
            }
        }, 5L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (e.getPlayer().isOnline()) plugin.gifts().notifyOnJoin(e.getPlayer());
        }, 60L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        plugin.missions().onLeave(p);
        plugin.arena().onLeave(p);
        plugin.abilities().cleanup(p);
        plugin.tonics().cleanup(p);
        active.remove(p.getUniqueId());
        // inDungeon und building bleiben gesetzt: beim nächsten Login wird der Zustand korrekt wiederhergestellt
        plugin.profiles().unload(p.getUniqueId());
    }

    /**
     * Verlassen vor allen anderen Plugins, Betreten nach allen anderen: So sehen Plugins mit eigenem Inventar pro Welt
     * (z. B. Multiverse-Inventories) immer nur das normale Inventar und speichern nie die Dungeon-Ausrüstung.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onWorldLeave(PlayerChangedWorldEvent e) {
        Player p = e.getPlayer();
        if (!isDungeonWorld(p.getWorld()) || isBuilding(p)) refresh(p);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldEnter(PlayerChangedWorldEvent e) {
        refresh(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameMode(PlayerGameModeChangeEvent e) {
        if (!isActive(e.getPlayer())) recheckInventory(e.getPlayer(), null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent e) {
        if (disableHunger && e.getEntity() instanceof Player p && isActive(p)) {
            e.setCancelled(true);
            p.setFoodLevel(20);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onRegen(EntityRegainHealthEvent e) {
        if (naturalRegen || !(e.getEntity() instanceof Player p) || !isActive(p)) return;
        var r = e.getRegainReason();
        if (r == EntityRegainHealthEvent.RegainReason.SATIATED || r == EntityRegainHealthEvent.RegainReason.REGEN) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !isActive(p) || !lockInventory) return;
        if (e.getView().getTopInventory().getHolder() instanceof Menu) return; // Menüs regeln das selbst
        e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDrag(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player p && isActive(p) && lockInventory) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (isActive(e.getPlayer()) && lockInventory) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        if (!isActive(e.getPlayer())) return;
        // Taste "Hand wechseln" (F) trinkt den dritten Trank aus dem Gürtel (Nebenhand)
        e.setCancelled(true);
        if (plugin.arena().locked(e.getPlayer())) return;
        if (plugin.tonics().isTonic(e.getPlayer().getInventory().getItemInOffHand())) plugin.tonics().use(e.getPlayer(), 2);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (protectWorld && isActive(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (protectWorld && isActive(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) {
        if (!isActive(e.getPlayer())) return;
        e.setKeepInventory(true);
        e.getDrops().clear();
        e.setKeepLevel(true);
        e.setDroppedExp(0);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        if (!isActive(p)) return;
        Location camp = camp();
        if (camp != null) e.setRespawnLocation(camp);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline()) return;
            refresh(p);
            if (isActive(p)) {
                applyLoadout(p);
                p.setHealth(maxHealthOf(p));
            }
        });
    }

    public void sendActionTitle(Player p, String title, String sub) {
        de.dungeoncrawler.util.Titles.show(p, title, sub, 200, 1800, 400);
    }
}
