package de.dungeoncrawler.mission;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.bedrock.Bedrock;
import de.dungeoncrawler.core.Keys;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.gear.GearType;
import de.dungeoncrawler.mission.mechanic.Mechanics;
import de.dungeoncrawler.util.Serial;
import de.dungeoncrawler.util.Text;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.AbstractSkeleton;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Lädt Missionen, startet Durchgänge und steuert die Wellen. */
public final class MissionManager implements Listener {
    private static final double PARTY_RADIUS = 10;
    /** So lange können eingeladene Spieler annehmen; so lange läuft dann auch der Countdown. */
    private static final int INVITE_SECONDS = 20;

    private final DungeonCrawler plugin;
    private final Map<String, MissionDef> missions = new LinkedHashMap<>();
    private final Map<String, Difficulty> difficulties = new LinkedHashMap<>();
    private final List<MissionRun> runs = new ArrayList<>();
    private final Map<UUID, MissionRun> byPlayer = new HashMap<>();
    /** Offene Einladungen: eingeladener Spieler -> Durchgang, zu dem er eingeladen wurde. */
    private final Map<UUID, MissionRun> invites = new HashMap<>();
    /** Spieler, deren Mission gerade auf den Bau ihrer Struktur wartet. */
    private final java.util.Set<UUID> waitingForBuild = new java.util.HashSet<>();
    private final Mechanics mechanics;
    private YamlConfiguration yml;

    public MissionManager(DungeonCrawler plugin) {
        this.plugin = plugin;
        this.mechanics = new Mechanics(plugin);
    }

    public Mechanics mechanics() {
        return mechanics;
    }

    // ------------------------------------------------------------ Laden / Speichern

    public void load(YamlConfiguration y) {
        this.yml = y;
        missions.clear();
        ConfigurationSection sec = y.getConfigurationSection("missions");
        if (sec != null) {
            for (String id : sec.getKeys(false)) {
                try {
                    missions.put(id, parse(id, sec.getConfigurationSection(id)));
                } catch (Exception e) {
                    plugin.getLogger().warning("missions.yml: Mission '" + id + "' fehlerhaft: " + e.getMessage());
                }
            }
        }
        difficulties.clear();
        ConfigurationSection d = plugin.getConfig().getConfigurationSection("difficulties");
        if (d != null) {
            for (String id : d.getKeys(false)) {
                ConfigurationSection s = d.getConfigurationSection(id);
                difficulties.put(id, new Difficulty(id, s.getString("name", id), s.getDouble("mob-health", 1),
                        s.getDouble("mob-damage", 1), s.getDouble("rewards", 1), s.getInt("power-bonus", 0)));
            }
        }
        if (difficulties.isEmpty()) difficulties.put("normal", Difficulty.DEFAULT);
    }

    private MissionDef parse(String id, ConfigurationSection s) {
        List<MissionDef.Wave> waves = new ArrayList<>();
        for (Map<?, ?> w : s.getMapList("waves")) {
            Map<String, Integer> mobs = new LinkedHashMap<>();
            if (w.get("mobs") instanceof Map<?, ?> m) {
                for (Map.Entry<?, ?> e : m.entrySet()) {
                    String t = mobId(String.valueOf(e.getKey()));
                    if (t != null) mobs.put(t, Integer.parseInt(String.valueOf(e.getValue())));
                }
            }
            String boss = w.get("boss") == null ? null : mobId(String.valueOf(w.get("boss")));
            waves.add(new MissionDef.Wave(mobs, boss));
        }
        List<Location> spawns = new ArrayList<>();
        for (String str : s.getStringList("spawns")) {
            Location l = Serial.location(str);
            if (l != null) spawns.add(l);
        }
        Material icon = Material.matchMaterial(s.getString("icon", "MAP"));
        return new MissionDef(id, s.getString("name", id), icon == null ? Material.MAP : icon,
                s.getStringList("description"), Serial.location(s.getString("start", "")), spawns,
                s.getInt("lives", 3), s.getInt("power", 1), s.getInt("reward-crystals", 100),
                s.getInt("reward-items", 1), waves, s.getString("structure", ""), mechanic(id, s.getString("mechanic", "")));
    }

    private String mechanic(String mission, String id) {
        if (id.isBlank() || Mechanics.known(id)) return id;
        plugin.getLogger().warning("missions.yml: Unbekannte Besonderheit bei '" + mission + "': " + id);
        return "";
    }

