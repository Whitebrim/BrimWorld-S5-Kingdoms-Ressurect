package su.brim.kdr.data;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class Grave {

    private final UUID graveId;
    private final Location location;
    private final String kingdomId;
    private GraveState state;
    private UUID ownerId;
    private String ownerName;
    private List<ItemStack> storedItems;
    private Vector textOffset;

    public Grave(UUID graveId, Location location, String kingdomId) {
        this.graveId = graveId;
        this.location = location.clone();
        this.kingdomId = kingdomId;
        this.state = GraveState.FREE;
        this.ownerId = null;
        this.ownerName = null;
        this.storedItems = new ArrayList<>();
        this.textOffset = new Vector(0.5, 1.5, 0.5);
    }

    // Загрузка из конфига
    public static Grave fromConfig(ConfigurationSection section) {
        if (section == null) return null;
        
        UUID graveId = UUID.fromString(section.getName());
        
        String worldName = section.getString("world");
        World world = Bukkit.getWorld(worldName);
        if (world == null) return null;
        
        double x = section.getDouble("x");
        double y = section.getDouble("y");
        double z = section.getDouble("z");
        Location location = new Location(world, x, y, z);
        
        String kingdomId = section.getString("kingdom");
        
        Grave grave = new Grave(graveId, location, kingdomId);
        grave.state = GraveState.valueOf(section.getString("state", "FREE"));
        
        String ownerIdStr = section.getString("owner-id");
        if (ownerIdStr != null && !ownerIdStr.isEmpty()) {
            grave.ownerId = UUID.fromString(ownerIdStr);
        }
        grave.ownerName = section.getString("owner-name");
        
        // Загрузка смещения текста
        if (section.contains("text-offset")) {
            double ox = section.getDouble("text-offset.x", 0.5);
            double oy = section.getDouble("text-offset.y", 1.5);
            double oz = section.getDouble("text-offset.z", 0.5);
            grave.textOffset = new Vector(ox, oy, oz);
        }
        
        // Загрузка предметов
        if (section.contains("items")) {
            List<?> itemsList = section.getList("items");
            if (itemsList != null) {
                for (Object obj : itemsList) {
                    if (obj instanceof ItemStack) {
                        grave.storedItems.add((ItemStack) obj);
                    }
                }
            }
        }
        
        return grave;
    }

    // Сохранение в конфиг
    public void saveToConfig(ConfigurationSection parent) {
        ConfigurationSection section = parent.createSection(graveId.toString());
        
        section.set("world", location.getWorld().getName());
        section.set("x", location.getX());
        section.set("y", location.getY());
        section.set("z", location.getZ());
        section.set("kingdom", kingdomId);
        section.set("state", state.name());
        section.set("owner-id", ownerId != null ? ownerId.toString() : "");
        section.set("owner-name", ownerName != null ? ownerName : "");
        
        section.set("text-offset.x", textOffset.getX());
        section.set("text-offset.y", textOffset.getY());
        section.set("text-offset.z", textOffset.getZ());
        
        section.set("items", storedItems);
    }

    public UUID getGraveId() {
        return graveId;
    }

    public Location getLocation() {
        return location.clone();
    }

    public String getKingdomId() {
        return kingdomId;
    }

    public GraveState getState() {
        return state;
    }

    public void setState(GraveState state) {
        this.state = state;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(UUID ownerId) {
        this.ownerId = ownerId;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    public List<ItemStack> getStoredItems() {
        return storedItems;
    }

    public void setStoredItems(List<ItemStack> items) {
        this.storedItems = new ArrayList<>(items);
    }

    public void clearStoredItems() {
        this.storedItems.clear();
    }

    public int getStoredItemsCount() {
        return (int) storedItems.stream().filter(item -> item != null && !item.getType().isAir()).count();
    }

    public Vector getTextOffset() {
        return textOffset.clone();
    }

    public void setTextOffset(Vector offset) {
        this.textOffset = offset.clone();
    }

    public Location getTextDisplayLocation() {
        return location.clone().add(textOffset);
    }

    public void reset() {
        this.state = GraveState.FREE;
        this.ownerId = null;
        this.ownerName = null;
        this.storedItems.clear();
    }
}
