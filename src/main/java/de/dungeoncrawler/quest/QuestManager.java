package de.dungeoncrawler.quest;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.ability.Abilities;
import de.dungeoncrawler.bedrock.Bedrock;
import de.dungeoncrawler.core.Keys;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.gear.GearType;
import de.dungeoncrawler.gear.ItemDef;
import de.dungeoncrawler.hud.HudTask;
import de.dungeoncrawler.mission.Difficulty;
import de.dungeoncrawler.mission.MissionRun;
import de.dungeoncrawler.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** Quests aus quests.yml: Auswahl pro Tag und Woche, Fortschritt und Belohnungen. */
public final class QuestManager {
    /** Mehr passen nicht in eine Reihe des Quest-Menüs. */
    public static final int MAX_ACTIVE = 5;
    private static final int STASH_FULL_CRYSTALS = 25;

    private final DungeonCrawler plugin;
    private final Map<String, QuestDef> quests = new LinkedHashMap<>();
    private boolean enabled;
    private int dailyCount, weeklyCount, resetHour;
    private double levelBonus;

    public QuestManager(DungeonCrawler plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------ Laden

    public void load(YamlConfiguration y) {
        quests.clear();
        enabled = y.getBoolean("settings.enabled", true);
        dailyCount = Math.clamp(y.getInt("settings.daily-count", 3), 0, MAX_ACTIVE);
        weeklyCount = Math.clamp(y.getInt("settings.weekly-count", 2), 0, MAX_ACTIVE);
        resetHour = Math.clamp(y.getInt("settings.reset-hour", 4), 0, 23);
        levelBonus = Math.max(0, y.getDouble("settings.level-bonus", 0.04));
        ConfigurationSection sec = y.getConfigurationSection("quests");
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(id);
            if (s == null || !s.getBoolean("enabled", true)) continue;
            try {
                quests.put(id, parse(id, s));
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("quests.yml: Quest '" + id + "' fehlerhaft: " + e.getMessage());
            }
        }
    }

    private QuestDef parse(String id, ConfigurationSection s) {
        QuestDef.Goal goal = QuestDef.Goal.valueOf(s.getString("goal", "").toUpperCase(Locale.ROOT));
        QuestDef.Group group = QuestDef.Group.valueOf(s.getString("group", "").toUpperCase(Locale.ROOT));
        Set<String> targets = new LinkedHashSet<>();
        for (String t : s.isList("target") ? s.getStringList("target") : List.of(s.getString("target", "any"))) {
            targets.add(t.trim().toLowerCase(Locale.ROOT));
        }
        if (targets.contains("any")) targets.clear();
        String weapon = s.getString("weapon", "");
        String difficulty = s.getString("difficulty", "");
        if (!difficulty.isEmpty() && rank(difficulty) < 0) throw new IllegalArgumentException("Schwierigkeitsgrad '" + difficulty + "' gibt es nicht");
        String item = s.getString("reward.item", "");
        if (!item.isEmpty() && !item.equals("random") && plugin.catalog().get(item) == null) {
            throw new IllegalArgumentException("Item '" + item + "' gibt es nicht");
        }
        Material icon = Material.matchMaterial(s.getString("icon", "PAPER"));
        return new QuestDef(id, s.getString("name", id), icon == null || !icon.isItem() ? Material.PAPER : icon,
                s.getString("description", ""), group, goal, Collections.unmodifiableSet(targets),
                weapon.isEmpty() ? null : QuestDef.Weapon.valueOf(weapon.toUpperCase(Locale.ROOT)),
                difficulty, s.getBoolean("flawless"), Math.max(1, s.getInt("amount", 1)),
                s.getInt("level", 1), s.getInt("max-level", Integer.MAX_VALUE),
                new QuestDef.Reward(Math.max(0, s.getInt("reward.crystals")), Math.max(0, s.getInt("reward.xp")),
                        Math.max(0, s.getInt("reward.points")), item));
    }

    public boolean enabled() {
        return enabled;
    }

    public QuestDef get(String id) {
        return quests.get(id);
    }

    public Collection<QuestDef> all() {
        return quests.values();
    }

    // ------------------------------------------------------------ Auswahl

