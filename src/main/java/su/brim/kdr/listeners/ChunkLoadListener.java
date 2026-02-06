package su.brim.kdr.listeners;

import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import su.brim.kdr.KingdomsResurrect;
import su.brim.kdr.data.Grave;

public class ChunkLoadListener implements Listener {

    private final KingdomsResurrect plugin;

    public ChunkLoadListener(KingdomsResurrect plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        Chunk chunk = event.getChunk();

        for (Grave grave : plugin.getGraveManager().getAllGraves()) {
            Location loc = grave.getLocation();

            // Проверяем что могила в этом мире и в этом чанке
            if (!loc.getWorld().equals(chunk.getWorld())) continue;
            if (loc.getBlockX() >> 4 != chunk.getX()) continue;
            if (loc.getBlockZ() >> 4 != chunk.getZ()) continue;

            // Создаём TextDisplay только если его ещё нет
            plugin.getGraveManager().ensureTextDisplay(grave);
        }
    }
}
