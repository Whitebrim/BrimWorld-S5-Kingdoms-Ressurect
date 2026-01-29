package su.brim.kdr.config;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import su.brim.kdr.KingdomsResurrect;

import java.util.ArrayList;
import java.util.List;

public class ConfigManager {

    private final KingdomsResurrect plugin;
    private final FileConfiguration config;

    public ConfigManager(KingdomsResurrect plugin) {
        this.plugin = plugin;
        this.config = plugin.getConfig();
    }

    public ItemStack getIngredient1() {
        ConfigurationSection section = config.getConfigurationSection("grave-cost.ingredient1");
        if (section == null) {
            return new ItemStack(Material.DIAMOND, 10);
        }
        
        String materialName = section.getString("material", "DIAMOND");
        int amount = section.getInt("amount", 10);
        
        Material material = Material.matchMaterial(materialName);
        if (material == null) {
            plugin.getLogger().warning("Неверный материал в конфиге: " + materialName + ", используется DIAMOND");
            material = Material.DIAMOND;
        }
        
        return new ItemStack(material, amount);
    }

    public ItemStack getIngredient2() {
        ConfigurationSection section = config.getConfigurationSection("grave-cost.ingredient2");
        if (section == null) {
            return null;
        }
        
        String materialName = section.getString("material");
        if (materialName == null) {
            return null;
        }
        
        int amount = section.getInt("amount", 1);
        
        Material material = Material.matchMaterial(materialName);
        if (material == null) {
            plugin.getLogger().warning("Неверный материал в конфиге: " + materialName);
            return null;
        }
        
        return new ItemStack(material, amount);
    }

    public Vector getDefaultTextOffset() {
        double x = config.getDouble("default-text-offset.x", 0.5);
        double y = config.getDouble("default-text-offset.y", 1.5);
        double z = config.getDouble("default-text-offset.z", 0.5);
        return new Vector(x, y, z);
    }

    public String getMessage(String key) {
        return config.getString("messages." + key, "&cСообщение не найдено: " + key);
    }

    public String getPrefix() {
        return getMessage("prefix");
    }

    public Component getMessageComponent(String key) {
        String message = getPrefix() + getMessage(key);
        return LegacyComponentSerializer.legacyAmpersand().deserialize(message);
    }

    public Component getMessageComponentNoPrefix(String key) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(getMessage(key));
    }

    public String getTradeTitle() {
        return config.getString("trade-title", "Могила");
    }

    public String getReceiptName() {
        return config.getString("receipt-name", "&6Свидетельство о могиле");
    }

    public List<String> getReceiptLore() {
        return config.getStringList("receipt-lore");
    }

    public int getGravesPerPage() {
        return config.getInt("graves-per-page", 10);
    }
}
