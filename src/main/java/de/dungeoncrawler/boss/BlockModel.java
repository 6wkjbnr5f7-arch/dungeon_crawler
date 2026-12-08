package de.dungeoncrawler.boss;

import de.dungeoncrawler.core.Keys;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.persistence.PersistentDataType;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ein 3D-Modell aus Block-Displays (normale Minecraft-Blöcke, kein Resource Pack nötig).
 * Koordinaten in Blöcken, Ursprung = Füße des Gegners, +Y oben, +Z vorne.
 * Teile können in Gruppen (z. B. "armR") um einen Drehpunkt geschwenkt werden.
 */
public final class BlockModel {

    public static final class Part {
        final String name;
        BlockData block;
        final Vector3f center, size;
        final String group;
        final boolean glow;
        BlockDisplay display;

        Part(String name, Material mat, Vector3f center, Vector3f size, String group, boolean glow) {
            this.name = name;
            this.block = mat.createBlockData();
            this.center = center;
            this.size = size;
            this.group = group;
            this.glow = glow;
        }
    }

    private final List<Part> parts = new ArrayList<>();
    private final Map<String, Vector3f> pivots = new HashMap<>();
    private final Map<String, Float> angles = new HashMap<>();
    private float scale = 1f;
    private float bob; // zusätzliche Höhe (Schweben)

    public BlockModel part(String name, Material mat, float cx, float cy, float cz, float sx, float sy, float sz) {
        return part(name, mat, cx, cy, cz, sx, sy, sz, null, false);
    }

    public BlockModel part(String name, Material mat, float cx, float cy, float cz, float sx, float sy, float sz,
                           String group, boolean glow) {
        parts.add(new Part(name, mat, new Vector3f(cx, cy, cz), new Vector3f(sx, sy, sz), group, glow));
        return this;
    }

    public BlockModel pivot(String group, float x, float y, float z) {
        pivots.put(group, new Vector3f(x, y, z));
        return this;
    }

    public BlockModel scale(float s) {
        this.scale = s;
        return this;
    }

    public void spawn(Location at) {
        Location l = at.clone();
        l.setPitch(0);
        for (Part p : parts) {
            p.display = l.getWorld().spawn(l, BlockDisplay.class, d -> {
                d.setBlock(p.block);
                d.setPersistent(false);
                d.setTeleportDuration(2);
                d.setInterpolationDuration(3);
                d.setViewRange(1.5f);
                if (p.glow) d.setBrightness(new Display.Brightness(15, 15));
                d.getPersistentDataContainer().set(Keys.SUMMON, PersistentDataType.STRING, "model");
            });
            applyMatrix(p, 0);
        }
    }

    /** Jeden Tick: Modell an Position und Blickrichtung des Gegners setzen. */
    public void follow(Location base, float yaw) {
        Location l = base.clone().add(0, bob, 0);
        l.setYaw(yaw);
        l.setPitch(0);
        for (Part p : parts) {
            if (p.display != null && p.display.isValid()) p.display.teleport(l);
        }
    }

    /** Höhe des Modells in Blöcken (Oberkante des höchsten Teils, mit Skalierung). */
    public float height() {
        float top = 0;
        for (Part p : parts) top = Math.max(top, p.center.y + p.size.y / 2);
        return top * scale;
    }

    public void setBob(float bob) {
        this.bob = bob;
    }

    /** Schwenkt eine Gruppe (Drehung um die X-Achse, positiv = nach vorne/oben). */
    public void rotate(String group, float degrees, int ticks) {
        angles.put(group, degrees);
        for (Part p : parts) if (group.equals(p.group)) applyMatrix(p, ticks);
    }

    public void setBlock(String partName, Material mat) {
        for (Part p : parts) {
            if (p.name.equals(partName) || p.name.startsWith(partName + "#")) {
                p.block = mat.createBlockData();
                if (p.display != null) p.display.setBlock(p.block);
            }
        }
    }

    public void setGlowing(boolean glow) {
        for (Part p : parts) if (p.display != null) p.display.setGlowing(glow);
    }

    private void applyMatrix(Part p, int ticks) {
        if (p.display == null) return;
        Matrix4f m = new Matrix4f().scale(scale);
        Vector3f pivot = p.group == null ? null : pivots.get(p.group);
        float angle = p.group == null ? 0 : angles.getOrDefault(p.group, 0f);
        if (pivot != null && angle != 0) {
            m.translate(pivot).rotateX((float) Math.toRadians(-angle)).translate(new Vector3f(pivot).negate());
        }
        m.translate(p.center).translate(-p.size.x / 2, -p.size.y / 2, -p.size.z / 2).scale(p.size);
        p.display.setInterpolationDelay(0);
        p.display.setInterpolationDuration(Math.max(1, ticks));
        p.display.setTransformationMatrix(m);
    }

    public void remove() {
        for (Part p : parts) {
            if (p.display != null) p.display.remove();
            p.display = null;
        }
    }

    // ------------------------------------------------------------ Baukasten: Humanoide

    /** Grundkörper eines Riesen (ca. 4 Blöcke hoch bei Skalierung 1). */
    public static BlockModel humanoid(Material legs, Material body, Material arms, Material head, Material core, Material eyes) {
        return new BlockModel()
                .pivot("armL", 1.2f, 3.0f, 0).pivot("armR", -1.2f, 3.0f, 0)
                .pivot("legL", 0.45f, 1.6f, 0).pivot("legR", -0.45f, 1.6f, 0)
                .part("legL", legs, 0.45f, 0.8f, 0, 0.7f, 1.6f, 0.7f, "legL", false)
                .part("legR", legs, -0.45f, 0.8f, 0, 0.7f, 1.6f, 0.7f, "legR", false)
                .part("torso", body, 0, 2.35f, 0, 1.8f, 1.5f, 1.0f)
                .part("core", core, 0, 2.4f, 0.48f, 0.6f, 0.6f, 0.12f, null, true)
                .part("armL", arms, 1.2f, 2.2f, 0, 0.6f, 1.7f, 0.6f, "armL", false)
                .part("armR", arms, -1.2f, 2.2f, 0, 0.6f, 1.7f, 0.6f, "armR", false)
                .part("head", head, 0, 3.5f, 0, 0.9f, 0.8f, 0.9f)
                .part("eye#l", eyes, 0.22f, 3.55f, 0.46f, 0.2f, 0.12f, 0.04f, null, true)
                .part("eye#r", eyes, -0.22f, 3.55f, 0.46f, 0.2f, 0.12f, 0.04f, null, true);
    }
}
