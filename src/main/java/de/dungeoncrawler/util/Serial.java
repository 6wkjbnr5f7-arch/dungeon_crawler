package de.dungeoncrawler.util;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** Speichern von Items und Positionen als Text. */
public final class Serial {
    private Serial() {}

    public static String item(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) return "";
        return Base64.getEncoder().encodeToString(stack.serializeAsBytes());
    }

    public static ItemStack item(String data) {
        if (data == null || data.isEmpty()) return null;
        try {
            return ItemStack.deserializeBytes(Base64.getDecoder().decode(data));
        } catch (Exception e) {
            return null;
        }
    }

    public static List<String> items(ItemStack[] stacks) {
        List<String> out = new ArrayList<>(stacks.length);
        for (ItemStack s : stacks) out.add(item(s));
        return out;
    }

    public static ItemStack[] items(List<String> data, int size) {
        ItemStack[] out = new ItemStack[size];
        for (int i = 0; i < Math.min(size, data.size()); i++) out[i] = item(data.get(i));
        return out;
    }

    public static String location(Location l) {
        if (l == null || l.getWorld() == null) return "";
        return String.format(java.util.Locale.ROOT, "%s;%.2f;%.2f;%.2f;%.1f;%.1f",
                l.getWorld().getName(), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch());
    }

    public static Location location(String s) {
        if (s == null || s.isBlank()) return null;
        String[] p = s.split(";");
        if (p.length < 4) return null;
        World w = Bukkit.getWorld(p[0]);
        if (w == null) return null;
        try {
            return new Location(w, Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]),
                    p.length > 4 ? Float.parseFloat(p[4]) : 0f, p.length > 5 ? Float.parseFloat(p[5]) : 0f);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
