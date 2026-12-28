package de.dungeoncrawler.bedrock;

import de.dungeoncrawler.DungeonCrawler;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Alles rund um Spieler der Bedrock Edition (über Geyser und Floodgate).
 *
 * Läuft Geyser auf demselben Server, bekommen sie eigene Item-Bilder, Rüstungen und die Block-Modelle der Gegner. Läuft Geyser
 * auf einem Proxy, erkennt das Plugin die Spieler über Floodgate und passt HUD, Menüs und Hinweise an.
 */
public final class Bedrock implements Listener {
    private static Bedrock instance;

    private final DungeonCrawler plugin;
    private final Map<UUID, Boolean> known = new HashMap<>();
    private final Set<String> models = new HashSet<>();
    private GeyserBridge hook;
    private BlockShadows shadows;
    private Object floodgate;
    private Method floodgateCheck;

    public Bedrock(DungeonCrawler plugin) {
        this.plugin = plugin;
        instance = this;
        try (BufferedReader in = resource("bedrock/models.txt")) {
            in.lines().filter(l -> !l.isBlank()).forEach(models::add);
        } catch (IOException e) {
            plugin.getLogger().warning("bedrock/models.txt nicht lesbar: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------ Für den Rest des Plugins

    /** Spielt der Spieler auf der Bedrock Edition? */
    public static boolean isBedrock(Player p) {
        return instance != null && instance.is(p);
    }

    /** Gibt es das Modell dungeon:&lt;id&gt; im mitgelieferten Pack? */
    public static boolean hasModel(String id) {
        return instance != null && instance.models.contains(id);
    }

    /**
     * Fragt einen Bedrock-Spieler in einem Fenster mit zwei Knöpfen (Chat-Links lassen sich dort nicht anklicken).
     *
     * @return false, wenn kein Fenster möglich ist (kein Bedrock-Spieler oder Geyser läuft nicht auf diesem Server)
     */
    public static boolean ask(Player p, String title, String content, String yes, String no, Consumer<Boolean> answer) {
        if (instance == null || instance.hook == null || !instance.is(p)) return false;
        return instance.hook.ask(p.getUniqueId(), title, content, yes, no, r ->
                Bukkit.getScheduler().runTask(instance.plugin, () -> {
                    if (p.isOnline()) answer.accept(r);
                }));
    }

    /** Eine Zeile für /dc bedrock. */
    public String status() {
        long online = Bukkit.getOnlinePlayers().stream().filter(this::is).count();
        String geyser = hook != null ? hook.status() + ", Blöcke gerade sichtbar " + shadows.count()
                : "nicht auf diesem Server (keine eigenen Modelle und Item-Bilder)";
        return "Geyser: <white>" + geyser + "</white>. Floodgate: <white>" + (floodgate != null ? "ja" : "nein")
                + "</white>. Bedrock-Spieler online: <white>" + online;
    }

    // ------------------------------------------------------------ Start

    /** Nach dem Laden der Konfiguration aufrufen: die Item-Anmeldung liest items.yml. */
    public void start() {
        if (!plugin.getConfig().getBoolean("bedrock.enabled", true)) return;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        if (Bukkit.getPluginManager().isPluginEnabled("floodgate")) connectFloodgate();
        if (!Bukkit.getPluginManager().isPluginEnabled("Geyser-Spigot")) return;
        try (BufferedReader in = resource("bedrock/blocks.csv")) {
            shadows = new BlockShadows(plugin, this, BlockTable.read(in));
            hook = GeyserClassLoader.connect(loader("Geyser-Spigot"), plugin.getLogger(), plugin.catalog(), models, writePack(), shadows::state);
            if (plugin.getConfig().getBoolean("bedrock.block-models", true)) shadows.start(hook);
            plugin.getLogger().info("Geyser gefunden: Bedrock-Spieler bekommen eigene Items und Block-Modelle.");
        } catch (IOException | ReflectiveOperationException | RuntimeException | LinkageError e) {
            hook = null;
            plugin.getLogger().warning("Geyser gefunden, aber die Anbindung ging nicht (" + e
                    + "). Bitte Geyser aktualisieren, benötigt wird mindestens die API 2.11. Bedrock-Spieler sehen sonst keine Bosse.");
        }
    }

    public void shutdown() {
        if (shadows != null) shadows.shutdown();
        if (hook != null) {
            try {
                hook.shutdown();
            } catch (RuntimeException | LinkageError ignored) {
                // Geyser ist beim Herunterfahren evtl. schon weg
            }
        }
        instance = null;
    }

    private static ClassLoader loader(String plugin) {
        return Bukkit.getPluginManager().getPlugin(plugin).getClass().getClassLoader();
    }

    private void connectFloodgate() {
        try {
            Class<?> api = Class.forName("org.geysermc.floodgate.api.FloodgateApi", true, loader("floodgate"));
            floodgateCheck = api.getMethod("isFloodgatePlayer", UUID.class);
            floodgate = api.getMethod("getInstance").invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            floodgate = null;
            plugin.getLogger().warning("Floodgate gefunden, aber nicht nutzbar: " + e);
        }
    }

    private BufferedReader resource(String name) throws IOException {
        InputStream in = plugin.getResource(name);
        if (in == null) throw new IOException(name + " fehlt im Plugin-JAR");
        return new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
    }

    /**
     * Legt das Bedrock-Pack im Plugin-Ordner ab. Clients behalten ein Pack, solange Version und Kennung gleich sind,
     * deshalb steckt in der letzten Stelle der Version eine Prüfsumme des Inhalts.
     */
    private Path writePack() throws IOException {
        byte[] data;
        try (InputStream in = plugin.getResource("bedrockpack.zip")) {
            if (in == null) throw new IOException("bedrockpack.zip fehlt im Plugin-JAR");
            data = in.readAllBytes();
        }
        Path out = plugin.getDataFolder().toPath().resolve("bedrockpack.mcpack");
        Files.createDirectories(out.getParent());
        Files.write(out, withVersion(data, plugin.getPluginMeta().getVersion()));
        return out;
    }

    static byte[] withVersion(byte[] zip, String pluginVersion) throws IOException {
        CRC32 crc = new CRC32();
        try (ZipInputStream in = new ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
            while (in.getNextEntry() != null) crc.update(in.readAllBytes()); // nur Inhalte, keine Zeitstempel
        }
        int[] v = new int[3];
        String[] parts = pluginVersion.split("[^0-9]+");
        for (int i = 0; i < 3 && i < parts.length; i++) if (!parts[i].isEmpty()) v[i] = Integer.parseInt(parts[i]);
        String version = "[" + v[0] + ", " + v[1] + ", " + (v[2] * 10000 + crc.getValue() % 10000) + "]";

        ByteArrayOutputStream bytes = new ByteArrayOutputStream(zip.length);
        try (ZipInputStream in = new ZipInputStream(new java.io.ByteArrayInputStream(zip));
             ZipOutputStream out = new ZipOutputStream(bytes)) {
            for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
                if (e.isDirectory()) continue;
                byte[] content = in.readAllBytes();
                if (e.getName().equals("manifest.json")) {
                    content = new String(content, StandardCharsets.UTF_8)
                            .replaceAll("(\"version\":\\s*)\\[\\s*0,\\s*0,\\s*0\\s*]", "$1" + version).getBytes(StandardCharsets.UTF_8);
                }
                out.putNextEntry(new ZipEntry(e.getName()));
                out.write(content);
                out.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    // ------------------------------------------------------------ Erkennung

    boolean is(Player p) {
        return known.computeIfAbsent(p.getUniqueId(), this::detect);
    }

    private boolean detect(UUID id) {
        try {
            if (hook != null && hook.isBedrock(id)) return true;
            if (floodgate != null && (boolean) floodgateCheck.invoke(floodgate, id)) return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            plugin.getLogger().fine("Bedrock-Erkennung: " + e);
        }
        // Floodgate vergibt für nicht verknüpfte Konten UUIDs, deren erste Hälfte 0 ist
        return id.getMostSignificantBits() == 0;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent e) {
        known.remove(e.getPlayer().getUniqueId()); // verknüpfte Konten: jedes Mal neu bestimmen
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        known.remove(id);
        if (shadows != null) shadows.forgetPlayer(id);
        if (hook != null) hook.forgetPlayer(id);
    }
}
