package su.brim.kdr.listeners;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import su.brim.kdr.KingdomsResurrect;
import su.brim.kdr.data.Grave;
import su.brim.kdr.utils.MessageUtils;

public class BlockListener implements Listener {

    private final KingdomsResurrect plugin;

    public BlockListener(KingdomsResurrect plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        
        if (!isShulkerBox(block.getType())) {
            return;
        }

        Grave grave = plugin.getGraveManager().getGraveAt(block.getLocation());
        if (grave == null) {
            return; // Обычный шалкер
        }

        Player player = event.getPlayer();

        // Только админ может сломать могилу
        if (!player.hasPermission("kdr.admin")) {
            event.setCancelled(true);
            MessageUtils.send(player, "cannot-break-grave");
            return;
        }

        // Удаляем могилу
        plugin.getGraveManager().removeGrave(block);
        MessageUtils.send(player, "grave-removed");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        // Защищаем могилы от взрывов
        event.blockList().removeIf(block -> {
            if (isShulkerBox(block.getType())) {
                Grave grave = plugin.getGraveManager().getGraveAt(block.getLocation());
                return grave != null; // Убираем из списка взрыва если это могила
            }
            return false;
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        // Защищаем могилы от взрывов блоков (бед, якорь возрождения)
        event.blockList().removeIf(block -> {
            if (isShulkerBox(block.getType())) {
                Grave grave = plugin.getGraveManager().getGraveAt(block.getLocation());
                return grave != null;
            }
            return false;
        });
    }

    private boolean isShulkerBox(Material material) {
        return material.name().contains("SHULKER_BOX");
    }
}
