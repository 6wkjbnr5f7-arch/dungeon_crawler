package de.dungeoncrawler.gift;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.bedrock.Bedrock;
import de.dungeoncrawler.core.Keys;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.gear.Gear;
import de.dungeoncrawler.gear.GearType;
import de.dungeoncrawler.util.Text;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Geschenkladen: Spieler verpacken Ausrüstung, Kristalle oder ein Überraschungspaket und schicken es Mitspielern.
 * Geschenke liegen im Postfach des Empfängers (auch wenn er gerade nicht im Dungeon ist) und werden im Laden
 * oder mit /dc geschenke ausgepackt.
 */
public final class GiftManager {

    /** Geschenkpapier: ID -> (Name, Item-Modell, Partikelfarbe). */
    public record Paper(String id, String name, String model, Material deco, Material ribbon) {}

    public static final Map<String, Paper> PAPERS = new LinkedHashMap<>();
    static {
        PAPERS.put("rosenrot", new Paper("rosenrot", "<#ff6a80>Rosenrot mit Goldband", "dungeon:geschenk_rosenrot",
                Material.RED_CONCRETE, Material.YELLOW_CONCRETE));
        PAPERS.put("tannengruen", new Paper("tannengruen", "<#6fd08a>Tannengrün mit Silberband", "dungeon:geschenk_tannengruen",
                Material.GREEN_CONCRETE, Material.WHITE_CONCRETE));
        PAPERS.put("nachtblau", new Paper("nachtblau", "<#a8b4ff>Nachtblau mit Sternen", "dungeon:geschenk_nachtblau",
                Material.BLUE_CONCRETE, Material.PURPLE_CONCRETE));
        // Neu in 1.3.0
        PAPERS.put("sonnengelb", new Paper("sonnengelb", "<#ffd84a>Sonnengelb mit Orangeband", "dungeon:geschenk_sonnengelb",
                Material.YELLOW_CONCRETE, Material.ORANGE_CONCRETE));
        PAPERS.put("flieder", new Paper("flieder", "<#d0a8ff>Flieder mit Goldschleife", "dungeon:geschenk_flieder",
                Material.MAGENTA_CONCRETE, Material.GOLD_BLOCK));
        PAPERS.put("schneeweiss", new Paper("schneeweiss", "<#f2f6ff>Schneeweiß mit rotem Band", "dungeon:geschenk_schneeweiss",
                Material.WHITE_CONCRETE, Material.RED_CONCRETE));
        PAPERS.put("kupferfolie", new Paper("kupferfolie", "<#e08a5a>Kupferfolie mit Türkisband", "dungeon:geschenk_kupferfolie",
                Material.CUT_COPPER, Material.CYAN_CONCRETE));
        PAPERS.put("sternenstaub", new Paper("sternenstaub", "<#9fe8ff>Sternenstaub mit Silberband", "dungeon:geschenk_sternenstaub",
                Material.BLACK_CONCRETE, Material.LIGHT_GRAY_CONCRETE));
    }

    private final DungeonCrawler plugin;
    private int wrapFee = 15, surprisePrice = 60, maxInbox = 27;
    private List<Integer> crystalAmounts = List.of(25, 100, 250);

    public GiftManager(DungeonCrawler plugin) {
        this.plugin = plugin;
    }

    public void load(YamlConfiguration y) {
        wrapFee = Math.max(0, y.getInt("gift-settings.wrap-fee", 15));
        surprisePrice = Math.max(1, y.getInt("gift-settings.surprise-price", 60));
        maxInbox = Math.max(1, Math.min(28, y.getInt("gift-settings.max-inbox", 27)));
        List<Integer> amounts = y.getIntegerList("gift-settings.crystal-amounts");
        amounts.removeIf(a -> a <= 0);
        crystalAmounts = amounts.isEmpty() ? List.of(25, 100, 250) : amounts.subList(0, Math.min(5, amounts.size()));
    }

    public int wrapFee() { return wrapFee; }
    public int surprisePrice() { return surprisePrice; }
    public int maxInbox() { return maxInbox; }
    public List<Integer> crystalAmounts() { return crystalAmounts; }

    public static Paper paper(String id) {
        Paper p = PAPERS.get(id);
        return p != null ? p : PAPERS.values().iterator().next();
    }

