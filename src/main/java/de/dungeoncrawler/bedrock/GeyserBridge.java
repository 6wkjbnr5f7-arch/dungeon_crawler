package de.dungeoncrawler.bedrock;

import java.util.UUID;
import java.util.function.Consumer;

/** Was das Plugin von Geyser braucht. Kennt selbst keine Geyser-Klasse; umgesetzt in {@link GeyserHook}. */
public interface GeyserBridge {
    boolean isBedrock(UUID player);

    /** Kann Geyser die Block-Modelle anzeigen? Erst nach dem Serverstart bekannt. */
    boolean modelsReady();

    String status();

    /** Schickt den neuen Zustand an einen Spieler. Ist die Entity dort noch nicht erschienen, holt sie ihn sich selbst. */
    void update(UUID shadow, UUID player, BlockState state);

    void forget(UUID shadow);

    void forgetPlayer(UUID player);

    /** Ja/Nein-Fenster. Die Antwort kommt in einem Geyser-Thread; Schließen ohne Auswahl meldet nichts. */
    boolean ask(UUID player, String title, String content, String yes, String no, Consumer<Boolean> answer);

    void shutdown();
}
