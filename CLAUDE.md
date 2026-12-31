# Hinweise für Änderungen am DungeonCrawler

## Ordnung der Konfigurationsdateien (`src/main/resources/*.yml`)

- Einträge gleicher Art stehen gemeinsam unter einer Überschrift, egal in welcher Version sie dazukamen.
  Neue Inhalte also in die passende Gruppe einsortieren, nie als eigenen Block ans Ende hängen.
  - `items.yml`: Nahkampf / Fernkampf / Rüstung / Artefakte, darin `# --- Gewöhnlich`, `# --- Selten`,
    `# --- Einzigartig` und bei Waffen `# --- Beute-Waffen (drop-only ...)`.
  - `artifacts.yml`: gleiche Reihenfolge wie die Artefakte in `items.yml`.
  - `mobs.yml`: Bosse (in Reihenfolge ihrer Missionen) / Spezialgegner / Beschwörungen.
  - `loot.yml` (`mobs:`): Bosse / Spezialgegner / Vanilla-Gegner / Beschwörungen.
  - `quests.yml`: Täglich / Wöchentlich / Abenteuer (in Reihenfolge der Missionen) / Meilensteine.
  - `missions.yml`: nach `power` aufsteigend (das ist auch die Reihenfolge am Kartentisch).
- Keine Versions-Hinweise wie „Neu in 1.x“ in den Dateien; das gehört in die Änderungsliste im README.
- Vorhandene Server-Dateien: `ConfigLayout.appendMissing` ergänzt fehlende Einträge hinter ihrem Vorgänger aus der
  mitgelieferten Datei. Ändern sich Schlüssel oder Pfade, braucht es eine Migration beim Laden. Soll eine neue
  Gruppierung auch in vorhandene Dateien, `CONFIG_LAYOUT` in `DungeonCrawler` erhöhen (dann läuft `tidyConfigsOnce`
  einmal erneut) und alte Gruppen-Überschriften in `ConfigLayout.LEGACY_COMMENTS` eintragen.
