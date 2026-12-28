package de.dungeoncrawler.pack;

import com.sun.net.httpserver.HttpServer;
import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.bedrock.Bedrock;
import de.dungeoncrawler.util.Text;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Executors;

/**
 * Schickt Spielern beim Betreten der Dungeon-Welt das Resource Pack. Standard: Download aus dem
 * GitHub-Release dieser Plugin-Version (kein offener Port). Der SHA-1 stammt immer aus dem im
 * JAR eingebetteten Pack; optional liefert ein eingebauter Webserver das Pack selbst aus.
 */
public final class PackService implements Listener {
    public static final UUID PACK_ID = UUID.nameUUIDFromBytes("dungeoncrawler-pack".getBytes(StandardCharsets.UTF_8));

    private final DungeonCrawler plugin;
    private HttpServer server;
    private byte[] data;
    private volatile String sha1;
    /** Gesetzt, wenn das Release dieser Version fehlt und das Pack aus den Testversionen kommt. */
    private volatile String fallbackUrl;

    public PackService(DungeonCrawler plugin) {
        this.plugin = plugin;
    }

    /** Auslieferungsart: github (Standard), url (eigene URL) oder builtin (eingebauter Webserver). */
    public String mode() {
        String override = plugin.getConfig().getString("resource-pack.url-override", "");
        if (!override.isBlank()) return "url";
        String m = plugin.getConfig().getString("resource-pack.mode", "github").trim().toLowerCase(Locale.ROOT);
        return switch (m) {
            case "builtin", "url" -> m;
            default -> "github";
        };
    }

    public void start() {
        if (!plugin.getConfig().getBoolean("resource-pack.enabled", true)) return;
        try {
            File out = new File(plugin.getDataFolder(), "pack.zip");
            try (InputStream in = plugin.getResource("pack.zip")) {
                if (in == null) throw new IllegalStateException("pack.zip fehlt im Plugin-JAR");
                data = in.readAllBytes();
            }
            Files.write(out.toPath(), data); // Kopie zum Anschauen / selbst Hosten
            sha1 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(data));
        } catch (Exception e) {
            plugin.getLogger().severe("Resource Pack konnte nicht gelesen werden: " + e.getMessage());
            return;
        }

