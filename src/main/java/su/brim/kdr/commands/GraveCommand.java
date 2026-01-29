package su.brim.kdr.commands;

import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import su.brim.kdr.KingdomsResurrect;
import su.brim.kdr.data.Grave;
import su.brim.kdr.utils.MessageUtils;

public class GraveCommand implements CommandExecutor {

    private final KingdomsResurrect plugin;

    public GraveCommand(KingdomsResurrect plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Эта команда только для игроков.");
            return true;
        }

        Grave grave = plugin.getGraveManager().getPlayerGrave(player.getUniqueId());
        
        if (grave == null) {
            MessageUtils.send(sender, "no-grave");
            return true;
        }

        Location loc = grave.getLocation();
        
        MessageUtils.sendNoPrefix(sender, "your-grave-info");
        MessageUtils.sendNoPrefix(sender, "your-grave-location",
                "%x%", String.valueOf(loc.getBlockX()),
                "%y%", String.valueOf(loc.getBlockY()),
                "%z%", String.valueOf(loc.getBlockZ()));

        String stateKey = switch (grave.getState()) {
            case FREE -> "state-free";
            case OCCUPIED -> "state-occupied";
            case USED -> "state-used";
        };
        String stateText = plugin.getConfigManager().getMessage(stateKey);
        MessageUtils.sendNoPrefix(sender, "your-grave-state", "%state%", stateText);
        
        MessageUtils.sendNoPrefix(sender, "your-grave-items", "%count%", String.valueOf(grave.getStoredItemsCount()));

        return true;
    }
}