    /** Quests einer Gruppe, die der Spieler gerade hat. */
    public List<QuestDef> active(Player p, QuestDef.Group group) {
        sync(p);
        QuestLog log = log(p);
        List<QuestDef> out = new ArrayList<>();
        if (group.rotating()) {
            for (String id : group == QuestDef.Group.DAILY ? log.daily : log.weekly) if (quests.containsKey(id)) out.add(quests.get(id));
        } else {
            for (QuestDef q : quests.values()) if (q.group() == group) out.add(q);
        }
        return out;
    }

    /** Beginn des laufenden Quest-Tages. */
    private LocalDate today() {
        return LocalDateTime.now().minusHours(resetHour).toLocalDate();
    }

    private static LocalDate monday(LocalDate day) {
        return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /** Zeit bis zur nächsten Auswahl, z. B. "5 Std. 12 Min.". */
    public String timeLeft(QuestDef.Group group) {
        LocalDate next = group == QuestDef.Group.DAILY ? today().plusDays(1) : monday(today()).plusWeeks(1);
        Duration d = Duration.between(LocalDateTime.now(), next.atTime(resetHour, 0));
        if (d.toDays() > 0) return d.toDays() + (d.toDays() == 1 ? " Tag " : " Tagen ") + d.toHoursPart() + " Std.";
        return d.toHours() + " Std. " + d.toMinutesPart() + " Min.";
    }

    /** Neuer Tag oder neue Woche? Dann die alten Quests abschließen und neue auswählen. */
    private void sync(Player p) {
        QuestLog log = log(p);
        String day = today().toString(), week = monday(today()).toString();
        boolean fresh = false;
        if (!day.equals(log.day)) {
            log.day = day;
            rotate(p, QuestDef.Group.DAILY, log.daily, dailyCount);
            fresh = true;
        }
        if (!week.equals(log.week)) {
            log.week = week;
            rotate(p, QuestDef.Group.WEEKLY, log.weekly, weeklyCount);
            fresh = true;
        }
        if (!fresh) return;
        plugin.dungeon().profile(p).dirty = true;
        if (!log.daily.isEmpty() || !log.weekly.isEmpty()) {
            Text.send(p, "<gold>Neue Quests</gold> warten auf dich. " + link(p, "Ansehen"));
        }
    }

    private void rotate(Player p, QuestDef.Group group, List<String> ids, int count) {
        List<String> old = List.copyOf(ids);
        QuestLog log = log(p);
        for (String id : old) {
            QuestDef q = quests.get(id);
            // Geschafft, aber nicht abgeholt: Die Belohnung soll nicht verfallen
            if (q != null && claimable(p, q)) {
                String got = pay(p, q);
                Text.send(p, "Belohnung für die Quest <gold>" + q.name() + "</gold> nachgetragen: " + got);
            }
        }
        for (String id : old) {
            log.progress.remove(id);
            log.claimed.remove(id);
        }
        ids.clear();
        int level = plugin.dungeon().profile(p).level;
        List<QuestDef> pool = new ArrayList<>();
        for (QuestDef q : quests.values()) {
            if (q.group() == group && level >= q.level() && level <= q.maxLevel() && possible(q)) pool.add(q);
        }
        Collections.shuffle(pool);
        pool.sort(java.util.Comparator.comparing(q -> old.contains(q.id()))); // die vom letzten Mal zuletzt
        Set<String> kinds = new HashSet<>();
        for (QuestDef q : pool) if (ids.size() < count && kinds.add(q.kind())) ids.add(q.id());
        for (QuestDef q : pool) if (ids.size() < count && !ids.contains(q.id())) ids.add(q.id());
        for (String id : ids) { // auch dann bei null beginnen, wenn die Quest in quests.yml die Gruppe gewechselt hat
            log.progress.remove(id);
            log.claimed.remove(id);
        }
    }

    /** Lässt sich die Quest auf diesem Server überhaupt schaffen? */
    private boolean possible(QuestDef q) {
        return switch (q.goal()) {
            case ARENA -> plugin.arena().enabled() && (!q.targets().equals(Set.of("npc")) || plugin.arena().npcsEnabled());
            case MISSION -> q.targets().isEmpty() || q.targets().stream().anyMatch(id -> plugin.missions().get(id) != null);
            default -> true;
        };
    }

    /** Admin: neue Auswahl für Tag und Woche. */
    public void reroll(Player p) {
        QuestLog log = log(p);
        log.day = "";
        log.week = "";
        sync(p);
    }

    /** Regelmäßig: wechselt die Auswahl auch dann, wenn jemand über die Uhrzeit hinweg spielt. */
    public void tick() {
        if (!enabled) return;
        for (UUID id : List.copyOf(plugin.dungeon().activePlayers())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) sync(p);
        }
    }

