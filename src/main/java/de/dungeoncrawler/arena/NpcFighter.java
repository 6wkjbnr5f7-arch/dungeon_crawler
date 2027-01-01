package de.dungeoncrawler.arena;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.core.Keys;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.gear.Gear;
import de.dungeoncrawler.gear.GearType;
import de.dungeoncrawler.potion.Tonic;
import de.dungeoncrawler.potion.TonicManager;
import de.dungeoncrawler.util.Text;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Pose;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * NPC-Gegner in Spielerform (Mannequin) für ein Arena-Duell. Ein Mannequin hat keine eigene KI: Laufen, Zielen, Hiebe,
 * Schüsse, Artefakte und Tränke steuert {@link #tick()}. Er benutzt dieselben Teile, Abklingzeiten und
 * Schadensregeln wie ein Spieler; nur sein Können ({@link NpcSkill}) bestimmt, wie gut er damit umgeht.
 */
public final class NpcFighter {
    /** Reichweite eines Hiebs vom Auge bis zur Trefferfläche, wie bei Spielern. */
    private static final double REACH = 3.0;
    /** Lauftempo eines Spielers in Blöcken pro Tick je Punkt des Tempo-Attributs. */
    private static final double WALK = 2.158, SPRINT = 1.3;
    /** Erst nach so vielen Ticks überlegt er wieder, ob er ein Artefakt oder einen Trank benutzt. */
    private static final int THINK = 10;

    private final DungeonCrawler plugin;
    private final Mannequin body;
    /** Wen er gerade bekämpft; null, wenn kein Gegner da ist. */
    private LivingEntity target;
    private final NpcSkill skill;
    private final NpcSetup.Kit kit;
    private final ArenaGrid grid;
    private final ItemStack meleeItem, rangedItem;
    /** Tick, ab dem ein Artefakt bzw. Trank wieder bereit ist. */
    private final Map<String, Integer> ready = new HashMap<>();
    /** Letzte Positionen des Gegners, älteste zuerst; der NPC sieht ihn mit Verzögerung. */
    private final ArrayDeque<Location> memory = new ArrayDeque<>();

    private int now;
    private int attackAt, artifactAt, critIn = -1, drawing = -1, stagger;
    private boolean preferBow, bowInHand;
    private int side = 1;
    private double yaw, pitch;
    /** Zuletzt selbst gesetztes Tempo, um Stöße von außen zu erkennen; null = gerade nicht selbst gelaufen. */
    private Vector driven;

    NpcFighter(DungeonCrawler plugin, Location at, Profile owner, NpcSetup setup, ArenaGrid grid) {
        this.plugin = plugin;
        this.skill = setup.skill;
        this.kit = setup.kit(plugin, owner);
        this.grid = grid;
        this.meleeItem = kit.melee() == null ? null : kit.melee().toItem(plugin.catalog());
        this.rangedItem = kit.ranged() == null ? null : kit.ranged().toItem(plugin.catalog());
        this.yaw = at.getYaw();
        this.body = at.getWorld().spawn(at, Mannequin.class, m -> {
            m.setPersistent(false);
            m.setRemoveWhenFarAway(false);
            m.setCanPickupItems(false);
            m.setImmovable(false);
            m.setProfile(ResolvableProfile.resolvableProfile().skinPatch(s -> s.body(skill.skin)).build());
            m.customName(Text.mm(skill.color + skill.fighter));
            m.setCustomNameVisible(true);
            m.setDescription(null);
            m.getPersistentDataContainer().set(Keys.NOLOOT, PersistentDataType.STRING, "1");
            AttributeInstance speed = m.getAttribute(Attribute.MOVEMENT_SPEED);
            if (speed != null) speed.setBaseValue(0.1); // wie ein Spieler
        });
        // Bei Fernkampf ohne Nahkampfwaffe gleich mit dem Bogen in der Hand
        this.bowInHand = meleeItem == null && rangedItem != null;
        equip();
        if (kit.armor() != null) {
            EntityEquipment eq = body.getEquipment();
            eq.setChestplate(kit.armor().toItem(plugin.catalog()));
            if (plugin.getConfig().getBoolean("player.full-armor-set", true)) {
                eq.setHelmet(Gear.armorPiece(kit.armor().def, EquipmentSlot.HEAD));
                eq.setLeggings(Gear.armorPiece(kit.armor().def, EquipmentSlot.LEGS));
                eq.setBoots(Gear.armorPiece(kit.armor().def, EquipmentSlot.FEET));
            }
        }
    }

    /** Nach dem Eintragen ins Duell: maximales Leben aus der Rüstung, dann volles Leben. */
    void prepare() {
        plugin.dungeon().updateStats(body);
        body.setHealth(plugin.dungeon().maxHealthOf(body));
    }

    // ------------------------------------------------------------ Abfragen

    LivingEntity body() {
        return body;
    }

    String name() {
        return skill.fighter;
    }

    public Gear gear(GearType type) {
        return switch (type) {
            case MELEE -> kit.melee();
            case RANGED -> kit.ranged();
            case ARMOR -> kit.armor();
            case ARTIFACT -> null;
        };
    }

    private static double rnd() {
        return ThreadLocalRandom.current().nextDouble();
    }

    private boolean isReady(String key) {
        return ready.getOrDefault(key, 0) <= now;
    }

    private void lock(String key, double ticks) {
        ready.put(key, now + (int) Math.round(ticks));
    }

    private double health() {
        return body.getHealth() / plugin.dungeon().maxHealthOf(body);
    }

    // ------------------------------------------------------------ Takt

    /** Jeden Tick, solange gekämpft wird. */
    void tick() {
        if (!body.isValid()) return;
        now++;
        if (now % 15 == 0 || target == null || !plugin.arena().canHit(body, target) || !target.isValid()) {
            LivingEntity next = plugin.arena().nearestEnemy(body, target);
            if (next != target) {
                target = next;
                memory.clear();
            }
        }
        if (target == null) {
            if (drawing >= 0) stopDrawing();
            return;
        }
        // Getarnte Gegner verliert er aus den Augen: er geht zur letzten bekannten Stelle
        boolean hidden = plugin.tonics().stealthed(target);
        memory.addLast(hidden && !memory.isEmpty() ? memory.peekLast().clone() : target.getLocation());
        while (memory.size() > skill.reaction + 1) memory.removeFirst();
        Location seen = memory.peekFirst().clone();
        Location at = body.getLocation();
        boolean sight = !hidden && body.hasLineOfSight(target);
        double dist = Math.hypot(seen.getX() - at.getX(), seen.getZ() - at.getZ());

        if (now % THINK == 0) {
            drink(dist);
            if (sight && now >= artifactAt) useArtifact(seen, dist);
        }
        if (now % 80 == 1) preferBow = rnd() < 0.35;
        if (now % 30 == 0 && rnd() < 0.5) side = -side;

        boolean bow = rangedItem != null && sight && (meleeItem == null
                || seen.getY() - at.getY() > 2 || dist > 4.5 && (preferBow || dist > 12));
        hold(bow);
        look(seen, at, sight, bow);
        move(seen, at, sight, bow, dist);
        if (bow) shoot(seen);
        else fight(sight);
    }

    /** Wechselt zwischen Nah- und Fernkampfwaffe. */
    private void hold(boolean bow) {
        boolean want = bow || meleeItem == null && rangedItem != null;
        if (!bow && drawing >= 0) stopDrawing();
        if (want == bowInHand) return;
        bowInHand = want;
        attackAt = Math.max(attackAt, now + 6);
        critIn = -1;
        equip();
    }

    private void equip() {
        body.getEquipment().setItemInMainHand(bowInHand ? rangedItem : meleeItem);
    }

    // ------------------------------------------------------------ Bewegung

    private void look(Location seen, Location at, boolean sight, boolean bow) {
        Vector v = seen.toVector().subtract(at.toVector());
        if (!sight && driven != null && driven.lengthSquared() > 1e-4) v = driven.clone(); // unterwegs um die Deckung: nach vorne sehen
        double flat = Math.hypot(v.getX(), v.getZ());
        if (flat < 1e-3) return;
        double wantYaw = Math.toDegrees(Math.atan2(-v.getX(), v.getZ()));
        double wantPitch = Math.toDegrees(-Math.atan2(v.getY() - (bow ? flat * 0.03 : 0.3), flat));
        double dy = ((wantYaw - yaw) % 360 + 540) % 360 - 180;
        yaw += Math.clamp(dy, -skill.turn, skill.turn);
        pitch += Math.clamp(wantPitch - pitch, -skill.turn, skill.turn);
        turn();
    }

    private void turn() {
        pitch = Math.clamp(pitch, -90, 90);
        body.setRotation((float) yaw, (float) pitch);
        body.setBodyYaw((float) yaw);
    }

    private void move(Location seen, Location at, boolean sight, boolean bow, double dist) {
        Vector v = body.getVelocity();
        if (driven != null && pushed(v)) stagger = 7;
        if (stagger > 0) { // Rückstoß wirken lassen statt ihn zu überschreiben
            stagger--;
            driven = null;
            return;
        }
        Vector to = seen.toVector().subtract(at.toVector()).setY(0);
        to = to.lengthSquared() < 1e-4 ? new Vector() : to.normalize();
        Vector strafe = new Vector(-to.getZ(), 0, to.getX()).multiply(side * skill.strafe);
        double pace = 1, near = 2.3 + Math.max(0, target.getWidth() - 0.6) / 2; // große Gegner stehen ihm eher im Weg
        Vector dir;
        if (bow) {
            // Sonst nur beim Näherkommen schießen, damit er nicht dauerhaft auf Abstand bleibt
            boolean stay = preferBow || meleeItem == null;
            double radial = !stay || dist > 13 ? 0.8 : dist < 7 ? -0.8 : 0;
            dir = to.clone().multiply(radial).add(strafe);
            pace = drawing >= 0 ? 0.35 : 1;
        } else if (dist > near || !sight) {
            dir = grid.towards(at, seen);
            if (sight && dist < 6) dir.add(strafe.multiply(0.5));
            pace = SPRINT;
        } else {
            // Nah dran: umkreisen, geübte Kämpfer gehen bis zum nächsten Hieb einen Schritt zurück
            dir = strafe;
            if (dist < 1.4 || skill.strafe > 0.8 && now < attackAt - 4) dir.add(to.clone().multiply(-0.7));
        }
        if (dir.lengthSquared() > 1) dir.normalize();
        AttributeInstance attr = body.getAttribute(Attribute.MOVEMENT_SPEED);
        dir.multiply((attr == null ? 0.1 : attr.getValue()) * WALK * pace * skill.speed);
        if (dir.lengthSquared() > 1e-6 && !grid.clear(at.getX(), at.getZ(), at.getX() + dir.getX() * 2, at.getZ() + dir.getZ() * 2)
                && (bow || dist <= near)) {
            side = -side; // Wand im Weg: andere Seite
        }
        driven = dir;
        body.setVelocity(new Vector(dir.getX(), v.getY(), dir.getZ()));
    }

    /** Hat ihn seit dem letzten Schritt etwas anderes bewegt (Treffer, Schockwelle, Sog)? */
    private boolean pushed(Vector v) {
        double speed = driven.length();
        if (speed < 1e-3) return Math.hypot(v.getX(), v.getZ()) > 0.12;
        Vector d = driven.clone().multiply(1 / speed);
        double along = v.getX() * d.getX() + v.getZ() * d.getZ(), across = v.getX() * -d.getZ() + v.getZ() * d.getX();
        return along < -0.1 || along > speed + 0.1 || Math.abs(across) > 0.15;
    }

    // ------------------------------------------------------------ Nahkampf

    private void fight(boolean sight) {
        if (critIn > 0) critIn--;
        if (now < attackAt || !sight || !inReach()) return;
        if (critIn < 0 && body.isOnGround() && stagger == 0) {
            if (rnd() < skill.crit) { // hochspringen und im Fallen zuschlagen
                body.setVelocity(body.getVelocity().setY(0.42));
                critIn = 7;
                return;
            }
        }
        if (critIn > 0) return;
        boolean crit = critIn == 0;
        critIn = -1;
        attackAt = now + (int) Math.round(20 / Math.max(0.2, kit.melee() == null ? 1.6 : kit.melee().def.speed())) + skill.attackPause;
        body.swingMainHand();
        if (rnd() >= skill.accuracy) {
            body.getWorld().playSound(body.getLocation(), Sound.ENTITY_PLAYER_ATTACK_NODAMAGE, 0.7f, 1f);
            return;
        }
        // Grundschaden der Waffe; Stärke, Verzauberungen und Rüstung rechnet der CombatListener wie bei Spielern
        double damage = kit.melee() == null ? 1 : kit.melee().def.damage();
        target.damage(crit ? damage * 1.5 : damage, body);
        target.getWorld().playSound(target.getLocation(), crit ? Sound.ENTITY_PLAYER_ATTACK_CRIT : Sound.ENTITY_PLAYER_ATTACK_STRONG, 0.8f, 1f);
        if (crit) target.getWorld().spawnParticle(Particle.CRIT, target.getLocation().add(0, 1.2, 0), 10, 0.3, 0.4, 0.3, 0.2);
    }

    private boolean inReach() {
        Vector eye = body.getEyeLocation().toVector();
        var box = target.getBoundingBox();
        Vector near = new Vector(Math.clamp(eye.getX(), box.getMinX(), box.getMaxX()), Math.clamp(eye.getY(), box.getMinY(), box.getMaxY()),
                Math.clamp(eye.getZ(), box.getMinZ(), box.getMaxZ()));
        if (near.distanceSquared(eye) > REACH * REACH) return false;
        Vector to = box.getCenter().subtract(eye).setY(0);
        Vector facing = new Vector(-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw)));
        return to.lengthSquared() < 0.25 || to.normalize().dot(facing) > 0.6;
    }

    // ------------------------------------------------------------ Fernkampf

    private void shoot(Location seen) {
        if (drawing < 0) {
            if (now < attackAt) return;
            drawing = 0;
            body.startUsingItem(EquipmentSlot.HAND);
            return;
        }
        boolean crossbow = kit.ranged().def.material() == Material.CROSSBOW;
        if (++drawing < (crossbow ? 25 : 20) + skill.attackPause) return;
        stopDrawing();
        attackAt = now + 6 + skill.attackPause;

        double speed = crossbow ? 3.15 : 3.0;
        Location eye = body.getEyeLocation();
        Vector aim = seen.toVector().add(new Vector(0, target.getHeight() * 0.6, 0));
        double flight = aim.distance(eye.toVector()) / (speed * 0.95);
        if (memory.size() > 1 && skill.ordinal() >= NpcSkill.ERFAHREN.ordinal()) { // dorthin zielen, wo der Gegner gleich ist
            Vector run = memory.peekLast().toVector().subtract(seen.toVector()).setY(0).multiply(1.0 / (memory.size() - 1));
            aim.add(run.multiply(flight + memory.size() - 1));
        }
        aim.setY(aim.getY() + 0.025 * flight * flight); // Fallkurve
        Vector dir = aim.subtract(eye.toVector()).normalize();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double err = Math.toRadians(skill.spread) / 2;
        dir.add(new Vector(r.nextGaussian() * err, r.nextGaussian() * err * 0.6, r.nextGaussian() * err)).normalize();
        Arrow arrow = body.launchProjectile(Arrow.class, dir.multiply(speed));
        arrow.setCritical(true); // voll gespannt
        plugin.combat().loose(body, arrow, kit.ranged());
        body.getWorld().playSound(eye, crossbow ? Sound.ITEM_CROSSBOW_SHOOT : Sound.ENTITY_ARROW_SHOOT, 1f, 1f);
    }

    private void stopDrawing() {
        drawing = -1;
        body.clearActiveItem();
    }

    // ------------------------------------------------------------ Artefakte

    private void useArtifact(Location seen, double dist) {
        List<Gear> arts = new ArrayList<>(kit.artifacts());
        Collections.shuffle(arts);
        for (Gear g : arts) {
            String id = g.def.id();
            if (!isReady(id)) continue;
            // Wer wenig Übung hat, zündet auch mal im falschen Moment
            if (!fits(id, dist) && rnd() >= (1 - skill.accuracy) * 0.15) continue;
            aimAt(seen);
            if (!plugin.abilities().activate(body, g)) continue;
            body.swingMainHand();
            stagger = id.equals("windschritt") ? 7 : stagger;
            driven = null;
            lock(id, plugin.catalog().artifactCooldown(id) * plugin.dungeon().cooldownFactor(body) * 20);
            artifactAt = now + (int) (skill.artifactGap * (0.6 + 0.8 * rnd()));
            return;
        }
    }

    /** Auf die Füße des Gegners zielen, mit der Streuung seines Könnens. */
    private void aimAt(Location seen) {
        Vector v = seen.toVector().add(new Vector(0, 0.1, 0)).subtract(body.getEyeLocation().toVector());
        ThreadLocalRandom r = ThreadLocalRandom.current();
        yaw = Math.toDegrees(Math.atan2(-v.getX(), v.getZ())) + r.nextGaussian() * skill.spread;
        pitch = Math.toDegrees(-Math.atan2(v.getY(), Math.hypot(v.getX(), v.getZ()))) + r.nextGaussian() * skill.spread * 0.3;
        turn();
    }

    /** Lohnt sich das Artefakt in dieser Lage? Reichweiten kommen aus artifacts.yml. */
    private boolean fits(String id, double dist) {
        ConfigurationSection c = plugin.catalog().artifact(id);
        double radius = c.getDouble("radius", 4), range = c.getDouble("range", 9);
        return switch (id) {
            case "heilkreis" -> health() < 0.65;
            case "bollwerkglocke" -> health() < 0.8 && dist < 8;
            case "windschritt" -> dist > 7;
            case "schattensprung" -> dist > c.getDouble("distance", 7) - 1;
            case "erdstoss", "raureifring" -> dist < radius - 0.7;
            case "klingenwirbel" -> dist < radius + 0.4;
            case "zeitsanduhr" -> dist < radius - 2;
            case "flammenwelle", "dornenranke", "donnerruf", "irrlichtlaterne" -> dist < range - 0.7;
            case "glutmeteor", "giftnebel", "sternenanker", "pfeilhagel" -> dist < 15;
            default -> dist < 10;
        };
    }

    // ------------------------------------------------------------ Tränke

    private void drink(double dist) {
        if (health() < skill.healBelow && isReady("heiltrank")) {
            double max = plugin.dungeon().maxHealthOf(body);
            body.setHealth(Math.min(max, body.getHealth() + max * plugin.getConfig().getDouble("potion.heal-percent", 45) / 100.0));
            body.setFireTicks(0);
            gulp();
            body.getWorld().spawnParticle(Particle.HEART, body.getLocation().add(0, 1.8, 0), 5, 0.4, 0.3, 0.4);
            lock("heiltrank", plugin.getConfig().getInt("potion.cooldown-seconds", 25) * 20);
            return;
        }
        for (Tonic t : kit.tonics()) {
            String key = "tonic_" + t.id();
            if (!isReady(key) || !wants(t, dist)) continue;
            plugin.tonics().apply(body, t);
            if (t.effect() == Tonic.Effect.COOLDOWN) for (Gear g : kit.artifacts()) ready.remove(g.def.id());
            TonicManager.splash(body, t);
            gulp();
            lock(key, t.cooldown() * 20);
            for (Tonic o : kit.tonics()) {
                String k = "tonic_" + o.id();
                if (o != t && ready.getOrDefault(k, 0) < now + plugin.tonics().sharedLockSeconds() * 20) lock(k, plugin.tonics().sharedLockSeconds() * 20);
            }
            return;
        }
    }

    private void gulp() {
        body.getWorld().playSound(body.getLocation(), Sound.ENTITY_GENERIC_DRINK, 1f, 1.1f);
        attackAt = Math.max(attackAt, now + 8);
    }

    private boolean wants(Tonic t, double dist) {
        return switch (t.effect()) {
            case DAMAGE, LIFESTEAL, THORNS -> dist < 7;
            case SPEED -> dist > 5;
            case DEFENSE, ABSORB -> dist < 8 && health() < 0.9;
            case REGEN -> health() < 0.7;
            case STEALTH -> health() < 0.45;
            case COOLDOWN -> kit.artifacts().stream().filter(g -> !isReady(g.def.id())).count() >= Math.min(2, Math.max(1, kit.artifacts().size()));
        };
    }

    // ------------------------------------------------------------ Ende

    /** Kampf vorbei: stehen bleiben; der Unterlegene liegt am Boden. */
    void stop(boolean defeated) {
        if (!body.isValid()) return;
        stopDrawing();
        plugin.tonics().cleanup(body);
        plugin.abilities().cleanup(body);
        body.clearActivePotionEffects();
        body.setFireTicks(0);
        body.setVelocity(new Vector());
        if (defeated) body.setPose(Pose.SLEEPING, true);
        else body.swingMainHand();
    }

    void remove() {
        plugin.tonics().cleanup(body);
        plugin.abilities().cleanup(body);
        if (!body.isValid()) return;
        body.getWorld().spawnParticle(Particle.POOF, body.getLocation().add(0, 0.6, 0), 20, 0.3, 0.5, 0.3, 0.03);
        body.remove();
    }
}
