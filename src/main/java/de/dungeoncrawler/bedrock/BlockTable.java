package de.dungeoncrawler.bedrock;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Zuordnung Material -> Blocknummer im Bedrock-Pack (bedrock/blocks.csv, erzeugt von tools/build_bedrock_pack.py).
 * Zu jedem Block gehören seine Ausmaße innerhalb des Blockraums (0 bis 1), z. B. für Mauern und Teppiche.
 */
final class BlockTable {
    record Entry(int index, float x1, float y1, float z1, float x2, float y2, float z2) {}

    private final Map<String, Entry> entries = new HashMap<>();
    private final Entry fallback = new Entry(0, 0, 0, 0, 1, 1, 1);

    static BlockTable read(BufferedReader in) throws IOException {
        BlockTable t = new BlockTable();
        for (String line; (line = in.readLine()) != null; ) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] p = line.split(",");
            t.entries.put(p[0], new Entry(Integer.parseInt(p[1]), Float.parseFloat(p[2]), Float.parseFloat(p[3]),
                    Float.parseFloat(p[4]), Float.parseFloat(p[5]), Float.parseFloat(p[6]), Float.parseFloat(p[7])));
        }
        return t;
    }

    boolean contains(String material) {
        return entries.containsKey(material);
    }

    /** Eintrag des Materials, unbekannte Blöcke erscheinen als Stein. */
    Entry get(String material) {
        return entries.getOrDefault(material, fallback);
    }

    int size() {
        return entries.size();
    }
}