    // ------------------------------------------------------------ Fortschritt

    private QuestLog log(Player p) {
        return plugin.dungeon().profile(p).quests;
    }

    public int progress(Player p, QuestDef q) {
        return Math.min(q.amount(), log(p).progress.getOrDefault(q.id(), 0));
    }

    public boolean claimed(Player p, QuestDef q) {
        return log(p).claimed.contains(q.id());
    }

    public boolean claimable(Player p, QuestDef q) {
        return !claimed(p, q) && progress(p, q) >= q.amount();
    }

    /** Alle Quests, deren Belohnung bereitliegt. */
    public List<QuestDef> claimable(Player p) {
        List<QuestDef> out = new ArrayList<>();
        for (QuestDef.Group g : QuestDef.Group.values()) for (QuestDef q : active(p, g)) if (claimable(p, q)) out.add(q);
        return out;
    }

    private void advance(Player p, QuestDef.Goal goal, int n, Predicate<QuestDef> matches) {
        if (!enabled || n <= 0 || !plugin.dungeon().isActive(p)) return;
        for (QuestDef.Group g : QuestDef.Group.values()) {
            for (QuestDef q : active(p, g)) if (q.goal() == goal && matches.test(q)) advance(p, q, n);
        }
    }

    /** Zählt für eine Quest weiter und meldet Zwischenstand und Abschluss. */
    public void advance(Player p, QuestDef q, int n) {
        int before = progress(p, q);
        if (before >= q.amount() || claimed(p, q)) return;
        int now = (int) Math.min(q.amount(), (long) before + n);
        log(p).progress.put(q.id(), now);
        plugin.dungeon().profile(p).dirty = true;
        if (now >= q.amount()) {
            Text.send(p, "<green>Quest geschafft:</green> <gold>" + q.name() + "</gold>. " + link(p, "Belohnung abholen"));
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.6f);
        } else if (q.group().rotating() && now * 4L / q.amount() > before * 4L / q.amount()) { // nach jedem Viertel
            HudTask.notice(p, "<gold>" + q.name() + " <white>" + now + "/" + q.amount());
        }
    }

    /** Ein Gegner mit Beute wurde besiegt. In Missionen zählt er für die ganze Gruppe, sonst für den Spieler mit dem letzten Treffer. */
    public void onKill(LivingEntity dead) {
        Player killer = dead.getKiller();
        List<Player> group = plugin.missions().playersOf(Keys.str(dead, Keys.RUN));
        String custom = Keys.str(dead, Keys.CUSTOM);
        boolean boss = Keys.str(dead, Keys.BOSS) != null;
        String id = (custom != null ? custom : dead.getType().name()).toLowerCase(Locale.ROOT);
        // Beschwörungen (Moorleichen, Frostwächter ...) sind keine Spezialgegner
        boolean elite = custom != null && !boss && plugin.mobs().has(custom) && !plugin.mobs().type(custom).hidden;
        QuestDef.Weapon weapon = weaponOf(dead);
        Set<Player> credited = new LinkedHashSet<>(group);
        if (killer != null) credited.add(killer);
        for (Player p : credited) {
            advance(p, QuestDef.Goal.KILL, 1, q -> (q.weapon() == null || q.weapon() == weapon && p.equals(killer))
                    && (q.targets().isEmpty() || q.targets().contains(id) || boss && q.targets().contains("boss")
                    || elite && q.targets().contains("elite")));
        }
    }

    /** Womit der letzte Treffer kam; null bei Feuer, Gift, Sturz und Ähnlichem. */
    private static QuestDef.Weapon weaponOf(LivingEntity dead) {
        if (!(dead.getLastDamageCause() instanceof EntityDamageByEntityEvent e)) return null;
        if (Abilities.isAbilityDamage() || Keys.str(e.getDamager(), Keys.SUMMON) != null) return QuestDef.Weapon.ARTIFACT;
        if (e.getDamager() instanceof Projectile) return QuestDef.Weapon.RANGED;
        return e.getDamager() instanceof Player ? QuestDef.Weapon.MELEE : null;
    }

    public void onMission(Player p, MissionRun run) {
        boolean flawless = run.lives >= run.def.lives();
        int rank = rank(run.difficulty.id());
        advance(p, QuestDef.Goal.MISSION, 1, q -> (q.targets().isEmpty() || q.targets().contains(run.def.id().toLowerCase(Locale.ROOT)))
                && (!q.flawless() || flawless) && (q.difficulty().isEmpty() || rank >= rank(q.difficulty())));
    }

    public void onCrystals(Player p, int amount) {
        advance(p, QuestDef.Goal.CRYSTALS, amount, q -> true);
    }

    public void onArenaWin(Player p, boolean npc) {
        advance(p, QuestDef.Goal.ARENA, 1, q -> q.targets().isEmpty() || q.targets().contains(npc ? "npc" : "player"));
    }

    /** Platz des Schwierigkeitsgrads in config.yml (leicht nach schwer), -1 = unbekannt. */
    private int rank(String difficulty) {
        int i = 0;
        for (Difficulty d : plugin.missions().difficulties()) {
            if (d.id().equalsIgnoreCase(difficulty)) return i;
            i++;
        }
        return -1;
    }

    // ------------------------------------------------------------ Belohnung

    private double scale(Player p, QuestDef q) {
        return q.group().rotating() ? 1 + levelBonus * (plugin.dungeon().profile(p).level - 1) : 1;
    }

    public int crystals(Player p, QuestDef q) {
        return (int) Math.round(q.reward().crystals() * scale(p, q));
    }

    public int xp(Player p, QuestDef q) {
        return (int) Math.round(q.reward().xp() * scale(p, q));
    }

    /** Holt die Belohnung ab. @return null, wenn es geklappt hat, sonst der Grund */
    public String claim(Player p, QuestDef q) {
        if (!active(p, q.group()).contains(q)) return "Diese Quest ist abgelaufen.";
        if (!claimable(p, q)) return "Diese Quest ist noch nicht geschafft.";
        if (!q.reward().item().isEmpty() && plugin.dungeon().profile(p).stashFull()) return "Dein Lager ist voll. Mach erst Platz für das Item.";
        Text.send(p, "<gold>" + q.name() + ":</gold> " + pay(p, q));
        return null;
    }

    private String pay(Player p, QuestDef q) {
        Profile prof = plugin.dungeon().profile(p);
        prof.quests.claimed.add(q.id());
        if (!q.group().rotating()) prof.quests.progress.remove(q.id()); // einmalige Quests: "abgeholt" genügt
        prof.dirty = true;
        int crystals = crystals(p, q), xp = xp(p, q), points = q.reward().points();
        List<String> got = new ArrayList<>();
        if (crystals > 0) got.add("<#7ff0dc>" + crystals + " Kristalle</#7ff0dc>");
        if (xp > 0) got.add(xp + " EP");
        if (points > 0) got.add("<aqua>" + points + (points == 1 ? " Verzauberungspunkt" : " Verzauberungspunkte") + "</aqua>");
        ItemStack item = rollItem(p, q.reward().item());
        if (item != null && !prof.stashFull()) {
            prof.stash.add(item);
            got.add("<white>" + Text.plain(item.getItemMeta().itemName()) + "</white> <dark_gray>(Lager)</dark_gray>");
        } else if (item != null) {
            crystals += STASH_FULL_CRYSTALS;
            got.add("<#7ff0dc>" + STASH_FULL_CRYSTALS + " Kristalle</#7ff0dc> <dark_gray>(statt Item, Lager voll)</dark_gray>");
        }
        prof.points += points;
        plugin.dungeon().addCrystals(p, crystals);
        plugin.dungeon().addXp(p, xp);
        return String.join(", ", got);
    }

    private ItemStack rollItem(Player p, String item) {
        if (item.isEmpty()) return null;
        if (item.equals("random")) return plugin.shops().rollItem(p, EnumSet.allOf(GearType.class), 1);
        ItemDef def = plugin.catalog().get(item);
        return def == null ? null : plugin.dungeon().make(def, plugin.dungeon().profile(p).level + 1);
    }

    /** Knopf im Chat; auf Bedrock der Befehl als Text, weil sich Chat-Links dort nicht anklicken lassen. */
    private static String link(Player p, String label) {
        return Bedrock.isBedrock(p) ? "<yellow>/dc quests</yellow>"
                : "<click:run_command:'/dc quests'><hover:show_text:'<gray>Quests öffnen'><yellow>[" + label + "]</yellow></hover></click>";
    }
}