    /** Spezialgegner-ID (klein) oder Vanilla-Typ (groß); null wenn unbekannt. */
    private String mobId(String name) {
        String n = name.trim();
        if (plugin.mobs().has(n)) return n.toLowerCase();
        EntityType t = entityType(n);
        return t == null ? null : t.name();
    }

    private EntityType entityType(String name) {
        try {
            EntityType t = EntityType.valueOf(name.trim().toUpperCase());
            if (t.isSpawnable() && t.isAlive()) return t;
        } catch (IllegalArgumentException ignored) {
        }
        plugin.getLogger().warning("missions.yml: Unbekannter Monstertyp/Spezialgegner: " + name);
        return null;
    }

    private void saveYml() {
        try {
            yml.save(new File(plugin.getDataFolder(), "missions.yml"));
        } catch (IOException e) {
            plugin.getLogger().severe("missions.yml konnte nicht gespeichert werden: " + e.getMessage());
        }
        load(yml);
    }

    public boolean create(String id) {
        if (yml.isConfigurationSection("missions." + id)) return false;
        String base = "missions." + id;
        yml.set(base + ".name", id);
        yml.set(base + ".icon", "MAP");
        yml.set(base + ".description", List.of("Eine neue Mission."));
        yml.set(base + ".start", "");
        yml.set(base + ".spawns", List.of());
        yml.set(base + ".lives", 3);
        yml.set(base + ".power", 1);
        yml.set(base + ".reward-crystals", 100);
        yml.set(base + ".reward-items", 1);
        yml.set(base + ".waves", List.of(Map.of("mobs", Map.of("ZOMBIE", 5)), Map.of("mobs", Map.of("SKELETON", 4, "ZOMBIE", 4))));
        saveYml();
        return true;
    }

    public boolean setStart(String id, Location l) {
        if (!missions.containsKey(id)) return false;
        yml.set("missions." + id + ".start", Serial.location(l));
        saveYml();
        return true;
    }

    public boolean addSpawn(String id, Location l) {
        if (!missions.containsKey(id)) return false;
        List<String> list = new ArrayList<>(yml.getStringList("missions." + id + ".spawns"));
        list.add(Serial.location(l));
        yml.set("missions." + id + ".spawns", list);
        saveYml();
        return true;
    }

    public boolean clearSpawns(String id) {
        if (!missions.containsKey(id)) return false;
        yml.set("missions." + id + ".spawns", List.of());
        saveYml();
        return true;
    }

    public Collection<MissionDef> all() {
        return missions.values();
    }

    public MissionDef get(String id) {
        return missions.get(id);
    }

    public Collection<Difficulty> difficulties() {
        return difficulties.values();
    }

    public Difficulty difficulty(String id) {
        return difficulties.getOrDefault(id, difficulties.values().iterator().next());
    }

    /** Zusätzliche Stärke für Waffen-Drops aus einem Missionsdurchgang (0 außerhalb von Missionen). */
    public int lootPowerBonus(String runId, int playerLevel) {
        if (runId == null) return 0;
        for (MissionRun run : runs) {
            if (run.id.toString().equals(runId)) return run.def.power() + run.difficulty.powerBonus() - playerLevel + 1;
        }
        return 0;
    }

    /** Spieler im Durchgang mit dieser ID (steht als Keys.RUN an den Gegnern); leer, wenn es ihn nicht gibt. */
    public List<Player> playersOf(String runId) {
        if (runId != null) for (MissionRun run : runs) if (run.id.toString().equals(runId)) return players(run);
        return List.of();
    }

    /** Läuft gerade ein Durchgang dieser Mission? */
    public boolean running(String missionId) {
        for (MissionRun r : runs) if (r.def.id().equals(missionId)) return true;
        return false;
    }

    public boolean inRun(Player p) {
        return byPlayer.containsKey(p.getUniqueId());
    }

    /** Startbar? Mit Missions-Struktur reichen Wellen, sonst braucht es einen gesetzten Startpunkt. */
    public boolean ready(MissionDef def) {
        if (def.waves().isEmpty()) return false;
        return plugin.structures().uses(def) || def.start() != null;
    }

    // ------------------------------------------------------------ Start

