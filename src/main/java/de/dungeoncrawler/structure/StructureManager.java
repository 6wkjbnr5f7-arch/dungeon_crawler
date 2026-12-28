package de.dungeoncrawler.structure;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.arena.ArenaManager;
import de.dungeoncrawler.mission.MissionDef;
import de.dungeoncrawler.util.Serial;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Item;
import org.bukkit.util.BoundingBox;

import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Missions-Strukturen: Beim ersten Start einer Mission wird ihre Struktur in der Dungeon-Welt
 * errichtet (weit genug vom Lager entfernt, auf möglichst trockenem, flachem Gelände) und in
 * structures.yml gespeichert. Danach wird sie bei jedem Start wiederverwendet.
 */
public final class StructureManager {
    /**
     * Eine errichtete Struktur; {@code version} ist die Fassung des Bauplans, mit der sie gebaut wurde,
     * {@code walled} sagt, ob sie schon von einer Barriere umschlossen ist.
     */
    public record Placed(String design, Location origin, Location start, List<Location> spawns, int version, boolean walled) {
        Placed withWalled() {
            return new Placed(design, origin, start, spawns, version, true);
        }
    }

    private record Job(MissionDef def, Location center, boolean exactFloor, List<Runnable> done, List<Consumer<String>> failed) {}

    private static final int MARGIN = 4;
    private static final int MAX_CANDIDATES = 12;

    private final DungeonCrawler plugin;
    private final File file;
    private final Map<String, Placed> placed = new LinkedHashMap<>();
    private final Map<String, Job> pending = new HashMap<>();
    private final Deque<Job> queue = new ArrayDeque<>();
    /** Missionen, bei denen das Nachrüsten der Barriere fehlschlug (nicht bei jedem Start erneut versuchen). */
    private final java.util.Set<String> barrierFailed = new java.util.HashSet<>();
    private boolean busy;

