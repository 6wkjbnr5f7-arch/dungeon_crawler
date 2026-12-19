package de.dungeoncrawler.config;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Textbasierte Hilfen für die mitgelieferten YAML-Dateien. Ein Abschnitt (z. B. {@code items:}) wird in Einträge
 * zerlegt: jeder Eintrag besteht aus den Kommentaren davor ("lead") und seinen eigenen Zeilen ("body").
 * Zerlegen und wieder Zusammensetzen ergibt exakt den Ausgangstext, deshalb bleiben Kommentare und eigene Werte
 * erhalten.
 *
 * <p>Ordnung der Dateien: Einträge gleicher Art stehen gemeinsam unter einer Überschrift (alle Bosse unter
 * "Bosse", alle Nahkampfwaffen unter "Nahkampf" ...), egal in welcher Version sie dazukamen. Neue Einträge
 * werden deshalb nicht ans Ende gehängt, sondern hinter ihren Vorgänger aus der mitgelieferten Datei.
 */
public final class ConfigLayout {
    private ConfigLayout() {}

    private static final Pattern ENTRY = Pattern.compile("^  ['\"]?([A-Za-z0-9_.-]+)['\"]?\\s*:.*$");

    /** Kommentare, die nur sagen, in welcher Version etwas dazukam. Sie fallen beim Aufräumen weg. */
    private static final Pattern RELEASE_NOTE = Pattern.compile(
            "(?iu)^#\\s*(-+\\s*)?(neu in \\d|neu:|neue spezialgegner|ergänzt von dungeoncrawler).*");

    /** Gruppen-Überschriften älterer Versionen, die durch die neuen ersetzt werden. */
    private static final Set<String> LEGACY_COMMENTS = Set.of(
            "# --- Bosse",
            "# --- Bosse: eigene Beute passend zum Thema",
            "# --- Spezialgegner",
            "# --- Beschwörungen",
            "# --- Beschwörungen lassen nichts fallen",
            "# --- Vanilla-Gegner",
            "# ---------------- Nahkampf ----------------",
            "# ---------------- Fernkampf ----------------",
            "# ---------------- Rüstung ----------------",
            "# ---------------- Artefakte ----------------",
            "# Werte (Abklingzeit, Schaden ...) stehen in artifacts.yml",
            "# Totem: wirkt von selbst bei tödlichem Schaden (heilt auf 50 %, 10 s unverwundbar), danach lange Abklingzeit",
            "# Totem der Wiederkehr: löst bei tödlichem Schaden von selbst aus (muss in einem Artefakt-Platz stecken)");

    public record Entry(String key, List<String> lead, List<String> body) {}

    /** Ein zerlegter Abschnitt: Zeile der Überschrift, Ende (exklusiv), Einträge und Kommentare nach dem letzten. */
    public record Section(int header, int end, List<Entry> entries, List<String> tail) {
        public Set<String> keys() {
            Set<String> s = new HashSet<>();
            for (Entry e : entries) s.add(e.key());
            return s;
        }

        public Entry get(String key) {
            for (Entry e : entries) if (e.key().equals(key)) return e;
            return null;
        }
    }

    /**
     * Zerlegt den Abschnitt {@code name:}. Gibt {@code null} zurück, wenn es ihn nicht gibt oder der Text nicht dem
     * erwarteten Aufbau folgt (dann wird die Datei nicht angefasst).
     */
    public static Section parse(List<String> lines, String name) {
        int header = lines.indexOf(name + ":");
        if (header < 0) return null;
        int end = lines.size();
        for (int i = header + 1; i < lines.size(); i++) {
            if (isTopLevel(lines.get(i))) {
                end = i;
                break;
            }
        }
        // Leerzeilen und Kommentare ganz links am Ende gehören zum nächsten Teil der Datei
        while (end > header + 1 && (lines.get(end - 1).isBlank() || lines.get(end - 1).startsWith("#"))) end--;

        List<Entry> entries = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        List<String> pending = new ArrayList<>();
        Entry cur = null;
        for (int i = header + 1; i < end; i++) {
            String line = lines.get(i);
            if (line.isBlank() || line.trim().startsWith("#")) {
                pending.add(line);
                continue;
            }
            Matcher m = ENTRY.matcher(line);
            if (m.matches()) {
                if (!seen.add(m.group(1))) return null; // doppelter Schlüssel: lieber nichts verändern
                cur = new Entry(m.group(1), pending, new ArrayList<>(List.of(line)));
                entries.add(cur);
                pending = new ArrayList<>();
                continue;
            }
            if (cur != null && line.startsWith("   ")) {
                cur.body().addAll(pending);
                pending.clear();
                cur.body().add(line);
                continue;
            }
            return null;
        }
        return new Section(header, end, entries, pending);
    }

    /** Setzt die Datei mit dem (veränderten) Abschnitt wieder zusammen. */
    public static List<String> serialize(List<String> lines, Section s) {
        List<String> out = new ArrayList<>(lines.subList(0, s.header() + 1));
        for (Entry e : s.entries()) {
            out.addAll(e.lead());
            out.addAll(e.body());
        }
        out.addAll(s.tail());
        out.addAll(lines.subList(s.end(), lines.size()));
        return out;
    }

