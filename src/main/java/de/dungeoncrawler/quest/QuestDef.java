package de.dungeoncrawler.quest;

import org.bukkit.Material;

import java.util.Set;

/**
 * Eine Quest aus quests.yml.
 *
 * @param targets    Ziele in Kleinbuchstaben (Gegner, Missionen, Arena-Gegnerart); leer = alles zählt
 * @param weapon     nur Treffer dieser Art zählen, null = egal
 * @param difficulty mindestens dieser Schwierigkeitsgrad, leer = egal
 */
public record QuestDef(String id, String name, Material icon, String description, Group group, Goal goal, Set<String> targets,
                       Weapon weapon, String difficulty, boolean flawless, int amount, int level, int maxLevel, Reward reward) {

    public enum Group { DAILY, WEEKLY, STORY, MILESTONE;
        /** Wechselt regelmäßig (die anderen sind einmalig und immer offen). */
        public boolean rotating() {
            return this == DAILY || this == WEEKLY;
        }
    }

    public enum Goal { KILL, MISSION, CRYSTALS, ARENA }

    public enum Weapon { MELEE, RANGED, ARTIFACT }

    /** @param item "random", eine Item-ID oder leer */
    public record Reward(int crystals, int xp, int points, String item) {}

    /** Quests gleicher Art kommen möglichst nicht gleichzeitig in die Auswahl. */
    String kind() {
        if (goal != Goal.KILL) return goal.name();
        return goal + ":" + (weapon != null ? weapon.name() : targets.isEmpty() ? "any" : targets.iterator().next());
    }
}