    // ------------------------------------------------------------ Verschicken

    /**
     * Verschickt ein Geschenk, auch an Spieler, die gerade offline sind. Bezahlt wird vorher im Menü; hier wird nur
     * geprüft, ob das Postfach Platz hat. Offline-Empfänger bekommen beim nächsten Login einen Hinweis.
     * @return true, wenn es angekommen ist
     */
    public boolean deliver(Player sender, UUID toId, Gift.Kind kind, ItemStack item, long crystals) {
        Player to = plugin.getServer().getPlayer(toId);
        boolean online = to != null && to.isOnline();
        boolean wasLoaded = plugin.profiles().isLoaded(toId);
        Profile target = plugin.profiles().get(toId);
        if (target.gifts.size() >= maxInbox) {
            if (!online && !wasLoaded) plugin.profiles().evict(toId);
            return false;
        }
        Profile prof = plugin.dungeon().profile(sender);
        Gift g = new Gift(UUID.randomUUID(), sender.getUniqueId(), sender.getName(), paper(prof.giftPaper).id(), kind,
                item, crystals, System.currentTimeMillis());
        target.gifts.add(g);
        if (!online) target.unseenGifts++;
        target.dirty = true;
        plugin.profiles().save(target);
        if (!online) {
            if (!wasLoaded) plugin.profiles().evict(toId); // Profil nicht im Speicher halten
            return true;
        }
        to.playSound(to.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.8f, 1.6f);
        to.playSound(to.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.4f, 1.8f);
        to.sendMessage(Text.mm("<dark_gray>[<gold>Dungeon</gold>]</dark_gray> <#ff9ab8>" + sender.getName()
                + " hat dir ein Geschenk geschickt!</#ff9ab8> " + openLink(to) + " <dark_gray>(im Dungeon, auch im Geschenkladen)"));
        return true;
    }

    /** Anklickbarer Link zum Postfach; auf Bedrock der Befehl zum Eintippen, dort sind Chat-Links nicht anklickbar. */
    private static String openLink(Player p) {
        return Bedrock.isBedrock(p) ? "<green>/dc geschenke</green>"
                : "<click:run_command:'/dc geschenke'><hover:show_text:'Postfach öffnen'><green>[Auspacken]</green></hover></click>";
    }

