package de.dungeoncrawler.shop;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.core.Keys;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.gear.Gear;
import de.dungeoncrawler.gear.GearType;
import de.dungeoncrawler.gear.ItemDef;
import de.dungeoncrawler.gui.EnchantMenu;
import de.dungeoncrawler.gui.MissionMenu;
import de.dungeoncrawler.gui.PotionMenu;
import de.dungeoncrawler.gui.ShopMenu;
import de.dungeoncrawler.hud.Glyphs;
import de.dungeoncrawler.util.Text;
import org.bukkit.Location;
import org.bukkit.Registry;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Händler-NPCs, Angebote und Preise. */
public final class ShopManager implements Listener {
    public static final int OFFERS = 3;

    private final DungeonCrawler plugin;
    private final Map<String, ShopDef> shops = new LinkedHashMap<>();
    private final Random random = new Random();

    public ShopManager(DungeonCrawler plugin) {
        this.plugin = plugin;
    }

    public void load(YamlConfiguration y) {
        shops.clear();
        ConfigurationSection sec = y.getConfigurationSection("shops");
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(id);
            if (s == null) continue;
            try {
                ShopDef.Kind kind = ShopDef.Kind.valueOf(s.getString("kind", "GEAR").toUpperCase());
                Set<GearType> pool = EnumSet.noneOf(GearType.class);
                for (String t : s.getStringList("pool")) pool.add(GearType.valueOf(t.toUpperCase()));
                Villager.Profession prof = Registry.VILLAGER_PROFESSION.get(
                        NamespacedKey.minecraft(s.getString("profession", "none").toLowerCase()));
                shops.put(id, new ShopDef(id, kind, s.getString("name", id), s.getString("title", id),
                        Glyphs.GuiTheme.of(s.getString("theme", "shop")),
                        prof == null ? Villager.Profession.NONE : prof, pool,
                        s.getInt("base-price", 40), s.getInt("mystery-price", 30), s.getInt("reroll-price", 10),
                        s.getDouble("price-increase", 0.1)));
            } catch (Exception e) {
                plugin.getLogger().warning("shops.yml: Händler '" + id + "' fehlerhaft: " + e.getMessage());
            }
        }
    }

    public Collection<ShopDef> all() {
        return shops.values();
    }

    public ShopDef get(String id) {
        return shops.get(id);
    }

    // ------------------------------------------------------------ NPCs

    public Villager spawn(ShopDef def, Location l) {
        Villager v = spawnVillager(def, l);
        if (def.kind() == ShopDef.Kind.GIFTS) plugin.gifts().spawnDeco(v);
        return v;
    }

    private Villager spawnVillager(ShopDef def, Location l) {
        return l.getWorld().spawn(l, Villager.class, v -> {
            v.setAI(false);
            v.setInvulnerable(true);
            v.setSilent(true);
            v.setPersistent(true);
            v.setRemoveWhenFarAway(false);
            v.setCollidable(false);
            v.setProfession(def.profession());
            v.setVillagerLevel(5);
            v.customName(Text.mm(def.name()));
            v.setCustomNameVisible(true);
            v.getPersistentDataContainer().set(Keys.SHOP, PersistentDataType.STRING, def.id());
        });
    }

    public boolean removeNearest(Player p) {
        Entity best = null;
        double bestD = 9;
        for (Entity e : p.getNearbyEntities(3, 3, 3)) {
            if (Keys.str(e, Keys.SHOP) == null) continue;
            double d = e.getLocation().distanceSquared(p.getLocation());
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        if (best == null) return false;
        de.dungeoncrawler.gift.GiftManager.removeDeco(best);
        best.remove();
        return true;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEntityEvent e) {
        String id = Keys.str(e.getRightClicked(), Keys.SHOP);
        if (id == null) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        ShopDef def = shops.get(id);
        if (def == null) {
            Text.send(p, "<red>Dieser Händler ist nicht mehr in shops.yml eingetragen.");
            return;
        }
        if (!plugin.dungeon().isActive(p)) {
            Text.send(p, "<gray>Händler sind nur im Dungeon-Modus verfügbar.");
            return;
        }
        switch (def.kind()) {
            case GEAR -> new ShopMenu(plugin, p, def).open();
            case ENCHANT -> new EnchantMenu(plugin, p, def).open();
            case MISSIONS -> new MissionMenu(plugin, p, def.theme(), def.title()).open();
            case POTIONS -> new PotionMenu(plugin, p, def).open();
            case GIFTS -> new de.dungeoncrawler.gui.GiftMenu(plugin, p, def.title(), false).open();
            case QUESTS -> {
                if (plugin.quests().enabled()) new de.dungeoncrawler.gui.QuestMenu(plugin, p).open();
                else Text.send(p, "<red>Quests sind auf diesem Server abgeschaltet.");
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (Keys.str(e.getEntity(), Keys.SHOP) != null) e.setCancelled(true);
    }

    // ------------------------------------------------------------ Angebote & Preise

    public int rollPower(Player p) {
        Profile prof = plugin.dungeon().profile(p);
        return Math.max(1, prof.level + random.nextInt(-1, 3));
    }

    public ItemStack rollItem(Player p, Set<GearType> pool, int bonusPower) {
        ItemDef def = plugin.catalog().random(pool, random);
        if (def == null) return null;
        return Gear.roll(def, rollPower(p) + bonusPower, random).toItem(plugin.catalog());
    }

    /** Aktuelle Angebote (werden pro Spieler gespeichert, bis sie gekauft oder erneuert werden). */
    public List<ItemStack> offers(Player p, ShopDef def) {
        Profile prof = plugin.dungeon().profile(p);
        List<ItemStack> list = prof.offers.computeIfAbsent(def.id(), k -> new ArrayList<>());
        list.removeIf(it -> Gear.read(it, plugin.catalog()) == null);
        while (list.size() < OFFERS) {
            ItemStack it = rollItem(p, def.pool(), 0);
            if (it == null) break;
            list.add(it);
            prof.dirty = true;
        }
        return list;
    }

    public void reroll(Player p, ShopDef def) {
        plugin.dungeon().profile(p).offers.remove(def.id());
        offers(p, def);
    }

    private double inflation(Player p, ShopDef def) {
        int bought = plugin.dungeon().profile(p).purchases.getOrDefault(def.id(), 0);
        return 1 + def.priceIncrease() * bought;
    }

    public int price(Player p, ShopDef def, Gear g) {
        return (int) Math.round(g.basePrice(def.basePrice()) * inflation(p, def));
    }

    public int mysteryPrice(Player p, ShopDef def) {
        return (int) Math.round(def.mysteryPrice() * inflation(p, def));
    }

    public void countPurchase(Player p, ShopDef def) {
        plugin.dungeon().profile(p).purchases.merge(def.id(), 1, Integer::sum);
    }
}
