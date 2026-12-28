package de.dungeoncrawler.gui;

import de.dungeoncrawler.bedrock.Bedrock;
import de.dungeoncrawler.hud.Glyphs;
import de.dungeoncrawler.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Basis für alle Menüs: 6 Reihen, Hintergrund aus dem Resource Pack, Klick-Aktionen pro Slot. */
public abstract class Menu implements InventoryHolder {
    protected final Player player;
    private final Inventory inventory;
    private final Map<Integer, Consumer<InventoryClickEvent>> actions = new HashMap<>();

    protected Menu(Player player, Glyphs.GuiTheme theme, String title) {
        this.player = player;
        this.inventory = Bukkit.createInventory(this, 54,
                // Bedrock kennt keine negativen Zeichenbreiten: dort bleibt es beim normalen Truhen-Fenster
                Bedrock.isBedrock(player) ? Component.text(title) : Glyphs.guiTitle(theme, title));
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    protected abstract void render();

    public void open() {
        redraw();
        player.openInventory(inventory);
    }

    protected void redraw() {
        inventory.clear();
        actions.clear();
        render();
    }

    protected void set(int slot, ItemStack item, Consumer<InventoryClickEvent> action) {
        inventory.setItem(slot, item);
        if (action != null) actions.put(slot, action);
        else actions.remove(slot);
    }

    void handle(InventoryClickEvent e) {
        Consumer<InventoryClickEvent> a = actions.get(e.getRawSlot());
        if (a != null) a.accept(e);
    }

    // ------------------------------------------------------------ Hilfen

    public static ItemStack icon(Material mat, String name, String... lore) {
        return icon(mat, name, Arrays.asList(lore));
    }

    public static ItemStack icon(Material mat, String name, List<String> lore) {
        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        meta.itemName(Text.item(name));
        meta.lore(Text.lore(lore));
        meta.addItemFlags(ItemFlag.values());
        it.setItemMeta(meta);
        return it;
    }

    /** Kopie eines Items mit zusätzlichen Lore-Zeilen. */
    public static ItemStack withLore(ItemStack base, List<String> extra) {
        ItemStack it = base.clone();
        ItemMeta meta = it.getItemMeta();
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.addAll(Text.lore(extra));
        meta.lore(lore);
        it.setItemMeta(meta);
        return it;
    }

    protected void click() {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.2f);
    }

    protected void deny(String msg) {
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.6f, 1f);
        if (msg != null) Text.send(player, "<red>" + msg);
    }
}
