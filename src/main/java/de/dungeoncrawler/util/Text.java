package de.dungeoncrawler.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;

/** Kleine Helfer rund um MiniMessage-Texte. */
public final class Text {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final String PREFIX = "<dark_gray>[<gold>Dungeon</gold>]</dark_gray> <gray>";

    private Text() {}

    public static Component mm(String s) {
        return MM.deserialize(s == null ? "" : s);
    }

    /** Text für Item-Namen/Lore: ohne die automatische Kursivschrift. */
    public static Component item(String s) {
        return mm(s).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static List<Component> lore(List<String> lines) {
        List<Component> out = new ArrayList<>(lines.size());
        for (String l : lines) out.add(item(l));
        return out;
    }

    public static void send(CommandSender to, String msg) {
        to.sendMessage(mm(PREFIX + msg));
    }

    public static String plain(Component c) {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(c);
    }

    public static String roman(int n) {
        return switch (n) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            default -> String.valueOf(n);
        };
    }
}
