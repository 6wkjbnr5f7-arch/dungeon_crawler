package de.dungeoncrawler.quest;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Quest-Stand eines Spielers, Teil seines Profils. */
public final class QuestLog {
    /** Beginn des Quest-Tages bzw. der Quest-Woche (ISO-Datum), für die die Auswahl gilt. */
    public String day = "", week = "";
    public final List<String> daily = new ArrayList<>(), weekly = new ArrayList<>();
    public final Map<String, Integer> progress = new HashMap<>();
    /** Quests, deren Belohnung schon abgeholt ist. */
    public final Set<String> claimed = new HashSet<>();

    public void save(ConfigurationSection y) {
        y.set("quests", null);
        if (day.isEmpty() && week.isEmpty() && progress.isEmpty() && claimed.isEmpty()) return;
        y.set("quests.day", day);
        y.set("quests.week", week);
        y.set("quests.daily", new ArrayList<>(daily));
        y.set("quests.weekly", new ArrayList<>(weekly));
        y.set("quests.claimed", new ArrayList<>(claimed));
        for (Map.Entry<String, Integer> e : progress.entrySet()) y.set("quests.progress." + e.getKey(), e.getValue());
    }

    public void load(ConfigurationSection y) {
        day = y.getString("quests.day", "");
        week = y.getString("quests.week", "");
        daily.addAll(y.getStringList("quests.daily"));
        weekly.addAll(y.getStringList("quests.weekly"));
        claimed.addAll(y.getStringList("quests.claimed"));
        ConfigurationSection p = y.getConfigurationSection("quests.progress");
        if (p != null) for (String k : p.getKeys(false)) progress.put(k, p.getInt(k));
    }
}
