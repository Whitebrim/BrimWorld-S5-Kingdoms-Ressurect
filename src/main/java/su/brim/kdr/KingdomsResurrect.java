package su.brim.kdr;

import org.bukkit.plugin.java.JavaPlugin;
import su.brim.kdr.commands.GraveCommand;
import su.brim.kdr.commands.KdrCommand;
import su.brim.kdr.config.ConfigManager;
import su.brim.kdr.data.GraveManager;
import su.brim.kdr.listeners.BlockListener;
import su.brim.kdr.listeners.ChunkLoadListener;
import su.brim.kdr.listeners.GraveInteractListener;
import su.brim.kdr.listeners.InventoryListener;
import su.brim.kdr.listeners.PlayerDeathListener;

public class KingdomsResurrect extends JavaPlugin {

    private static KingdomsResurrect instance;
    private ConfigManager configManager;
    private GraveManager graveManager;
    private GraveInteractListener graveInteractListener;
    private boolean kingdomsAvailable = false;

    @Override
    public void onEnable() {
        instance = this;
        
        // Инициализация конфига
        saveDefaultConfig();
        configManager = new ConfigManager(this);
        
        // Инициализация менеджера могил
        graveManager = new GraveManager(this);
        graveManager.loadGraves();
        
        // Создаём все TextDisplay после загрузки могил
        graveManager.createAllTextDisplays();
        
        // Проверка наличия KingdomsAddon
        if (getServer().getPluginManager().getPlugin("KingdomsAddon") != null) {
            kingdomsAvailable = true;
            getLogger().info("KingdomsAddon найден, интеграция включена.");
        } else {
            getLogger().warning("KingdomsAddon не найден! Проверка королевств отключена.");
        }
        
        // Регистрация команд
        KdrCommand kdrCommand = new KdrCommand(this);
        getCommand("kdr").setExecutor(kdrCommand);
        getCommand("kdr").setTabCompleter(kdrCommand);
        
        GraveCommand graveCommand = new GraveCommand(this);
        getCommand("grave").setExecutor(graveCommand);
        
        // Регистрация слушателей
        graveInteractListener = new GraveInteractListener(this);
        getServer().getPluginManager().registerEvents(graveInteractListener, this);
        getServer().getPluginManager().registerEvents(new PlayerDeathListener(this), this);
        getServer().getPluginManager().registerEvents(new InventoryListener(this), this);
        getServer().getPluginManager().registerEvents(new BlockListener(this), this);
        getServer().getPluginManager().registerEvents(new ChunkLoadListener(this), this);
        
        getLogger().info("KingdomsResurrect v" + getDescription().getVersion() + " успешно запущен!");
    }

    @Override
    public void onDisable() {
        if (graveManager != null) {
            // Сначала удаляем все TextDisplay
            graveManager.removeAllTextDisplays();
            // Затем сохраняем данные
            graveManager.saveGraves();
        }
        getLogger().info("KingdomsResurrect отключен.");
    }

    public static KingdomsResurrect getInstance() {
        return instance;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public GraveManager getGraveManager() {
        return graveManager;
    }

    public boolean isKingdomsAvailable() {
        return kingdomsAvailable;
    }
    
    public GraveInteractListener getGraveInteractListener() {
        return graveInteractListener;
    }
    
    public void reload() {
        reloadConfig();
        configManager = new ConfigManager(this);
        graveManager.removeAllTextDisplays();
        graveManager.loadGraves();
        graveManager.createAllTextDisplays();
    }
}
