package de.dungeoncrawler.structure;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Setzt Blöcke relativ zum Mittelpunkt einer Struktur. x/z laufen von -half bis +half,
 * y = 0 ist die Bodenschicht (man steht auf y = 1). Physik ist beim Bauen aus.
 *
 * <p>Die Baupläne zeichnen in ihrem eigenen Raster. Gebaut wird zuerst in einen Puffer, {@link #flush()} überträgt
 * ihn dann waagerecht um {@link #scale} vergrößert in die Welt (die Höhe bleibt). Flächen und Mauern wachsen mit,
 * kleine Teile (Laternen, Zäune, Schienen, Fackeln ...) bleiben einzeln: Ein Rasterfeld, das zwei Spalten in der
 * Welt abdeckt, bekommt sie nur doppelt, wenn sie dort als Linie weiterlaufen.
 */
public final class Build {
    /** Liefert für eine Position den Block (Paletten, Muster). */
    @FunctionalInterface
    public interface Pal {
        BlockData at(int x, int y, int z);
    }

    /** Block-Eigenschaften (austauschbar, damit sich Baupläne auch ohne Server prüfen lassen). */
    public interface Props {
        boolean air(Material m);

        boolean solid(Material m);

        boolean occluding(Material m);
    }

    public static Props props = new Props() {
        @Override public boolean air(Material m) { return m.isAir(); }
        @Override public boolean solid(Material m) { return m.isSolid(); }
        @Override public boolean occluding(Material m) { return m.isOccluding(); }
    };

    private static final Map<String, BlockData> CACHE = new HashMap<>();
    private static final Map<Material, Boolean> DETAIL = new HashMap<>();

    /** Ein gesetztes Rasterfeld; {@code pal} ist die Palette, aus der es stammt (für frische Zufallsblöcke beim Vergrößern). */
    private record Cell(BlockData data, Pal pal) {}

    public final World world;
    public final int ox, oy, oz;
    /** Halbe Kantenlänge im Raster des Bauplans. */
    public final int half;
    /** Waagerechte Vergrößerung beim Übertragen in die Welt (1 = unverändert). */
    public final double scale;
    public final Random rnd;
    private final BlockData ground;
    private final Map<Long, Cell> cells = new HashMap<>();
    private int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE,
            minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;

    /**
     * @param ground Block, der unter der Bodenschicht liegt (Fundament); darüber ist vor dem Bau alles Luft
     */
    public Build(World world, int ox, int oy, int oz, int half, double scale, BlockData ground, long seed) {
        this.world = world;
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        this.half = half;
        this.scale = Math.max(1.0, scale);
        this.ground = ground;
        this.rnd = new Random(seed);
    }

    /** Halbe Kantenlänge in der Welt für einen Bauplan mit halber Kantenlänge {@code half}. */
    public static int scaledHalf(int half, double scale) {
        return (int) Math.ceil(half * Math.max(1.0, scale));
    }

    // ------------------------------------------------------------ Blockdaten

    /** Blockdaten aus Text, z. B. "spruce_stairs[facing=north]". Unbekanntes wird zu Luft (mit Warnung). */
    public static BlockData data(String s) {
        return CACHE.computeIfAbsent(s, k -> {
            try {
                return Bukkit.createBlockData(k.contains(":") ? k : "minecraft:" + k);
            } catch (IllegalArgumentException e) {
                Bukkit.getLogger().warning("[DungeonCrawler] Unbekannter Block in Struktur: " + k);
                return Bukkit.createBlockData(Material.AIR);
            }
        });
    }

    /** Erster bekannter Block aus der Liste (für Blöcke, die es nicht in jeder Version gibt). */
    public static BlockData first(String... options) {
        for (String o : options) {
            String name = o.contains("[") ? o.substring(0, o.indexOf('[')) : o;
            if (Material.matchMaterial(name) != null) return data(o);
        }
        return data(options[options.length - 1]);
    }

    public static BlockData data(Material m) {
        return Bukkit.createBlockData(m);
    }

    public static Pal of(Material m) {
        BlockData d = Bukkit.createBlockData(m);
        return (x, y, z) -> d;
    }

    public static Pal of(String s) {
        BlockData d = data(s);
        return (x, y, z) -> d;
    }

    /** Zufällige Mischung: abwechselnd Gewicht und Block, z. B. mix(6, STONE, 2, ANDESITE). */
    public Pal mix(Object... weightsAndBlocks) {
        int n = weightsAndBlocks.length / 2;
        int[] w = new int[n];
        BlockData[] d = new BlockData[n];
        int total = 0;
        for (int i = 0; i < n; i++) {
            w[i] = (Integer) weightsAndBlocks[i * 2];
            Object b = weightsAndBlocks[i * 2 + 1];
            d[i] = b instanceof Material m ? Bukkit.createBlockData(m) : b instanceof BlockData bd ? bd : data(String.valueOf(b));
            total += w[i];
        }
        final int sum = total;
        return (x, y, z) -> {
            int r = rnd.nextInt(sum);
            for (int i = 0; i < n; i++) {
                r -= w[i];
                if (r < 0) return d[i];
            }
            return d[n - 1];
        };
    }

    // ------------------------------------------------------------ Setzen

    private static long key(int x, int y, int z) {
        return ((long) (x + 2048) << 24) | ((long) (y + 2048) << 12) | (z + 2048);
    }

    private Cell cell(int x, int y, int z) {
        return cells.get(key(x, y, z));
    }

    private void put(int x, int y, int z, BlockData d, Pal p) {
        cells.put(key(x, y, z), new Cell(d, p));
        if (x < minX) minX = x;
        if (x > maxX) maxX = x;
        if (y < minY) minY = y;
        if (y > maxY) maxY = y;
        if (z < minZ) minZ = z;
        if (z > maxZ) maxZ = z;
    }

    /** Blockdaten an einer Stelle des Rasters (noch nicht Gesetztes: Luft über dem Boden, sonst Fundament). */
    public BlockData get(int x, int y, int z) {
        Cell c = cell(x, y, z);
        if (c != null) return c.data();
        return y >= 1 ? data("air") : ground;
    }

    public Material type(int x, int y, int z) {
        return get(x, y, z).getMaterial();
    }

    /** Kann man dort durchlaufen (Luft, Pflanzen, Fackeln ...)? */
    public boolean passable(int x, int y, int z) {
        Material m = type(x, y, z);
        return props.air(m) || !props.solid(m);
    }

    public boolean solid(int x, int y, int z) {
        return props.solid(type(x, y, z));
    }

    public void set(int x, int y, int z, BlockData d) {
        put(x, y, z, d, null);
    }

    public void set(int x, int y, int z, Material m) {
        set(x, y, z, Bukkit.createBlockData(m));
    }

    public void set(int x, int y, int z, String d) {
        set(x, y, z, data(d));
    }

    public void set(int x, int y, int z, Pal p) {
        BlockData d = p.at(x, y, z);
        if (d != null) put(x, y, z, d, p);
    }

    public boolean isAir(int x, int y, int z) {
        return props.air(type(x, y, z));
    }

    /** Nur setzen, wenn dort Luft ist (Dekoration, die nichts überschreiben soll). */
    public void setIfAir(int x, int y, int z, BlockData d) {
        if (isAir(x, y, z)) set(x, y, z, d);
    }

    public void setIfAir(int x, int y, int z, String d) {
        setIfAir(x, y, z, data(d));
    }

    public void fill(int x1, int y1, int z1, int x2, int y2, int z2, Pal p) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) set(x, y, z, p);
    }

    public void fill(int x1, int y1, int z1, int x2, int y2, int z2, Material m) {
        fill(x1, y1, z1, x2, y2, z2, of(m));
    }

    public void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockData d) {
        fill(x1, y1, z1, x2, y2, z2, (x, y, z) -> d);
    }

    public void fill(int x1, int y1, int z1, int x2, int y2, int z2, String d) {
        fill(x1, y1, z1, x2, y2, z2, of(d));
    }

    /** Rechteckiger Mauerring (nur der Rand) zwischen y1 und y2. */
    public void walls(int x1, int z1, int x2, int z2, int y1, int y2, Pal p) {
        for (int y = y1; y <= y2; y++) {
            for (int x = x1; x <= x2; x++) {
                set(x, y, z1, p);
                set(x, y, z2, p);
            }
            for (int z = z1 + 1; z < z2; z++) {
                set(x1, y, z, p);
                set(x2, y, z, p);
            }
        }
    }

    /** Gefüllte Kreisscheibe. */
    public void disc(int cx, int cz, int y, double r, Pal p) {
        int ir = (int) Math.ceil(r);
        for (int x = -ir; x <= ir; x++)
            for (int z = -ir; z <= ir; z++)
                if (x * x + z * z <= r * r + 0.5) set(cx + x, y, cz + z, p);
    }

    /** Kreisring zwischen rIn und rOut. */
    public void ring(int cx, int cz, int y, double rIn, double rOut, Pal p) {
        int ir = (int) Math.ceil(rOut);
        for (int x = -ir; x <= ir; x++)
            for (int z = -ir; z <= ir; z++) {
                double d = x * x + z * z;
                if (d <= rOut * rOut + 0.5 && d >= rIn * rIn - 0.5) set(cx + x, y, cz + z, p);
            }
    }

    /**
     * Unsichtbare Lichtblöcke in einem Raster über dem Boden. Verhindert, dass im Inneren
     * von selbst Monster entstehen, ohne die Optik zu stören.
     */
    public void lightGrid(int y, int step, int level, int radius) {
        BlockData light = data("light[level=" + level + "]");
        for (int x = -radius; x <= radius; x += step)
            for (int z = -radius; z <= radius; z += step)
                if (isAir(x, y, z)) set(x, y, z, light);
    }

    /** Position in der Welt (Blockmitte), relativ zur Struktur, im Raster des Bauplans angegeben. */
    public Location loc(double x, double y, double z, float yaw) {
        return new Location(world, ox + Math.round(x * scale) + 0.5, oy + y, oz + Math.round(z * scale) + 0.5, yaw, 0f);
    }

    // ------------------------------------------------------------ Übertragen

    /** Überträgt den Puffer vergrößert in die Welt. Liefert die Zahl der gesetzten Blöcke. */
    public int flush() {
        if (cells.isEmpty()) return 0;
        int count = 0;
        int x1 = (int) Math.floor((minX - 0.5) * scale) - 1, x2 = (int) Math.ceil((maxX + 0.5) * scale) + 1;
        int z1 = (int) Math.floor((minZ - 0.5) * scale) - 1, z2 = (int) Math.ceil((maxZ + 0.5) * scale) + 1;
        for (int wx = x1; wx <= x2; wx++) {
            int px = source(wx), dx = twin(wx, px);
            if (px < minX || px > maxX) continue;
            for (int wz = z1; wz <= z2; wz++) {
                int pz = source(wz), dz = twin(wz, pz);
                if (pz < minZ || pz > maxZ) continue;
                for (int y = minY; y <= maxY; y++) {
                    int sx = px, sz = pz;
                    if (dx != 0 && keepsSingle(px, y, pz, dx, 0)) sx += dx;
                    if (dz != 0 && keepsSingle(sx, y, pz, 0, dz)) sz += dz;
                    Cell c = cell(sx, y, sz);
                    if (c == null) continue;
                    BlockData d = c.data();
                    // Doppelte Spalte aus einer Zufallspalette: frisch würfeln, damit keine Streifen entstehen
                    if ((dx != 0 || dz != 0) && sx == px && sz == pz && c.pal() != null && !detail(d)) {
                        BlockData r = c.pal().at(sx, y, sz);
                        if (r != null && !detail(r)) d = r;
                    }
                    world.getBlockAt(ox + wx, oy + y, oz + wz).setBlockData(d, false);
                    count++;
                }
            }
        }
        cells.clear();
        return count;
    }

    /** Rasterfeld, aus dem eine Weltspalte stammt. */
    private int source(int w) {
        return (int) Math.round(w / scale);
    }

    /**
     * 0, wenn die Weltspalte die Hauptspalte ihres Rasterfelds ist, sonst die Richtung (±1) zum Nachbarfeld,
     * auf dessen Seite sie liegt.
     */
    private int twin(int w, int src) {
        if (scale == 1.0 || Math.round(src * scale) == w) return 0;
        return w > src * scale ? 1 : -1;
    }

    /** Kleinteil, das in Richtung (dx, dz) nicht weiterläuft: die Zusatzspalte bekommt dann das Nachbarfeld. */
    private boolean keepsSingle(int x, int y, int z, int dx, int dz) {
        Cell c = cell(x, y, z);
        if (c == null || !detail(c.data())) return false;
        return get(x + dx, y, z + dz).getMaterial() != c.data().getMaterial();
    }

    /** Kleinteil statt voller Block? (Zäune, Laternen, Stufen, Schienen ...; Luft und Flüssigkeiten zählen als voll) */
    static boolean detail(BlockData d) {
        Material m = d.getMaterial();
        return DETAIL.computeIfAbsent(m, k -> {
            if (props.air(k) || k == Material.WATER || k == Material.LAVA || k == Material.BUBBLE_COLUMN) return false;
            return !props.occluding(k);
        });
    }
}
