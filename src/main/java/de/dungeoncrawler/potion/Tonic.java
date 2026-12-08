package de.dungeoncrawler.potion;

/**
 * Ein Trank des Trank-Händlers aus shops.yml, Abschnitt "tonics". Einmal gekauft, bleibt er im
 * Trankgürtel und kann nach seiner Abklingzeit beliebig oft getrunken werden.
 *
 * @param strength Stärke in Prozent (Schaden/Tempo/Schutz/Heilung), bei COOLDOWN ohne Bedeutung
 * @param seconds  Wirkdauer in Sekunden (bei COOLDOWN ohne Bedeutung)
 * @param cooldown Abklingzeit nach dem Trinken in Sekunden
 * @param model    Item-Modell aus dem Resource Pack, oder null (dann normale, eingefärbte Trankflasche)
 */
public record Tonic(String id, String name, int color, Effect effect, double strength, int seconds, int price,
                    int cooldown, String model) {

    public enum Effect {
        /** Mehr Schaden mit Nahkampf, Fernkampf und Artefakten. */
        DAMAGE,
        /** Schneller laufen. */
        SPEED,
        /** Weniger erlittener Schaden. */
        DEFENSE,
        /** Heilt Prozent des Lebens verteilt über die Wirkdauer. */
        REGEN,
        /** Setzt alle Artefakt-Abklingzeiten sofort zurück. */
        COOLDOWN;

        public boolean timed() {
            return this != COOLDOWN;
        }
    }

    /** Beschreibung für Lore und Händler-Menü. */
    public String description() {
        int s = (int) Math.round(strength);
        return switch (effect) {
            case DAMAGE -> "<gray>+<white>" + s + "%</white> Schaden für <white>" + seconds + "s";
            case SPEED -> "<gray>+<white>" + s + "%</white> Tempo für <white>" + seconds + "s";
            case DEFENSE -> "<gray><white>" + s + "%</white> weniger Schaden für <white>" + seconds + "s";
            case REGEN -> "<gray>Heilt <white>" + s + "%</white> Leben über <white>" + seconds + "s";
            case COOLDOWN -> "<gray>Setzt alle Artefakt-Abklingzeiten zurück";
        };
    }
}
