package de.dungeoncrawler.mission;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Ein laufender Missionsdurchgang einer Gruppe. */
public final class MissionRun {
    public enum State { COUNTDOWN, FIGHTING, BETWEEN, ENDING }

    public final UUID id = UUID.randomUUID();
    public final MissionDef def;
    public final Difficulty difficulty;
    /** Startpunkt und Gegner-Spawnpunkte dieses Durchgangs (aus der Missions-Struktur oder missions.yml). */
    public final Location start;
    public final List<Location> spawns;
    public final List<UUID> players = new ArrayList<>();
    public final Set<UUID> mobs = new HashSet<>();
    public final BossBar bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.YELLOW, BossBar.Overlay.NOTCHED_10);

    public State state = State.COUNTDOWN;
    public int timer = 5;
    public int wave = -1;
    public int waveTotal;
    public int lives;
    public boolean victory;

    public MissionRun(MissionDef def, Difficulty difficulty, Location start, List<Location> spawns) {
        this.def = def;
        this.difficulty = difficulty;
        this.start = start;
        this.spawns = spawns;
        this.lives = def.lives();
    }

    public boolean lastWave() {
        return wave >= def.waves().size() - 1;
    }
}
