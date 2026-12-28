package de.dungeoncrawler.bedrock;

/**
 * Alles, was ein Bedrock-Client über einen Block des Modells wissen muss. Unveränderlich, weil Geyser die Werte
 * in eigenen Threads liest.
 *
 * @param block Nummer im Bedrock-Pack
 * @param glow  volle Helligkeit
 * @param yaw   Blickrichtung des Block-Displays in Grad
 * @param seq   laufende Nummer: ändert sie sich, gleitet der Client in {@code time} Sekunden zur neuen Lage
 */
public record BlockState(int block, boolean glow, Pose pose, float yaw, int seq, float time) {
    public static final int MAX_SEQ = 1000;
}