    /**
     * Ergänzt fehlende Einträge der mitgelieferten Datei. Jeder neue Eintrag kommt direkt hinter den Eintrag, der
     * ihm in der mitgelieferten Datei vorausgeht (also in seine Gruppe), statt ans Ende.
     *
     * @param added bekommt die IDs der ergänzten Einträge
     * @return die neue Datei oder {@code null}, wenn nichts fehlt oder der Aufbau unbekannt ist
     */
    public static List<String> appendMissing(List<String> user, List<String> def, String section, List<String> added) {
        Section u = parse(user, section);
        Section d = parse(def, section);
        if (u == null || d == null) return null;
        Set<String> have = u.keys();
        Set<String> userComments = new HashSet<>();
        for (String l : user) if (l.trim().startsWith("#")) userComments.add(l.trim());
        List<Entry> list = new ArrayList<>(u.entries());
        for (int di = 0; di < d.entries().size(); di++) {
            Entry de = d.entries().get(di);
            if (have.contains(de.key())) continue;
            int at = -1;
            for (int k = di - 1; k >= 0 && at < 0; k--) {
                String prev = d.entries().get(k).key();
                for (int j = 0; j < list.size(); j++) if (list.get(j).key().equals(prev)) { at = j + 1; break; }
            }
            if (at < 0) at = 0;
            // Gruppen-Überschrift mitnehmen, wenn die Datei sie noch nicht hat (z. B. ganz neue Gruppe)
            boolean hasComment = false, known = false;
            for (String l : de.lead()) {
                if (!l.trim().startsWith("#")) continue;
                hasComment = true;
                if (userComments.contains(l.trim())) known = true;
            }
            List<String> lead = hasComment && !known ? new ArrayList<>(de.lead()) : new ArrayList<>();
            // Wird der neue Eintrag der erste seiner Gruppe, wandert die Überschrift vom bisherigen ersten zu ihm
            if (hasComment && known && at < list.size() && sameComments(list.get(at).lead(), de.lead())) {
                Entry first = list.get(at);
                lead = new ArrayList<>(first.lead());
                list.set(at, new Entry(first.key(), new ArrayList<>(), first.body()));
            }
            list.add(at, new Entry(de.key(), lead, new ArrayList<>(de.body())));
            have.add(de.key());
            added.add(de.key());
        }
        if (added.isEmpty()) return null;
        return serialize(user, new Section(u.header(), u.end(), list, u.tail()));
    }

    /**
     * Ordnet einen Abschnitt nach dem Aufbau der mitgelieferten Datei: Reihenfolge und Gruppen-Überschriften wie dort.
     * Werte bleiben, eigene Kommentare an Einträgen bleiben, Versions-Hinweise ("Neu in 1.3.0", "Ergänzt von ...")
     * fallen weg. Eigene Einträge bleiben hinter dem Eintrag, hinter dem sie standen.
     *
     * @return die neue Datei oder {@code null}, wenn sich nichts ändert oder der Aufbau unbekannt ist
     */
    public static List<String> tidy(List<String> user, List<String> def, String section) {
        Section u = parse(user, section);
        Section d = parse(def, section);
        if (u == null || d == null) return null;
        Set<String> defComments = new HashSet<>();
        for (Entry e : d.entries()) for (String l : e.lead()) if (!l.isBlank()) defComments.add(l.trim());
        for (String l : d.tail()) if (!l.isBlank()) defComments.add(l.trim());
        Set<String> known = d.keys();

        Map<String, List<Entry>> after = new HashMap<>();
        List<Entry> leading = new ArrayList<>();
        Map<String, Entry> byKey = new LinkedHashMap<>();
        String lastKnown = null;
        for (Entry e : u.entries()) {
            Entry clean = new Entry(e.key(), ownComments(e.lead(), defComments), e.body());
            if (known.contains(e.key())) {
                byKey.put(e.key(), clean);
                lastKnown = e.key();
            } else if (lastKnown == null) {
                leading.add(clean);
            } else {
                after.computeIfAbsent(lastKnown, k -> new ArrayList<>()).add(clean);
            }
        }

        List<Entry> out = new ArrayList<>(leading);
        List<String> pendingHeader = null;
        for (Entry de : d.entries()) {
            boolean hasComment = de.lead().stream().anyMatch(l -> !l.isBlank());
            if (hasComment) pendingHeader = de.lead();
            Entry ue = byKey.get(de.key());
            if (ue == null) continue;
            List<String> lead = new ArrayList<>();
            if (pendingHeader != null) {
                lead.addAll(pendingHeader);
                pendingHeader = null;
            }
            lead.addAll(ue.lead());
            out.add(new Entry(ue.key(), lead, ue.body()));
            out.addAll(after.getOrDefault(de.key(), List.of()));
        }
        List<String> tail = ownComments(u.tail(), defComments);
        List<String> result = serialize(user, new Section(u.header(), u.end(), out, tail));
        return result.equals(user) ? null : result;
    }

    private static List<String> ownComments(List<String> lines, Set<String> defComments) {
        List<String> keep = new ArrayList<>();
        for (String l : lines) {
            String t = l.trim();
            if (t.isEmpty() || defComments.contains(t) || LEGACY_COMMENTS.contains(t) || RELEASE_NOTE.matcher(t).matches()) continue;
            keep.add(l);
        }
        return keep;
    }

    /** Enthält {@code lead} alle Kommentarzeilen aus {@code header} (Leerzeichen am Rand egal)? */
    private static boolean sameComments(List<String> lead, List<String> header) {
        Set<String> have = new HashSet<>();
        for (String l : lead) if (l.trim().startsWith("#")) have.add(l.trim());
        boolean any = false;
        for (String l : header) {
            if (!l.trim().startsWith("#")) continue;
            any = true;
            if (!have.contains(l.trim())) return false;
        }
        return any;
    }

    private static boolean isTopLevel(String line) {
        return !line.isBlank() && !line.startsWith(" ") && !line.startsWith("#");
    }
}
