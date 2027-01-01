package de.dungeoncrawler.structure;

import de.dungeoncrawler.arena.ArenaManager;
import de.dungeoncrawler.structure.designs.Aschekessel;
import de.dungeoncrawler.structure.designs.Eishof;
import de.dungeoncrawler.structure.designs.Flutsaal;
import de.dungeoncrawler.structure.designs.Gehoeft;
import de.dungeoncrawler.structure.designs.Pilzhoehle;
import de.dungeoncrawler.structure.designs.Zeltlager;
import de.dungeoncrawler.structure.designs.Sonnenhof;
import de.dungeoncrawler.structure.designs.Splitterkrater;
import de.dungeoncrawler.structure.designs.Windkanzel;
import de.dungeoncrawler.structure.designs.Wrackhafen;
import de.dungeoncrawler.structure.designs.Gruftsaal;
import de.dungeoncrawler.structure.designs.Klingenrund;
import de.dungeoncrawler.structure.designs.Netzhain;
import de.dungeoncrawler.structure.designs.Pfahlwacht;
import de.dungeoncrawler.structure.designs.Steinring;
import de.dungeoncrawler.structure.designs.Stollenhalle;
import de.dungeoncrawler.structure.designs.Zahnwerkhalle;

import java.util.LinkedHashMap;
import java.util.Map;

/** Alle Baupläne und welche Mission standardmäßig welchen bekommt. */
public final class Designs {
    private static final Map<String, Design> ALL = new LinkedHashMap<>();
    private static final Map<String, String> DEFAULTS = Map.ofEntries(
            Map.entry("verfallene-mine", "stollenhalle"),
            Map.entry("sumpfwacht", "pfahlwacht"),
            Map.entry("frostzitadelle", "eishof"),
            Map.entry("nebelforst", "netzhain"),
            Map.entry("vergessene-gruft", "gruftsaal"),
            Map.entry("uhrwerkhallen", "zahnwerkhalle"),
            Map.entry("glutschlund", "aschekessel"),
            Map.entry("sturmspitze", "windkanzel"),
            Map.entry("gezeitentempel", "flutsaal"),
            Map.entry("sonnengrab", "sonnenhof"),
            Map.entry("kristallkluft", "splitterkrater"),
            Map.entry("nebelhafen", "wrackhafen"),
            Map.entry("verlassener-hof", "gehoeft"),
            Map.entry("pilzgrotte", "pilzhoehle"),
            Map.entry("raeuberlager", "zeltlager"),
            Map.entry(ArenaManager.ID, "klingenrund"));

    static {
        for (Design d : new Design[]{new Stollenhalle(), new Pfahlwacht(), new Eishof(), new Netzhain(),
                new Gruftsaal(), new Zahnwerkhalle(), new Aschekessel(), new Windkanzel(), new Flutsaal(),
                new Sonnenhof(), new Splitterkrater(), new Wrackhafen(), new Gehoeft(), new Pilzhoehle(), new Zeltlager(),
                new Steinring(), new Klingenrund()}) {
            ALL.put(d.id(), d);
        }
    }

    private Designs() {}

    public static Design get(String id) {
        return id == null ? null : ALL.get(id.toLowerCase());
    }

    public static Iterable<Design> all() {
        return ALL.values();
    }

    /** Bauplan für eine Mission: aus missions.yml (structure:) oder Standard; eigene Missionen bekommen den Steinring. */
    public static Design forMission(String missionId, String configured) {
        if (configured != null && !configured.isBlank()) {
            Design d = get(configured);
            if (d != null) return d;
        }
        return ALL.get(DEFAULTS.getOrDefault(missionId, "steinring"));
    }
}