    /** Beim Login: Hinweis auf Geschenke, die angekommen sind, während der Spieler offline war. */
    public void notifyOnJoin(Player p) {
        Profile prof = plugin.dungeon().profile(p);
        if (prof.unseenGifts <= 0 || prof.gifts.isEmpty()) {
            prof.unseenGifts = 0;
            return;
        }
        int n = prof.unseenGifts;
        prof.unseenGifts = 0;
        prof.dirty = true;
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.8f, 1.6f);
        p.sendMessage(Text.mm("<dark_gray>[<gold>Dungeon</gold>]</dark_gray> <#ff9ab8>Während du weg warst, "
                + (n == 1 ? "ist 1 Geschenk" : "sind " + n + " Geschenke") + " für dich angekommen!</#ff9ab8> "
                + openLink(p)
                + " <dark_gray>(im Dungeon, auch im Geschenkladen)"));
    }

    // ------------------------------------------------------------ Auspacken

    /** Packt ein Geschenk aus. @return Beschreibung des Inhalts oder null, wenn es nicht geht (Lager voll) */
    public String open(Player p, Gift g) {
        Profile prof = plugin.dungeon().profile(p);
        if (!prof.gifts.contains(g)) return null;
        String content;
        switch (g.kind()) {
            case CRYSTALS -> {
                plugin.dungeon().addCrystals(p, g.crystals());
                content = "<#7ff0dc>" + g.crystals() + " Kristalle";
            }
            case ITEM, SURPRISE -> {
                if (prof.stashFull()) {
                    Text.send(p, "<red>Dein Lager ist voll. Mach erst Platz (Ausrüstungsmenü), dann auspacken.");
                    return null;
                }
                ItemStack it = g.kind() == Gift.Kind.ITEM ? g.item()
                        : plugin.shops().rollItem(p, EnumSet.of(GearType.MELEE, GearType.RANGED, GearType.ARMOR, GearType.ARTIFACT), 1);
                if (it == null || Gear.read(it, plugin.catalog()) == null) {
                    // Item gibt es nicht mehr (aus items.yml gelöscht): Ersatz in Kristallen
                    plugin.dungeon().addCrystals(p, 40);
                    content = "<#7ff0dc>40 Kristalle <dark_gray>(Inhalt nicht mehr verfügbar)";
                } else {
                    prof.stash.add(it);
                    content = Text.plain(it.getItemMeta().itemName()) + " <dark_gray>(im Lager)";
                }
            }
            default -> content = "?";
        }
        prof.gifts.remove(g);
        prof.dirty = true;
        Location l = p.getLocation().add(0, 1.2, 0);
        p.getWorld().spawnParticle(Particle.FIREWORK, l, 30, 0.4, 0.4, 0.4, 0.08);
        p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, l, 12, 0.5, 0.5, 0.5, 0);
        p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 0.7f, 1.2f);
        p.playSound(p.getLocation(), Sound.ITEM_BUNDLE_DROP_CONTENTS, 1f, 1f);
        Text.send(p, "Geschenk von <#ff9ab8>" + g.fromName() + "</#ff9ab8>: " + content);
        Player from = plugin.getServer().getPlayer(g.from());
        if (from != null && from.isOnline() && !from.equals(p)) {
            Text.send(from, "<#ff9ab8>" + p.getName() + "</#ff9ab8> hat dein Geschenk ausgepackt.");
        }
        return content;
    }

    // ------------------------------------------------------------ Deko am Laden (Block-Displays)

    /** Stapel aus drei Paketen neben dem Händler, dauerhaft gespeichert und mit dem Händler verknüpft. */
    public void spawnDeco(Entity merchant) {
        Location base = merchant.getLocation();
        Vector right = base.getDirection().setY(0).normalize().rotateAroundY(-Math.PI / 2);
        Location at = base.clone().add(right.multiply(1.1));
        at.setPitch(0);
        String owner = merchant.getUniqueId().toString();
        List<Paper> papers = new ArrayList<>(PAPERS.values());
        // {x, y, z, Größe, Papier}
        float[][] boxes = {{0, 0, 0, 0.75f, 0}, {0.05f, 0.75f, 0.02f, 0.5f, 1}, {0.55f, 0, -0.35f, 0.42f, 2}};
        for (float[] b : boxes) {
            Paper paper = papers.get((int) b[4]);
            float s = b[3], cx = b[0], cy = b[1], cz = b[2];
            deco(at, owner, paper.deco(), new Matrix4f().translate(cx - s / 2, cy, cz - s / 2).scale(s, s * 0.9f, s));
            float t = s * 0.16f, o = 0.01f;
            deco(at, owner, paper.ribbon(), new Matrix4f().translate(cx - t / 2, cy - o, cz - s / 2 - o).scale(t, s * 0.9f + 2 * o, s + 2 * o));
            deco(at, owner, paper.ribbon(), new Matrix4f().translate(cx - s / 2 - o, cy - o, cz - t / 2).scale(s + 2 * o, s * 0.9f + 2 * o, t));
            // Schleife
            float top = cy + s * 0.9f;
            deco(at, owner, paper.ribbon(), new Matrix4f().translate(cx - t * 1.6f, top, cz - t / 2).rotateZ(0.5f).scale(t * 1.4f, t, t));
            deco(at, owner, paper.ribbon(), new Matrix4f().translate(cx + t * 0.4f, top + t * 0.6f, cz - t / 2).rotateZ(-0.5f).scale(t * 1.4f, t, t));
        }
    }

    private void deco(Location at, String owner, Material mat, Matrix4f m) {
        at.getWorld().spawn(at, BlockDisplay.class, d -> {
            d.setBlock(mat.createBlockData());
            d.setPersistent(true);
            d.setViewRange(1.0f);
            d.setTransformationMatrix(m);
            d.getPersistentDataContainer().set(Keys.SHOP_DECO, PersistentDataType.STRING, owner);
        });
    }

    /** Entfernt die Deko eines Händlers. */
    public static void removeDeco(Entity merchant) {
        String owner = merchant.getUniqueId().toString();
        for (Entity e : merchant.getNearbyEntities(4, 4, 4)) {
            if (owner.equals(Keys.str(e, Keys.SHOP_DECO))) e.remove();
        }
    }
}