    public void start(Player leader, MissionDef def, Difficulty diff) {
        if (!ready(def)) {
            Text.send(leader, "<red>Diese Mission ist noch nicht eingerichtet. Admin: /dc mission start-setzen " + def.id());
            return;
        }
        if (inRun(leader)) {
            Text.send(leader, "<red>Du bist bereits in einer Mission. Verlassen mit /dc verlassen");
            return;
        }
        if (plugin.arena().inDuel(leader)) {
            Text.send(leader, "<red>Du bist gerade in einem Duell.");
            return;
        }
        Location start;
        List<Location> spawns;
        var structures = plugin.structures();
        if (structures.uses(def)) {
            var placed = structures.placed(def.id());
            boolean grow = placed != null && structures.outdated(def.id());
            boolean wall = placed != null && !grow && structures.needsBarrier(def.id());
            if (placed == null || grow || wall) {
                // Erster Start (oder Struktur aus älterer Version vergrößern): bauen, danach geht es von selbst los
                if (!waitingForBuild.add(leader.getUniqueId())) {
                    Text.send(leader, "<gray>Die Struktur wird gerade errichtet, einen Moment ...");
                    return;
                }
                if (wall) Text.send(leader, "<gray>Die Struktur für <gold>" + def.name() + "</gold> bekommt ihre Barriere ...");
                else Text.send(leader, grow
                        ? "<gray>Die " + structures.design(def).name() + " für <gold>" + def.name() + "</gold> wird erweitert ..."
                        : "<gold>Zum ersten Mal hier!</gold> <gray>Die " + structures.design(def).name()
                        + " für <gold>" + def.name() + "</gold> wird errichtet ...");
                structures.ensure(def, () -> {
                    waitingForBuild.remove(leader.getUniqueId());
                    if (leader.isOnline() && plugin.dungeon().isActive(leader) && !inRun(leader)) start(leader, def, diff);
                }, err -> {
                    waitingForBuild.remove(leader.getUniqueId());
                    if (leader.isOnline()) Text.send(leader, "<red>" + err);
                });
                return;
            }
            start = placed.start();
            spawns = placed.spawns();
        } else {
            start = def.start();
            spawns = def.spawns();
        }
        MissionRun run = new MissionRun(def, diff, start, spawns);
        // Spieler in der Nähe werden nicht mehr mitgezogen, sondern bekommen eine Einladung.
        List<Player> nearby = new ArrayList<>();
        for (Player p : leader.getWorld().getPlayers()) {
            if (!p.equals(leader) && plugin.dungeon().isActive(p) && !inRun(p) && !plugin.arena().inDuel(p)
                    && p.getLocation().distanceSquared(leader.getLocation()) <= PARTY_RADIUS * PARTY_RADIUS) {
                nearby.add(p);
            }
        }
        if (!nearby.isEmpty()) run.timer = INVITE_SECONDS;
        runs.add(run);
        mechanics.start(run);
        join(run, leader);
        for (Player p : nearby) invite(run, leader, p);
        if (!nearby.isEmpty()) {
            Text.send(leader, nearby.size() == 1
                    ? nearby.get(0).getName() + " wurde eingeladen und hat " + INVITE_SECONDS + " Sekunden Zeit zum Annehmen."
                    : nearby.size() + " Spieler in der Nähe wurden eingeladen und haben " + INVITE_SECONDS + " Sekunden Zeit zum Annehmen.");
        }
        updateBar(run, "Mission beginnt in " + run.timer + " ...");
    }

    private void join(MissionRun run, Player p) {
        run.players.add(p.getUniqueId());
        byPlayer.put(p.getUniqueId(), run);
        p.closeInventory();
        p.teleport(run.start);
        p.setHealth(plugin.dungeon().maxHealthOf(p));
        p.showBossBar(run.bar);
        de.dungeoncrawler.util.Titles.show(p, "<gold>" + run.def.name(), run.difficulty.name() + " <gray>· " + run.players.size() + " Spieler", 300, 2500, 500);
        p.playSound(p.getLocation(), Sound.EVENT_RAID_HORN, 0.6f, 1f);
        mechanics.intro(run, p);
    }

    // ------------------------------------------------------------ Einladungen

