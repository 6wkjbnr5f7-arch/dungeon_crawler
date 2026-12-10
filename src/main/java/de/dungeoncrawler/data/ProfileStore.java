package de.dungeoncrawler.data;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Lädt und speichert Spielerprofile unter plugins/DungeonCrawler/players/<uuid>.yml. */
public final class ProfileStore {
    private final JavaPlugin plugin;
    private final File dir;
    private final Map<UUID, Profile> cache = new ConcurrentHashMap<>();

    public ProfileStore(JavaPlugin plugin) {
        this.plugin = plugin;
        this.dir = new File(plugin.getDataFolder(), "players");
        dir.mkdirs();
    }

    public Profile get(UUID uuid) {
        return cache.computeIfAbsent(uuid, this::load);
    }

    private Profile load(UUID uuid) {
        Profile p = new Profile(uuid);
        File f = file(uuid);
        if (f.exists()) p.load(YamlConfiguration.loadConfiguration(f));
        return p;
    }

    public void save(Profile p) {
        YamlConfiguration y = new YamlConfiguration();
        p.save(y);
        try {
            y.save(file(p.uuid));
            p.dirty = false;
        } catch (IOException e) {
            plugin.getLogger().severe("Profil " + p.uuid + " konnte nicht gespeichert werden: " + e.getMessage());
        }
    }

    public void saveAll() {
        for (Profile p : cache.values()) save(p);
    }

    public void saveDirty() {
        for (Profile p : cache.values()) if (p.dirty) save(p);
    }

    public void unload(UUID uuid) {
        Profile p = cache.remove(uuid);
        if (p != null) save(p);
    }

    public boolean isLoaded(UUID uuid) {
        return cache.containsKey(uuid);
    }

    /** Aus dem Speicher werfen, ohne zu speichern (z. B. nach einem Geschenk an einen Offline-Spieler, schon gespeichert). */
    public void evict(UUID uuid) {
        cache.remove(uuid);
    }

    /** Alle Spieler, für die ein Profil existiert (auch offline). */
    public java.util.List<UUID> known() {
        java.util.List<UUID> out = new java.util.ArrayList<>();
        File[] files = dir.listFiles((d, n) -> n.endsWith(".yml"));
        if (files == null) return out;
        for (File f : files) {
            try {
                out.add(UUID.fromString(f.getName().substring(0, f.getName().length() - 4)));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return out;
    }

    private File file(UUID uuid) {
        return new File(dir, uuid + ".yml");
    }
}