        switch (mode()) {
            case "builtin" -> startServer();
            case "url" -> {
                plugin.getLogger().info("Resource Pack: eigene URL " + externalUrl() + " (kein Port geöffnet).");
                verifyAsync(externalUrl(), null);
            }
            default -> {
                plugin.getLogger().info("Resource Pack: GitHub-Release " + externalUrl() + " (kein Port geöffnet).");
                verifyAsync(externalUrl(), testUrl());
            }
        }
    }

    private void startServer() {
        try {
            int port = plugin.getConfig().getInt("resource-pack.port", 8163);
            server = HttpServer.create(new InetSocketAddress(port), 0);
            server.createContext("/", exchange -> {
                try (exchange) {
                    if (!exchange.getRequestURI().getPath().endsWith(".zip")) {
                        exchange.sendResponseHeaders(404, -1);
                        return;
                    }
                    exchange.getResponseHeaders().add("Content-Type", "application/zip");
                    exchange.sendResponseHeaders(200, data.length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(data);
                    }
                }
            });
            server.setExecutor(Executors.newFixedThreadPool(2, r -> {
                Thread t = new Thread(r, "DungeonCrawler-Pack");
                t.setDaemon(true);
                return t;
            }));
            server.start();
            plugin.getLogger().info("Resource Pack wird auf Port " + port + " ausgeliefert (SHA-1 " + sha1 + ").");
        } catch (Exception e) {
            plugin.getLogger().severe("Resource-Pack-Server konnte nicht starten: " + e.getMessage());
        }
    }

    /**
     * Lädt das extern gehostete Pack einmal, prüft die Erreichbarkeit und übernimmt dessen SHA-1,
     * falls er vom eingebauten Pack abweicht.
     */
    private void verifyAsync(String url, String fallback) {
        if (!plugin.getConfig().getBoolean("resource-pack.verify", true) && fallback == null) return;
        String expected = sha1;
        Thread t = new Thread(() -> {
            try {
                HttpClient client = HttpClient.newBuilder()
                        .followRedirects(HttpClient.Redirect.NORMAL)
                        .connectTimeout(Duration.ofSeconds(10))
                        .build();
                HttpResponse<byte[]> res = fetch(client, url);
                String used = url;
                if (res.statusCode() != 200 && fallback != null) {
                    // Noch kein Release für diese Version (z. B. Testversion aus einem Pull Request):
                    // Pack aus dem Vorab-Release "test" nehmen, das bei jedem Build aktualisiert wird.
                    HttpResponse<byte[]> alt = fetch(client, fallback);
                    if (alt.statusCode() == 200) {
                        res = alt;
                        used = fallback;
                        fallbackUrl = fallback;
                        plugin.getLogger().warning("Kein Release für diese Version gefunden (" + url + "). Testversion: "
                                + "Das Pack kommt aus dem Vorab-Release 'test' (" + fallback + ").");
                    }
                }
                if (res.statusCode() != 200) {
                    plugin.getLogger().warning("Resource Pack unter " + url + " nicht erreichbar (HTTP " + res.statusCode()
                            + "). Gibt es das Release für diese Version? Spieler bekommen sonst kein Pack.");
                    return;
                }
                String got = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(res.body()));
                if (got.equalsIgnoreCase(expected)) {
                    plugin.getLogger().info("Resource Pack extern geprüft: SHA-1 passt (" + got + ").");
                } else {
                    // Anderer Build derselben Version (Zip-Zeitstempel weichen ab): Spieler bekommen
                    // den Hash der Datei, die sie tatsächlich herunterladen.
                    sha1 = got;
                    plugin.getLogger().info("Resource Pack extern geladen (" + used + "): SHA-1 " + got
                            + " weicht vom eingebauten Pack (" + expected + ") ab, vermutlich ein anderer Build. "
                            + "Es wird der Hash der externen Datei verwendet.");
                }
            } catch (Exception e) {
                plugin.getLogger().warning("Resource Pack unter " + url + " konnte nicht geprüft werden: " + e.getMessage());
            }
        }, "DungeonCrawler-PackCheck");
        t.setDaemon(true);
        t.start();
    }

    private static HttpResponse<byte[]> fetch(HttpClient client, String url) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("User-Agent", "DungeonCrawler-Plugin")
                .GET().build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    /** Pack im Vorab-Release "test" (wird von jedem Build eines Branches aktualisiert). */
    private String testUrl() {
        String repo = plugin.getConfig().getString("resource-pack.github-repo", "6wkjbnr5f7-arch/dungeon_crawler").trim();
        String version = plugin.getPluginMeta().getVersion();
        return "https://github.com/" + repo + "/releases/download/test/DungeonCrawler-pack-" + version + ".zip";
    }

    public void stop() {
        if (server != null) server.stop(0);
    }

    /** URL für github/url-Modus. */
    public String externalUrl() {
        String override = plugin.getConfig().getString("resource-pack.url-override", "");
        if (!override.isBlank()) return override.trim();
        String repo = plugin.getConfig().getString("resource-pack.github-repo", "6wkjbnr5f7-arch/dungeon_crawler").trim();
        String version = plugin.getPluginMeta().getVersion();
        return "https://github.com/" + repo + "/releases/download/v" + version + "/DungeonCrawler-pack-" + version + ".zip";
    }

    public String url(Player p) {
        if (!"builtin".equals(mode())) return fallbackUrl != null ? fallbackUrl : externalUrl();
        String host = plugin.getConfig().getString("resource-pack.public-host", "");
        if (host.isBlank()) {
            InetSocketAddress vh = p.getVirtualHost();
            host = vh != null ? vh.getHostString() : plugin.getServer().getIp();
            if (host == null || host.isBlank()) host = "localhost";
        }
        int port = plugin.getConfig().getInt("resource-pack.port", 8163);
        return "http://" + host + ":" + port + "/dungeoncrawler.zip?v=" + (sha1 == null ? "0" : sha1.substring(0, 8));
    }

    public void send(Player p) {
        if (data == null || Bedrock.isBedrock(p)) return; // Bedrock-Spieler bekommen ihr Pack von Geyser
        try {
            ResourcePackInfo info = ResourcePackInfo.resourcePackInfo(PACK_ID, URI.create(url(p)), sha1);
            p.sendResourcePacks(ResourcePackRequest.resourcePackRequest()
                    .packs(info)
                    .required(plugin.getConfig().getBoolean("resource-pack.required", false))
                    .replace(false)
                    .prompt(Text.mm(plugin.getConfig().getString("resource-pack.prompt", "")))
                    .build());
        } catch (Exception e) {
            plugin.getLogger().warning("Pack konnte nicht gesendet werden: " + e.getMessage());
        }
    }

    public void remove(Player p) {
        if (Bedrock.isBedrock(p)) return;
        p.removeResourcePacks(PACK_ID);
    }

    @EventHandler
    public void onStatus(PlayerResourcePackStatusEvent e) {
        if (!PACK_ID.equals(e.getID())) return;
        switch (e.getStatus()) {
            case DECLINED -> Text.send(e.getPlayer(), "<red>Ohne das Resource Pack fehlen Lebenskugel, Items und Menüs. "
                    + "Aktiviere „Server-Ressourcenpakete“ in der Serverliste.");
            case FAILED_DOWNLOAD, INVALID_URL, FAILED_RELOAD -> {
                Text.send(e.getPlayer(), "<red>Resource Pack konnte nicht geladen werden (" + e.getStatus() + ").");
                plugin.getLogger().warning(e.getPlayer().getName() + ": Pack-Fehler " + e.getStatus()
                        + ("builtin".equals(mode())
                            ? " – ist Port " + plugin.getConfig().getInt("resource-pack.port", 8163) + " von außen erreichbar?"
                            : " – ist die Datei unter der URL erreichbar?")
                        + " URL: " + url(e.getPlayer()));
            }
            default -> {}
        }
    }
}
