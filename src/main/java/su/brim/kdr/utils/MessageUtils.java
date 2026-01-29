package su.brim.kdr.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import su.brim.kdr.KingdomsResurrect;

public class MessageUtils {

    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.legacyAmpersand();

    public static void send(CommandSender sender, String key) {
        KingdomsResurrect plugin = KingdomsResurrect.getInstance();
        sender.sendMessage(plugin.getConfigManager().getMessageComponent(key));
    }

    public static void send(CommandSender sender, String key, String... replacements) {
        KingdomsResurrect plugin = KingdomsResurrect.getInstance();
        String message = plugin.getConfigManager().getPrefix() + plugin.getConfigManager().getMessage(key);
        
        for (int i = 0; i < replacements.length - 1; i += 2) {
            message = message.replace(replacements[i], replacements[i + 1]);
        }
        
        sender.sendMessage(SERIALIZER.deserialize(message));
    }

    public static void sendNoPrefix(CommandSender sender, String key) {
        KingdomsResurrect plugin = KingdomsResurrect.getInstance();
        sender.sendMessage(plugin.getConfigManager().getMessageComponentNoPrefix(key));
    }

    public static void sendNoPrefix(CommandSender sender, String key, String... replacements) {
        KingdomsResurrect plugin = KingdomsResurrect.getInstance();
        String message = plugin.getConfigManager().getMessage(key);
        
        for (int i = 0; i < replacements.length - 1; i += 2) {
            message = message.replace(replacements[i], replacements[i + 1]);
        }
        
        sender.sendMessage(SERIALIZER.deserialize(message));
    }

    public static void sendRaw(CommandSender sender, String message) {
        sender.sendMessage(SERIALIZER.deserialize(message));
    }

    public static Component colorize(String text) {
        return SERIALIZER.deserialize(text);
    }
}
