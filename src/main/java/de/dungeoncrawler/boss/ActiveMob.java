package de.dungeoncrawler.boss;

import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Ein lebender Spezialgegner/Boss mit Zustand. */
public final class ActiveMob {
    public final MobType type;
    public final LivingEntity entity;
    public BlockModel model;
    public BossBar bar;
    public final Set<UUID> barViewers = new HashSet<>();
    /** Missionsdurchgang (oder null außerhalb von Missionen). */
    public String runId;
    public double dmgMult = 1;
    /** Kämpft in einem Arena-Team (auch Beschwörungen eines Teammitglieds). */
    public boolean arena;

    public int age;
    /** Ticks, in denen der Gegner nicht aktiv war, ohne tot oder entfernt zu sein. */
    public int paused;
    public int cooldown = 60;
    public int phase = 1;
    public boolean busy;
    public final List<UUID> summons = new ArrayList<>();
    public final Map<String, Object> data = new HashMap<>();

    public ActiveMob(MobType type, LivingEntity entity) {
        this.type = type;
        this.entity = entity;
    }

    public boolean alive() {
        return entity.isValid() && !entity.isDead();
    }

    public double healthFraction() {
        var a = entity.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        return a == null ? 1 : entity.getHealth() / a.getValue();
    }

    /** Ziel, auf das er seine Fähigkeiten richtet: ein Spieler, in der Arena jeder aus dem gegnerischen Team. */
    public LivingEntity target() {
        if (entity instanceof Mob m && m.getTarget() instanceof LivingEntity p && (p instanceof Player || arena) && p.isValid() && !p.isDead()) return p;
        return null;
    }

    public boolean flag(String key) {
        return Boolean.TRUE.equals(data.get(key));
    }

    public int num(String key) {
        return data.get(key) instanceof Integer i ? i : 0;
    }
}
