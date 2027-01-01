package de.dungeoncrawler.mission;

import org.bukkit.Location;
import org.bukkit.Material;

import java.util.List;
import java.util.Map;

public record MissionDef(String id, String name, Material icon, List<String> description, Location start,
                         List<Location> spawns, int lives, int power, int rewardCrystals, int rewardItems,
                         List<Wave> waves, String structure, String mechanic) {

    /** mobs/boss: Vanilla-Monstertyp (z. B. ZOMBIE) oder Spezialgegner-ID (z. B. kriegstrommler). */
    public record Wave(Map<String, Integer> mobs, String boss) {}

    /** Manuell eingerichtet (Startpunkt per /dc mission start-setzen). Mit Missions-Strukturen reicht es, Wellen zu haben. */
    public boolean ready() {
        return start != null && !waves.isEmpty();
    }
}