    private void invite(MissionRun run, Player leader, Player p) {
        invites.put(p.getUniqueId(), run);
        Text.send(p, "<gold>" + leader.getName() + "</gold> startet die Mission <gold>" + run.def.name()
                + "</gold> <gray>(" + run.difficulty.name() + "<gray>)</gray>. Mitmachen?");
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, 1.4f);
        if (Bedrock.isBedrock(p)) { // Chat-Links lassen sich dort nicht anklicken
            p.sendMessage(Text.mm("  <green>/dc annehmen</green> <gray>oder</gray> <red>/dc ablehnen</red> <dark_gray>(läuft in "
                    + INVITE_SECONDS + " s ab)"));
            Bedrock.ask(p, "Mission: " + run.def.name(), leader.getName() + " startet die Mission " + run.def.name()
                            + " (" + Text.plain(Text.mm(run.difficulty.name())) + "). Möchtest du mitmachen?", "Annehmen", "Ablehnen",
                    yes -> {
                        if (yes) acceptInvite(p);
                        else declineInvite(p);
                    });
            return;
        }
        p.sendMessage(Text.mm("  <click:run_command:'/dc annehmen'><hover:show_text:'<green>Der Gruppe beitreten'>"
                + "<green><bold>[Annehmen]</bold></green></hover></click>   "
                + "<click:run_command:'/dc ablehnen'><hover:show_text:'<red>Einladung ablehnen'>"
                + "<red><bold>[Ablehnen]</bold></red></hover></click>   "
                + "<dark_gray>läuft in " + INVITE_SECONDS + " s ab"));
    }

    /** Offene Einladung, solange der Durchgang noch im Countdown ist. */
    private MissionRun openInvite(Player p) {
        MissionRun run = invites.get(p.getUniqueId());
        if (run == null) return null;
        if (!runs.contains(run) || run.state != MissionRun.State.COUNTDOWN) {
            invites.remove(p.getUniqueId());
            return null;
        }
        return run;
    }

    public void acceptInvite(Player p) {
        MissionRun run = openInvite(p);
        if (run == null) {
            Text.send(p, "<gray>Du hast keine offene Missions-Einladung.");
            return;
        }
        if (inRun(p)) {
            Text.send(p, "<red>Du bist bereits in einer Mission. Verlassen mit /dc verlassen");
            return;
        }
        if (plugin.arena().inDuel(p)) {
            Text.send(p, "<red>Du bist gerade in einem Duell.");
            return;
        }
        if (!plugin.dungeon().isActive(p)) {
            Text.send(p, "<red>Du musst im Dungeon sein, um beizutreten.");
            return;
        }
        invites.remove(p.getUniqueId());
        for (Player other : players(run)) Text.send(other, "<green>" + p.getName() + " ist der Mission beigetreten.");
        join(run, p);
        Text.send(p, "<green>Du bist der Mission beigetreten.");
    }

    public void declineInvite(Player p) {
        MissionRun run = openInvite(p);
        invites.remove(p.getUniqueId());
        if (run == null) {
            Text.send(p, "<gray>Du hast keine offene Missions-Einladung.");
            return;
        }
        Text.send(p, "Einladung abgelehnt.");
        for (Player other : players(run)) Text.send(other, "<gray>" + p.getName() + " hat die Einladung abgelehnt.");
    }

    /** Einladungen zu diesem Durchgang verfallen lassen (Countdown vorbei oder Mission beendet). */
    private void expireInvites(MissionRun run) {
        Iterator<Map.Entry<UUID, MissionRun>> it = invites.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, MissionRun> e = it.next();
            if (e.getValue() != run) continue;
            it.remove();
            Player p = Bukkit.getPlayer(e.getKey());
            if (p != null && p.isOnline()) Text.send(p, "<gray>Die Einladung zu <gold>" + run.def.name() + "</gold> ist abgelaufen.");
        }
    }

    private List<Player> players(MissionRun run) {
        List<Player> out = new ArrayList<>();
        for (UUID id : run.players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) out.add(p);
        }
        return out;
    }

    // ------------------------------------------------------------ Ablauf (jede Sekunde)

    public void tick() {
        for (MissionRun run : new ArrayList<>(runs)) {
            if (run.players.isEmpty()) {
                end(run);
                continue;
            }
            switch (run.state) {
                case COUNTDOWN, BETWEEN -> {
                    run.timer--;
                    if (run.timer <= 0) {
                        if (run.state == MissionRun.State.COUNTDOWN) expireInvites(run);
                        spawnNextWave(run);
                    }
                    else updateBar(run, (run.state == MissionRun.State.COUNTDOWN ? "Mission beginnt" : "Nächste Welle")
                            + " in " + run.timer + " ...");
                }
                case FIGHTING -> fightTick(run);
                case ENDING -> {
                    run.timer--;
                    if (run.timer <= 0) end(run);
                }
            }
        }
    }

    private void fightTick(MissionRun run) {
        List<Player> ps = players(run);
        Iterator<UUID> it = run.mobs.iterator();
        while (it.hasNext()) {
            Entity e = Bukkit.getEntity(it.next());
            if (e == null || !e.isValid() || e.isDead()) {
                it.remove();
                continue;
            }
            Player nearest = nearest(ps, e.getLocation());
            if (nearest == null) continue;
            if (e.getLocation().distanceSquared(nearest.getLocation()) > 45 * 45) {
                e.teleport(spawnPoint(run));
            } else if (e instanceof Mob mob && (mob.getTarget() == null || !mob.getTarget().isValid())) {
                mob.setTarget(nearest);
            }
        }
        if (run.mobs.isEmpty()) {
            if (run.lastWave()) {
                victory(run);
            } else {
                run.state = MissionRun.State.BETWEEN;
                run.timer = 5;
                for (Player p : ps) {
                    de.dungeoncrawler.util.Titles.show(p, "<green>Welle geschafft!", "<gray>Nächste Welle in 5 Sekunden", 200, 1500, 300);
                    p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1.4f);
                }
            }
            return;
        }
        updateBar(run, null);
    }

    private Player nearest(List<Player> ps, Location l) {
        Player best = null;
        double bd = Double.MAX_VALUE;
        for (Player p : ps) {
            if (!p.getWorld().equals(l.getWorld()) || p.isDead()) continue;
            double d = p.getLocation().distanceSquared(l);
            if (d < bd) {
                bd = d;
                best = p;
            }
        }
        return best;
    }

    private void updateBar(MissionRun run, String override) {
        int waves = run.def.waves().size();
        String text = override != null ? override
                : "Welle " + (run.wave + 1) + "/" + waves + "  ·  Gegner: " + run.mobs.size();
        run.bar.name(Text.mm("<gold>" + run.def.name() + " <dark_gray>| <white>" + text
                + " <dark_gray>| <red>❤ " + run.lives));
        run.bar.progress(run.state == MissionRun.State.FIGHTING && run.waveTotal > 0
                ? Math.max(0f, Math.min(1f, run.mobs.size() / (float) run.waveTotal)) : 1f);
        run.bar.color(run.state == MissionRun.State.FIGHTING ? BossBar.Color.RED : BossBar.Color.YELLOW);
    }

    private void spawnNextWave(MissionRun run) {
        run.wave++;
        run.state = MissionRun.State.FIGHTING;
        MissionDef.Wave wave = run.def.waves().get(run.wave);
        double scale = 1 + 0.5 * (run.players.size() - 1);
        for (Map.Entry<String, Integer> e : wave.mobs().entrySet()) {
            int count = (int) Math.ceil(e.getValue() * scale);
            for (int i = 0; i < count; i++) spawnMob(run, e.getKey(), false);
        }
        if (wave.boss() != null) spawnMob(run, wave.boss(), true);
        run.waveTotal = Math.max(1, run.mobs.size());
        for (Player p : players(run)) {
            de.dungeoncrawler.util.Titles.show(p, wave.boss() != null ? "<red>Bosswelle!" : "<gold>Welle " + (run.wave + 1), "<gray>" + run.waveTotal + " Gegner", 200, 1500, 300);
            p.playSound(p.getLocation(), wave.boss() != null ? Sound.ENTITY_WITHER_SPAWN : Sound.EVENT_RAID_HORN,
                    wave.boss() != null ? 0.5f : 0.6f, 1f);
        }
        updateBar(run, null);
    }

    /** Zusätzlicher Gegner durch die Besonderheit einer Mission: gehört zur Welle, lässt aber nichts fallen. */
    public LivingEntity spawnExtra(MissionRun run, String id, Location l, double health) {
        if (run.state != MissionRun.State.FIGHTING || !(spawnMob(run, id, false, l) instanceof LivingEntity e)) return null;
        e.getPersistentDataContainer().set(Keys.NOLOOT, PersistentDataType.STRING, "1");
        e.setHealth(Math.max(1, e.getHealth() * health));
        run.waveTotal = Math.max(run.waveTotal, run.mobs.size());
        return e;
    }

    private Entity spawnMob(MissionRun run, String id, boolean boss) {
        return spawnMob(run, id, boss, spawnPoint(run));
    }

    private Entity spawnMob(MissionRun run, String id, boolean boss, Location l) {
        if (plugin.mobs().has(id)) {
            // Spezialgegner/Boss: eigene Grundwerte, nur Schwierigkeit und Missionsstärke kommen dazu
            double hpMult = run.difficulty.mobHealth() * (1 + run.def.power() * 0.04) * (1 + 0.5 * (run.players.size() - 1) * (boss ? 1 : 0));
            double dmgMult = run.difficulty.mobDamage() * (1 + run.def.power() * 0.03);
            var am = plugin.mobs().spawn(id, l, e -> {
                var pdc = e.getPersistentDataContainer();
                pdc.set(Keys.RUN, PersistentDataType.STRING, run.id.toString());
                pdc.set(Keys.DMG_MULT, PersistentDataType.DOUBLE, dmgMult);
                if (boss) pdc.set(Keys.BOSS, PersistentDataType.STRING, "1");
                AttributeInstance hp = e.getAttribute(Attribute.MAX_HEALTH);
                if (hp != null && hpMult != 1) {
                    hp.addModifier(new AttributeModifier(Keys.MOD_MOB_HEALTH, hpMult - 1, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
                }
            });
            if (am.entity instanceof Mob mob) mob.setTarget(nearest(players(run), am.entity.getLocation()));
            l.getWorld().spawnParticle(Particle.LARGE_SMOKE, l.clone().add(0, 0.5, 0), 10, 0.3, 0.5, 0.3, 0.02);
            run.mobs.add(am.entity.getUniqueId());
            return am.entity;
        }
        EntityType type = EntityType.valueOf(id);
        Class<? extends Entity> cls = type.getEntityClass();
        if (cls == null) return null;
        double hpMult = run.difficulty.mobHealth() * (1 + run.def.power() * 0.04) * (boss ? 6 : 1);
        double dmgMult = run.difficulty.mobDamage() * (1 + run.def.power() * 0.03) * (boss ? 1.5 : 1);
        Entity ent = l.getWorld().spawn(l, cls, e -> {
            var pdc = e.getPersistentDataContainer();
            pdc.set(Keys.RUN, PersistentDataType.STRING, run.id.toString());
            pdc.set(Keys.DMG_MULT, PersistentDataType.DOUBLE, dmgMult);
            if (boss) pdc.set(Keys.BOSS, PersistentDataType.STRING, "1");
            if (e instanceof LivingEntity le) {
                le.setRemoveWhenFarAway(false);
                AttributeInstance hp = le.getAttribute(Attribute.MAX_HEALTH);
                if (hp != null && hpMult != 1) {
                    hp.addModifier(new AttributeModifier(Keys.MOD_MOB_HEALTH, hpMult - 1,
                            AttributeModifier.Operation.MULTIPLY_SCALAR_1));
                }
                if (le.getEquipment() != null) {
                    for (EquipmentSlot slot : EquipmentSlot.values()) {
                        try {
                            le.getEquipment().setDropChance(slot, 0f);
                        } catch (Exception ignored) { // nicht jeder Slot existiert bei jedem Mob
                        }
                    }
                }
            }
            if (e instanceof Zombie z) z.setShouldBurnInDay(false);
            if (e instanceof AbstractSkeleton s) s.setShouldBurnInDay(false);
            if (boss) {
                e.customName(Text.mm("<red><b>" + bossName(type)));
                e.setCustomNameVisible(true);
                e.setGlowing(true);
            }
        });
        if (ent instanceof LivingEntity le) {
            AttributeInstance hp = le.getAttribute(Attribute.MAX_HEALTH);
            if (hp != null) le.setHealth(hp.getValue());
            if (le instanceof Mob mob) mob.setTarget(nearest(players(run), le.getLocation()));
        }
        l.getWorld().spawnParticle(Particle.LARGE_SMOKE, l.clone().add(0, 0.5, 0), 10, 0.3, 0.5, 0.3, 0.02);
        run.mobs.add(ent.getUniqueId());
        return ent;
    }

    /** Beschwörung eines Gegners zählt zur laufenden Welle. */
    public void track(String runId, Entity e) {
        for (MissionRun run : runs) {
            if (run.id.toString().equals(runId) && run.state == MissionRun.State.FIGHTING) {
                run.mobs.add(e.getUniqueId());
                run.waveTotal = Math.max(run.waveTotal, run.mobs.size());
            }
        }
    }

    private String bossName(EntityType type) {
        return switch (type) {
            case VINDICATOR -> "Grubenvogt";
            case EVOKER -> "Sumpfbeschwörer";
            case RAVAGER -> "Eisbrecher";
            case IRON_GOLEM -> "Steinwächter";
            default -> "Wächter";
        };
    }

    /** Spawnpunkt: aus der Liste oder zufällig im Ring um den Start (sicherer Boden gesucht). */
    private Location spawnPoint(MissionRun run) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (!run.spawns.isEmpty()) {
            return run.spawns.get(r.nextInt(run.spawns.size())).clone().add(r.nextDouble(-0.4, 0.4), 0, r.nextDouble(-0.4, 0.4));
        }
        Location start = run.start;
        for (int attempt = 0; attempt < 12; attempt++) {
            double a = r.nextDouble(Math.PI * 2), d = r.nextDouble(8, 14);
            Location c = start.clone().add(Math.cos(a) * d, 0, Math.sin(a) * d);
            Location safe = safeY(c);
            if (safe != null) return safe;
        }
        return start.clone();
    }

    private Location safeY(Location c) {
        World w = c.getWorld();
        int bx = c.getBlockX(), bz = c.getBlockZ(), by = c.getBlockY();
        for (int dy = 0; dy <= 6; dy++) {
            for (int sign : new int[]{1, -1}) {
                int y = by + dy * sign;
                Block feet = w.getBlockAt(bx, y, bz);
                if (feet.isPassable() && !feet.isLiquid() && feet.getRelative(0, 1, 0).isPassable()
                        && feet.getRelative(0, -1, 0).getType().isSolid()) {
                    return new Location(w, bx + 0.5, y, bz + 0.5);
                }
            }
        }
        return null;
    }

    // ------------------------------------------------------------ Ende

    private void victory(MissionRun run) {
        run.state = MissionRun.State.ENDING;
        run.timer = 8;
        run.victory = true;
        double f = run.difficulty.rewards();
        int crystals = (int) Math.round(run.def.rewardCrystals() * f);
        int xp = (int) Math.round(40 * run.def.waves().size() * f);
        for (Player p : players(run)) {
            Profile prof = plugin.dungeon().profile(p);
            plugin.dungeon().addCrystals(p, crystals);
            plugin.dungeon().addXp(p, xp);
            List<String> got = new ArrayList<>();
            for (int i = 0; i < run.def.rewardItems(); i++) {
                ItemStack it = plugin.shops().rollItem(p, EnumSet.allOf(GearType.class),
                        run.def.power() + run.difficulty.powerBonus() - prof.level + 1);
                if (it == null) continue;
                if (prof.stashFull()) {
                    plugin.dungeon().addCrystals(p, 25);
                    got.add("<#7ff0dc>25 Kristalle <dark_gray>(Lager voll)");
                } else {
                    prof.stash.add(it);
                    got.add(Text.plain(it.getItemMeta().itemName()));
                }
            }
            de.dungeoncrawler.util.Titles.show(p, "<gold>Mission geschafft!", "<#7ff0dc>+" + crystals + " Kristalle <gray>· +" + xp + " EP", 300, 4000, 800);
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1f);
            p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 60, 0.6, 1, 0.6, 0.3);
            Text.send(p, "<gold>Belohnung:</gold> " + crystals + " Kristalle, " + xp + " EP"
                    + (got.isEmpty() ? "" : ", " + String.join(", ", got)) + " <dark_gray>(Lager)");
            plugin.quests().onMission(p, run);
        }
        updateBar(run, "<green>Geschafft! Rückkehr ins Lager ...");
    }

    private void fail(MissionRun run, Player fallen) {
        run.state = MissionRun.State.ENDING;
        run.timer = 4;
        run.lives = 0;
        // Wer den letzten Treffer bekommen hat, sieht bis zur Rückkehr ins Lager eine leere Lebenskugel (0),
        // auch wenn er technisch nicht stirbt.
        if (fallen != null) {
            fallen.setHealth(Math.min(fallen.getHealth(), 1));
            de.dungeoncrawler.hud.HudTask.showZero(fallen, (run.timer + 2) * 1000L);
        }
        for (Player p : players(run)) {
            de.dungeoncrawler.util.Titles.show(p, "<red><b>Mission gescheitert", "<gray>Keine Leben mehr übrig <dark_gray>(<red>❤ 0<dark_gray>)", 300, 2500, 500);
            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_DEATH, 0.4f, 1.2f);
        }
        removeMobs(run);
        updateBar(run, "<red>Gescheitert");
    }

    private void end(MissionRun run) {
        runs.remove(run);
        mechanics.end(run);
        expireInvites(run);
        removeMobs(run);
        Location camp = plugin.dungeon().camp();
        for (Player p : players(run)) {
            byPlayer.remove(p.getUniqueId());
            p.hideBossBar(run.bar);
            if (camp != null && plugin.dungeon().isActive(p)) p.teleport(camp);
            de.dungeoncrawler.hud.HudTask.clearZero(p);
            if (!p.isDead()) p.setHealth(plugin.dungeon().maxHealthOf(p));
        }
        for (UUID id : run.players) byPlayer.remove(id);
        run.players.clear();
    }

    private void removeMobs(MissionRun run) {
        for (UUID id : run.mobs) {
            Entity e = Bukkit.getEntity(id);
            if (e != null) e.remove();
        }
        run.mobs.clear();
    }

    public void stopAll(String reason) {
        for (MissionRun run : new ArrayList<>(runs)) {
            for (Player p : players(run)) Text.send(p, "<red>Mission abgebrochen: " + reason);
            end(run);
        }
    }

    /** Spieler verlässt die Mission (Logout, Weltwechsel, /dc verlassen). */
    public void onLeave(Player p) {
        invites.remove(p.getUniqueId());
        MissionRun run = byPlayer.remove(p.getUniqueId());
        if (run == null) return;
        mechanics.leave(run, p);
        run.players.remove(p.getUniqueId());
        p.hideBossBar(run.bar);
        for (Player other : players(run)) Text.send(other, "<gray>" + p.getName() + " hat die Mission verlassen.");
        if (run.players.isEmpty()) end(run);
    }

    public void leave(Player p) {
        if (!inRun(p)) {
            Text.send(p, "<gray>Du bist in keiner Mission.");
            return;
        }
        onLeave(p);
        Location camp = plugin.dungeon().camp();
        if (camp != null) p.teleport(camp);
        Text.send(p, "Du hast die Mission verlassen.");
    }

    // ------------------------------------------------------------ Events

    /** Tödlicher Schaden in einer Mission: kein Tod, sondern ein Leben der Gruppe wird verbraucht. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLethal(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        MissionRun run = byPlayer.get(p.getUniqueId());
        if (run == null || e.getFinalDamage() < p.getHealth()) return;
        e.setCancelled(true);
        if (run.state == MissionRun.State.ENDING) {
            p.setHealth(Math.max(1, Math.min(p.getHealth(), 1)));
            if (!run.victory) de.dungeoncrawler.hud.HudTask.showZero(p, (run.timer + 2) * 1000L);
            return;
        }
        if (run.lives <= 0) {
            fail(run, p);
            return;
        }
        run.lives--;
        p.setHealth(plugin.dungeon().maxHealthOf(p));
        p.setFireTicks(0);
        p.setFallDistance(0);
        p.teleport(run.start);
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 60, 4, false, false, true));
        for (Player other : players(run)) {
            de.dungeoncrawler.util.Titles.show(other, "<red>" + p.getName() + " ist gefallen!", run.lives > 0 ? "<gray>Verbleibende Leben: <red>" + run.lives
                    : "<gray>Verbleibende Leben: <red>0</red> – der nächste Sturz beendet die Mission!", 200, 1500, 300);
            other.playSound(other.getLocation(), Sound.ENTITY_PLAYER_HURT_ON_FIRE, 0.7f, 0.7f);
        }
        updateBar(run, null);
    }

    @EventHandler
    public void onMobDeath(EntityDeathEvent e) {
        String runId = Keys.str(e.getEntity(), Keys.RUN);
        if (runId == null) return;
        for (MissionRun run : runs) {
            if (run.id.toString().equals(runId)) {
                run.mobs.remove(e.getEntity().getUniqueId());
                if (run.state == MissionRun.State.FIGHTING) updateBar(run, null);
            }
        }
    }
}