    public StructureManager(DungeonCrawler plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "structures.yml");
    }

    // ------------------------------------------------------------ Einstellungen / Abfragen

    public boolean enabled() {
        return plugin.getConfig().getBoolean("structures.enabled", true);
    }

    /** Halbe Kantenlänge der Struktur in der Welt. */
    private static int half(Design d) {
        return d.half();
    }

    /** Bauplan, nach dem eine errichtete Struktur gebaut wurde (oder der aktuelle der Mission). */
    private static Design designOf(String missionId, Placed p) {
        Design d = Designs.get(p.design());
        return d != null ? d : Designs.forMission(missionId, null);
    }

    /**
     * Steht die Struktur noch in einer älteren Fassung ihres Bauplans (z. B. vor den Erweiterungen von 1.6.0) und darf
     * sie an ihrer Stelle neu gebaut werden? Dann entsteht beim nächsten Start der Mission die neue Fassung.
     */
    public boolean outdated(String missionId) {
        Placed p = placed(missionId);
        if (p == null || p.version() >= designOf(missionId, p).version()) return false;
        if (!plugin.getConfig().getBoolean("structures.resize-existing", true)) return false;
        if (missionId.equals(ArenaManager.ID) ? plugin.arena().running() : plugin.missions().running(missionId)) return false; // nicht unter laufenden Gruppen umbauen
        return resizeBlocker(missionId, p) == null;
    }

    /** Grund, warum eine Struktur nicht an ihrer Stelle vergrößert werden kann (Lager oder andere Struktur zu nah), sonst null. */
    private String resizeBlocker(String missionId, Placed p) {
        Location o = p.origin();
        if (o == null || o.getWorld() == null) return "Welt nicht geladen";
        int r = half(designOf(missionId, p)) + MARGIN;
        Location camp = plugin.dungeon().camp();
        if (camp != null && camp.getWorld() == o.getWorld() && near(o, camp, r + 12)) return "das Lager liegt zu nah";
        for (Map.Entry<String, Placed> e : placed.entrySet()) {
            if (e.getKey().equals(missionId)) continue;
            Placed other = e.getValue();
            if (other.origin() == null || other.origin().getWorld() != o.getWorld()) continue;
            int or = half(designOf(e.getKey(), other)) + MARGIN;
            if (near(o, other.origin(), r + or)) return "die Struktur von '" + e.getKey() + "' liegt zu nah";
        }
        return null;
    }

    private static boolean near(Location a, Location b, int dist) {
        return Math.abs(a.getBlockX() - b.getBlockX()) <= dist && Math.abs(a.getBlockZ() - b.getBlockZ()) <= dist;
    }

    /** Bekommt diese Mission eine eigene Struktur? (structure: none in missions.yml schaltet sie ab) */
    public boolean uses(MissionDef def) {
        return enabled() && !"none".equalsIgnoreCase(def.structure()) && !"aus".equalsIgnoreCase(def.structure());
    }

    public Design design(MissionDef def) {
        Placed p = placed.get(def.id());
        Design d = p == null ? null : Designs.get(p.design());
        return d != null ? d : Designs.forMission(def.id(), def.structure());
    }

    /** Errichtete Struktur der Mission oder null (auch wenn ihre Welt gerade nicht geladen ist). */
    public Placed placed(String missionId) {
        Placed p = placed.get(missionId);
        return p == null || p.start() == null || p.start().getWorld() == null ? null : p;
    }

    public boolean building(String missionId) {
        return pending.containsKey(missionId);
    }

    // ------------------------------------------------------------ Laden / Speichern

    public void load() {
        placed.clear();
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = y.getConfigurationSection("structures");
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(id);
            if (s == null) continue;
            List<Location> spawns = new ArrayList<>();
            for (String str : s.getStringList("spawns")) {
                Location l = Serial.location(str);
                if (l != null) spawns.add(l);
            }
            Location start = Serial.location(s.getString("start", ""));
            if (start == null) {
                plugin.getLogger().warning("structures.yml: Struktur von '" + id + "' liegt in einer nicht geladenen Welt.");
            }
            // Ohne Angabe: gebaut vor 1.6.0, also Fassung 1
            placed.put(id, new Placed(s.getString("design", ""), Serial.location(s.getString("origin", "")), start, spawns,
                    s.getInt("version", 1), s.getBoolean("walled", false)));
        }
    }

    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(List.of(
                "Errichtete Missions-Strukturen (wird vom Plugin geschrieben).",
                "Eintrag löschen oder /dc mission struktur-vergessen <id>: beim nächsten Start entsteht eine neue Struktur."));
        for (Map.Entry<String, Placed> e : placed.entrySet()) {
            String base = "structures." + e.getKey();
            Placed p = e.getValue();
            y.set(base + ".design", p.design());
            y.set(base + ".origin", Serial.location(p.origin()));
            y.set(base + ".version", p.version());
            y.set(base + ".walled", p.walled());
            y.set(base + ".start", Serial.location(p.start()));
            List<String> sp = new ArrayList<>();
            for (Location l : p.spawns()) sp.add(Serial.location(l));
            y.set(base + ".spawns", sp);
        }
        try {
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("structures.yml konnte nicht gespeichert werden: " + ex.getMessage());
        }
    }

    public boolean forget(String missionId) {
        if (placed.remove(missionId) == null) return false;
        save();
        return true;
    }

    // ------------------------------------------------------------ Bauen

    /**
     * Sorgt dafür, dass die Struktur der Mission steht. Steht sie schon, läuft {@code done} sofort,
     * sonst nach dem Bau (ein paar Ticks später).
     */
    public void ensure(MissionDef def, Runnable done, Consumer<String> failed) {
        if (outdated(def.id())) { // vergrößern: an derselben Stelle neu bauen
            enqueue(def, placed.get(def.id()).origin().clone(), true, done, failed);
            return;
        }
        Placed p = placed(def.id());
        if (p != null) {
            if (needsBarrier(def.id())) {
                addBarrier(def, p, done);
                return;
            }
            done.run();
            return;
        }
        enqueue(def, null, false, done, failed);
    }

    /** Steht die Struktur schon, hat aber noch keine Barriere (gebaut vor 1.7.0)? Dann wird sie beim Start nachgerüstet. */
    public boolean needsBarrier(String missionId) {
        Placed p = placed(missionId);
        return p != null && !p.walled() && barrier() && p.origin() != null && p.origin().getWorld() != null
                && !barrierFailed.contains(missionId);
    }

    /** Sollen Strukturen von einer unsichtbaren Barriere umschlossen werden? */
    private boolean barrier() {
        return plugin.getConfig().getBoolean("structures.barrier", true);
    }

    private static long seed(MissionDef def) {
        return def.id().hashCode() * 31L + 7;
    }

    /** Nachrüsten: eine schon stehende Struktur (gebaut vor den Barrieren) nachträglich umschließen. */
    private void addBarrier(MissionDef def, Placed p, Runnable done) {
        Design d = designOf(def.id(), p);
        Location o = p.origin();
        World w = o.getWorld();
        int cx = o.getBlockX(), y0 = o.getBlockY(), cz = o.getBlockZ();
        loadArea(w, cx, cz, half(d) + MARGIN + 2).thenRun(() -> runSync(() -> {
            try {
                // Bauplan nur im Puffer nachbauen (nicht in die Welt), um seine Ausdehnung zu kennen
                Build b = new Build(w, cx, y0, cz, d.half(), d.foundation(), seed(def));
                d.build(b);
                enclose(w, cx, y0, cz, d, b);
                placed.put(def.id(), p.withWalled());
                save();
            } catch (Exception ex) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "Barriere um Struktur von '" + def.id() + "' fehlgeschlagen", ex);
                barrierFailed.add(def.id());
            }
            done.run();
        })).exceptionally(ex -> {
            runSync(() -> {
                barrierFailed.add(def.id());
                done.run();
            });
            return null;
        });
    }

    /**
     * Umschließt die Struktur mit Barriere-Blöcken: eine Wand einen Block außerhalb des Bauplans (vom tiefsten
     * Punkt bis über die höchste Stelle) und eine Decke darüber. Unter der Bodenhöhe werden nur Lücken
     * (Luft, Wasser, Pflanzen) gefüllt, damit der Randstreifen sichtbar bleibt.
     */
    private void enclose(World w, int cx, int y0, int cz, Design d, Build b) {
        int r = b.reach() + 1;
        int bottom = Math.max(w.getMinHeight(), y0 + b.minY() - 2);
        int top = Math.min(w.getMaxHeight() - 1, y0 + Math.max(d.height(), b.maxY()) + 6);
        BlockData bar = Material.BARRIER.createBlockData();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                boolean edge = Math.abs(dx) == r || Math.abs(dz) == r;
                int x = cx + dx, z = cz + dz;
                if (edge) {
                    for (int y = bottom; y < top; y++) {
                        Block bl = w.getBlockAt(x, y, z);
                        if (y > y0 || !bl.getType().isSolid()) bl.setBlockData(bar, false);
                    }
                }
                Block lid = w.getBlockAt(x, top, z);
                if (!lid.getType().isSolid()) lid.setBlockData(bar, false);
            }
        }
    }

    /** Neu bauen: an der Stelle {@code center} (Boden = Block unter den Füßen) oder an der bisherigen Stelle. */
    public void rebuild(MissionDef def, Location center, Runnable done, Consumer<String> failed) {
        Placed old = placed.get(def.id());
        if (center == null && old != null && old.origin() != null && old.origin().getWorld() != null) {
            enqueue(def, old.origin().clone(), true, done, failed);
        } else {
            enqueue(def, center == null ? null : center.clone().add(0, -1, 0), center != null, done, failed);
        }
    }

    private void enqueue(MissionDef def, Location center, boolean exactFloor, Runnable done, Consumer<String> failed) {
        Job running = pending.get(def.id());
        if (running != null) {
            running.done().add(done);
            running.failed().add(failed);
            return;
        }
        Job job = new Job(def, center, exactFloor, new ArrayList<>(List.of(done)), new ArrayList<>(List.of(failed)));
        pending.put(def.id(), job);
        queue.add(job);
        next();
    }

    private void next() {
        if (busy || queue.isEmpty()) return;
        busy = true;
        Job job = queue.poll();
        Design design = Designs.forMission(job.def().id(), job.def().structure());
        if (job.center() != null) {
            loadArea(job.center().getWorld(), job.center().getBlockX(), job.center().getBlockZ(), half(design) + MARGIN)
                    .thenRun(() -> runSync(() -> {
                        int y0 = job.exactFloor() ? job.center().getBlockY() : groundY(job.center().getWorld(),
                                job.center().getBlockX(), job.center().getBlockZ(), design);
                        finish(job, design, job.center().getWorld(), job.center().getBlockX(), y0, job.center().getBlockZ());
                    }))
                    .exceptionally(ex -> fail(job, "Gelände konnte nicht geladen werden: " + ex.getMessage()));
            return;
        }
        World world = targetWorld();
        if (world == null) {
            fail(job, "Keine Dungeon-Welt geladen.");
            return;
        }
        List<int[]> candidates = candidates(world, design);
        tryCandidate(job, design, world, candidates, 0, null);
    }

    /** Prüft Kandidaten nacheinander (Chunks werden asynchron geladen) und nimmt den ersten guten, sonst den besten. */
    private void tryCandidate(Job job, Design design, World world, List<int[]> cands, int i, int[] best) {
        if (i >= cands.size()) {
            if (best == null) {
                fail(job, "Kein Bauplatz gefunden.");
                return;
            }
            loadArea(world, best[0], best[1], half(design) + MARGIN)
                    .thenRun(() -> runSync(() -> finish(job, design, world, best[0], best[2], best[1])))
                    .exceptionally(ex -> fail(job, "Gelände konnte nicht geladen werden: " + ex.getMessage()));
            return;
        }
        int[] c = cands.get(i);
        loadArea(world, c[0], c[1], half(design) + MARGIN).thenRun(() -> runSync(() -> {
            int[] score = score(world, c[0], c[1], design); // {Punkte, Bodenhöhe}
            int[] cand = {c[0], c[1], score[1], score[0]};
            int[] newBest = best == null || cand[3] < best[3] ? cand : best;
            if (score[0] <= 6) finish(job, design, world, c[0], score[1], c[1]);
            else tryCandidate(job, design, world, cands, i + 1, newBest);
        })).exceptionally(ex -> fail(job, "Gelände konnte nicht geladen werden: " + ex.getMessage()));
    }

    private Void fail(Job job, String msg) {
        runSync(() -> {
            plugin.getLogger().warning("Struktur für Mission '" + job.def().id() + "': " + msg);
            pending.remove(job.def().id());
            busy = false;
            for (Consumer<String> f : job.failed()) f.accept("Die Struktur konnte nicht errichtet werden: " + msg);
            next();
        });
        return null;
    }

    private void finish(Job job, Design design, World world, int cx, int y0, int cz) {
        try {
            long t = System.nanoTime();
            prepare(world, cx, y0, cz, design);
            Build b = new Build(world, cx, y0, cz, design.half(), design.foundation(), seed(job.def()));
            Design.Layout layout = design.build(b);
            b.flush();
            boolean walled = barrier();
            if (walled) enclose(world, cx, y0, cz, design, b);
            placed.put(job.def().id(), new Placed(design.id(), new Location(world, cx, y0, cz), layout.start(), layout.spawns(),
                    design.version(), walled));
            save();
            plugin.getLogger().info("Struktur '" + design.name() + "' für Mission '" + job.def().id() + "' errichtet bei "
                    + world.getName() + " " + cx + " " + y0 + " " + cz + " (" + (System.nanoTime() - t) / 1_000_000 + " ms).");
        } catch (Exception ex) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "Fehler beim Bau der Struktur", ex);
            fail(job, ex.getClass().getSimpleName() + ": " + ex.getMessage());
            return;
        }
        pending.remove(job.def().id());
        busy = false;
        for (Runnable r : job.done()) {
            try {
                r.run();
            } catch (Exception ex) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "Fehler nach dem Bau der Struktur", ex);
            }
        }
        next();
    }

    // ------------------------------------------------------------ Gelände

    private World targetWorld() {
        Location camp = plugin.dungeon().camp();
        if (camp != null && camp.getWorld() != null && plugin.dungeon().isDungeonWorld(camp.getWorld())) return camp.getWorld();
        for (World w : Bukkit.getWorlds()) if (plugin.dungeon().isDungeonWorld(w)) return w;
        return null;
    }

    /** Bauplätze auf Ringen um das Lager, mit Abstand zu allen schon errichteten Strukturen. */
    private List<int[]> candidates(World world, Design design) {
        Location camp = plugin.dungeon().camp();
        if (camp == null || camp.getWorld() != world) camp = world.getSpawnLocation();
        int bx = camp.getBlockX(), bz = camp.getBlockZ();
        int dist = Math.max(64, plugin.getConfig().getInt("structures.distance", 200));
        int spacing = Math.max(half(design) * 2 + 2 * MARGIN + 16, plugin.getConfig().getInt("structures.spacing", 120));
        List<int[]> out = new ArrayList<>();
        for (int ring = 0; ring < 20 && out.size() < MAX_CANDIDATES; ring++) {
            double r = dist + ring * spacing * 0.75;
            int n = Math.max(6, (int) (2 * Math.PI * r / spacing));
            for (int j = 0; j < n && out.size() < MAX_CANDIDATES; j++) {
                double a = 2 * Math.PI * j / n + ring * 0.37;
                int x = bx + (int) Math.round(Math.cos(a) * r), z = bz + (int) Math.round(Math.sin(a) * r);
                if (Math.abs(x) > world.getWorldBorder().getSize() / 2 - 64 || Math.abs(z) > world.getWorldBorder().getSize() / 2 - 64) continue;
                if (tooClose(world, x, z, spacing)) continue;
                out.add(new int[]{x, z});
            }
        }
        return out;
    }

    private boolean tooClose(World world, int x, int z, int spacing) {
        for (Placed p : placed.values()) {
            Location o = p.origin();
            if (o == null || o.getWorld() != world) continue;
            double dx = o.getX() - x, dz = o.getZ() - z;
            if (dx * dx + dz * dz < (double) spacing * spacing) return true;
        }
        for (Job j : pending.values()) { // gerade im Bau (mit fester Stelle)
            if (j.center() == null || j.center().getWorld() != world) continue;
            double dx = j.center().getX() - x, dz = j.center().getZ() - z;
            if (dx * dx + dz * dz < (double) spacing * spacing) return true;
        }
        return false;
    }

    /** Bewertung eines Bauplatzes: Wasser und Höhenunterschiede kosten Punkte. Liefert {Punkte, Bodenhöhe}. */
    private int[] score(World w, int cx, int cz, Design d) {
        int h = half(d);
        int[] heights = new int[25];
        int water = 0, k = 0;
        for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
                int x = cx + i * h / 2, z = cz + j * h / 2;
                Block top = w.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
                if (top.isLiquid() || top.getType() == Material.ICE || top.getType() == Material.KELP_PLANT
                        || top.getType() == Material.SEAGRASS) water++;
                heights[k++] = top.getY();
            }
        }
        int[] sorted = heights.clone();
        Arrays.sort(sorted);
        int spread = sorted[20] - sorted[4];
        return new int[]{water * 4 + spread, clampY(w, sorted[12], d)};
    }

    private int groundY(World w, int cx, int cz, Design d) {
        return score(w, cx, cz, d)[1];
    }

    private int clampY(World w, int y, Design d) {
        int min = w.getMinHeight() + 8, max = w.getMaxHeight() - d.height() - 12;
        return Math.max(min, Math.min(max, Math.max(y, w.getSeaLevel() - 1)));
    }

    private CompletableFuture<Void> loadArea(World w, int cx, int cz, int radius) {
        List<CompletableFuture<Chunk>> list = new ArrayList<>();
        for (int x = (cx - radius) >> 4; x <= (cx + radius) >> 4; x++)
            for (int z = (cz - radius) >> 4; z <= (cz + radius) >> 4; z++) list.add(w.getChunkAtAsync(x, z));
        return CompletableFuture.allOf(list.toArray(new CompletableFuture[0]));
    }

    private void runSync(Runnable r) {
        if (Bukkit.isPrimaryThread()) r.run();
        else Bukkit.getScheduler().runTask(plugin, r);
    }

    /** Räumt die Fläche frei, legt Fundament und Randstreifen an. */
    private void prepare(World w, int cx, int y0, int cz, Design d) {
        int h = half(d), r = h + MARGIN;
        int top = Math.min(w.getMaxHeight() - 1, y0 + d.height() + 10);
        BlockData air = Material.AIR.createBlockData();
        BlockData found = d.foundation(), skirt = d.skirt();
        BoundingBox box = new BoundingBox(cx - r, y0 - 2, cz - r, cx + r + 1, top + 1, cz + r + 1);
        for (Entity e : w.getNearbyEntities(box)) {
            if (e instanceof Item || e instanceof ExperienceOrb || e instanceof FallingBlock) e.remove();
        }
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                boolean inside = Math.abs(dx) <= h && Math.abs(dz) <= h;
                // Ecken des Randstreifens abrunden
                if (!inside && (Math.abs(dx) - h) + (Math.abs(dz) - h) > MARGIN + 1) continue;
                int x = cx + dx, z = cz + dz;
                for (int y = y0 + 1; y <= top; y++) {
                    Block b = w.getBlockAt(x, y, z);
                    if (!b.getType().isAir()) b.setBlockData(air, false);
                }
                w.getBlockAt(x, y0, z).setBlockData(inside ? found : skirt, false);
                for (int y = y0 - 1; y >= Math.max(w.getMinHeight(), y0 - 48); y--) {
                    Block b = w.getBlockAt(x, y, z);
                    if (b.getType().isSolid() && !b.isLiquid()) break;
                    b.setBlockData(inside ? found : skirt, false);
                }
            }
        }
    }
}
