package su.brim.kdr.data;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import su.brim.kdr.KingdomsResurrect;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class GraveManager {

    private final KingdomsResurrect plugin;
    private final Map<UUID, Grave> graves; // graveId -> Grave
    private final Map<Location, UUID> locationToGrave; // location -> graveId
    private final Map<UUID, UUID> playerToGrave; // playerId -> graveId
    
    // Храним созданные TextDisplay в памяти (graveId -> TextDisplay UUID)
    private final Map<UUID, UUID> textDisplays = new ConcurrentHashMap<>();
    
    private File gravesFile;
    private FileConfiguration gravesConfig;

    public GraveManager(KingdomsResurrect plugin) {
        this.plugin = plugin;
        this.graves = new ConcurrentHashMap<>();
        this.locationToGrave = new ConcurrentHashMap<>();
        this.playerToGrave = new ConcurrentHashMap<>();
    }

    public void loadGraves() {
        graves.clear();
        locationToGrave.clear();
        playerToGrave.clear();
        
        gravesFile = new File(plugin.getDataFolder(), "graves.yml");
        if (!gravesFile.exists()) {
            try {
                gravesFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("Не удалось создать файл graves.yml: " + e.getMessage());
                return;
            }
        }
        
        gravesConfig = YamlConfiguration.loadConfiguration(gravesFile);
        ConfigurationSection gravesSection = gravesConfig.getConfigurationSection("graves");
        
        if (gravesSection == null) {
            plugin.getLogger().info("Могилы не найдены в конфигурации.");
            return;
        }
        
        int loaded = 0;
        for (String key : gravesSection.getKeys(false)) {
            try {
                Grave grave = Grave.fromConfig(gravesSection.getConfigurationSection(key));
                if (grave != null) {
                    graves.put(grave.getGraveId(), grave);
                    locationToGrave.put(normalizeLocation(grave.getLocation()), grave.getGraveId());
                    
                    if (grave.getOwnerId() != null && grave.getState() != GraveState.FREE) {
                        playerToGrave.put(grave.getOwnerId(), grave.getGraveId());
                    }
                    
                    loaded++;
                }
            } catch (Exception e) {
                plugin.getLogger().warning("Ошибка загрузки могилы " + key + ": " + e.getMessage());
            }
        }
        
        plugin.getLogger().info("Загружено " + loaded + " могил.");
    }
    
    /**
     * Создаёт TextDisplay для могил в уже загруженных чанках при включении плагина.
     * Остальные будут созданы через ChunkLoadListener при загрузке чанков.
     */
    public void createAllTextDisplays() {
        int created = 0;
        for (Grave grave : graves.values()) {
            Location loc = grave.getLocation();
            World world = loc.getWorld();
            if (world != null && world.isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4)) {
                createTextDisplay(grave);
                created++;
            }
        }
        plugin.getLogger().info("Создано " + created + "/" + graves.size() + " Text Display (остальные будут созданы при загрузке чанков).");
    }

    /**
     * Создаёт TextDisplay для могилы, если он ещё не существует.
     * Вызывается из ChunkLoadListener при загрузке чанка.
     */
    public void ensureTextDisplay(Grave grave) {
        UUID existingDisplayId = textDisplays.get(grave.getGraveId());

        if (existingDisplayId != null) {
            // Проверяем что энтити ещё живо
            Location loc = grave.getTextDisplayLocation();
            Bukkit.getRegionScheduler().execute(plugin, loc, () -> {
                Entity entity = Bukkit.getEntity(existingDisplayId);
                if (entity == null || entity.isDead()) {
                    // Энтити пропало — пересоздаём
                    textDisplays.remove(grave.getGraveId());
                    createTextDisplay(grave);
                }
            });
        } else {
            createTextDisplay(grave);
        }
    }
    
    /**
     * Удаляет все TextDisplay при выключении плагина
     */
    public void removeAllTextDisplays() {
        for (Map.Entry<UUID, UUID> entry : textDisplays.entrySet()) {
            UUID graveId = entry.getKey();
            UUID displayId = entry.getValue();
            
            Grave grave = graves.get(graveId);
            if (grave == null) continue;
            
            // Синхронно удаляем, так как сервер выключается
            try {
                Entity entity = Bukkit.getEntity(displayId);
                if (entity != null) {
                    entity.remove();
                }
            } catch (Exception e) {
                // Игнорируем ошибки при выключении
            }
        }
        textDisplays.clear();
        plugin.getLogger().info("Text Display удалены.");
    }

    public void saveGraves() {
        if (gravesConfig == null) {
            gravesConfig = new YamlConfiguration();
        }
        
        gravesConfig.set("graves", null);
        ConfigurationSection gravesSection = gravesConfig.createSection("graves");
        
        for (Grave grave : graves.values()) {
            grave.saveToConfig(gravesSection);
        }
        
        try {
            gravesConfig.save(gravesFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Не удалось сохранить graves.yml: " + e.getMessage());
        }
    }

    private Location normalizeLocation(Location loc) {
        return new Location(loc.getWorld(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
    }

    public Grave createGrave(Block block, String kingdomId) {
        Location loc = normalizeLocation(block.getLocation());
        
        if (locationToGrave.containsKey(loc)) {
            return null; // Уже есть могила
        }
        
        UUID graveId = UUID.randomUUID();
        Grave grave = new Grave(graveId, loc, kingdomId);
        
        // Установка смещения текста по умолчанию из конфига
        grave.setTextOffset(plugin.getConfigManager().getDefaultTextOffset());
        
        graves.put(graveId, grave);
        locationToGrave.put(loc, graveId);
        
        // Создаем Text Display
        createTextDisplay(grave);
        
        saveGraves();
        return grave;
    }

    public boolean removeGrave(Block block) {
        Location loc = normalizeLocation(block.getLocation());
        UUID graveId = locationToGrave.remove(loc);
        
        if (graveId == null) {
            return false;
        }
        
        Grave grave = graves.remove(graveId);
        if (grave != null) {
            if (grave.getOwnerId() != null) {
                playerToGrave.remove(grave.getOwnerId());
            }
            removeTextDisplay(grave);
        }
        
        saveGraves();
        return true;
    }

    public Grave getGraveAt(Location location) {
        Location loc = normalizeLocation(location);
        UUID graveId = locationToGrave.get(loc);
        return graveId != null ? graves.get(graveId) : null;
    }

    public Grave getPlayerGrave(UUID playerId) {
        UUID graveId = playerToGrave.get(playerId);
        return graveId != null ? graves.get(graveId) : null;
    }

    public void assignGraveToPlayer(Grave grave, org.bukkit.entity.Player player) {
        // Убираем предыдущую привязку если была
        if (grave.getOwnerId() != null) {
            playerToGrave.remove(grave.getOwnerId());
        }
        
        grave.setOwnerId(player.getUniqueId());
        grave.setOwnerName(player.getName());
        grave.setState(GraveState.OCCUPIED);
        
        playerToGrave.put(player.getUniqueId(), grave.getGraveId());
        
        updateTextDisplay(grave);
        saveGraves();
    }

    public void releaseGrave(Grave grave) {
        if (grave.getOwnerId() != null) {
            playerToGrave.remove(grave.getOwnerId());
        }
        grave.reset();
        updateTextDisplay(grave);
        saveGraves();
    }

    public Collection<Grave> getAllGraves() {
        return graves.values();
    }

    // Text Display методы
    private void createTextDisplay(Grave grave) {
        Location loc = grave.getTextDisplayLocation();
        World world = loc.getWorld();
        
        if (world == null) return;
        
        // Используем RegionScheduler для Folia
        Bukkit.getRegionScheduler().execute(plugin, loc, () -> {
            TextDisplay display = world.spawn(loc, TextDisplay.class, td -> {
                td.text(getDisplayText(grave));
                td.setBillboard(Display.Billboard.CENTER);
                td.setAlignment(TextDisplay.TextAlignment.CENTER);
                td.setShadowed(true);
                td.setViewRange(32f);
                td.setPersistent(false); // НЕ сохраняем в мире!
            });
            
            textDisplays.put(grave.getGraveId(), display.getUniqueId());
        });
    }

    private void removeTextDisplay(Grave grave) {
        UUID displayId = textDisplays.remove(grave.getGraveId());
        if (displayId == null) return;
        
        Location loc = grave.getTextDisplayLocation();
        
        Bukkit.getRegionScheduler().execute(plugin, loc, () -> {
            Entity entity = Bukkit.getEntity(displayId);
            if (entity != null) {
                entity.remove();
            }
        });
    }

    public void updateTextDisplay(Grave grave) {
        UUID displayId = textDisplays.get(grave.getGraveId());
        Location loc = grave.getTextDisplayLocation();
        
        Bukkit.getRegionScheduler().execute(plugin, loc, () -> {
            Entity entity = displayId != null ? Bukkit.getEntity(displayId) : null;
            
            if (entity instanceof TextDisplay textDisplay) {
                textDisplay.text(getDisplayText(grave));
            } else {
                // Если не найден, создаем новый
                createTextDisplay(grave);
            }
        });
    }

    public void updateTextDisplayPosition(Grave grave) {
        // Удаляем старый и создаём новый в новой позиции
        removeTextDisplay(grave);
        
        // Небольшая задержка чтобы удаление успело выполниться
        Bukkit.getRegionScheduler().execute(plugin, grave.getTextDisplayLocation(), () -> {
            createTextDisplay(grave);
        });
        
        saveGraves();
    }

    private Component getDisplayText(Grave grave) {
        String text;
        switch (grave.getState()) {
            case FREE:
                text = plugin.getConfigManager().getMessage("display-free");
                break;
            case OCCUPIED:
                text = plugin.getConfigManager().getMessage("display-occupied")
                        .replace("%player%", grave.getOwnerName() != null ? grave.getOwnerName() : "???");
                break;
            case USED:
                text = plugin.getConfigManager().getMessage("display-used")
                        .replace("%player%", grave.getOwnerName() != null ? grave.getOwnerName() : "???");
                break;
            default:
                text = "???";
        }
        
        return LegacyComponentSerializer.legacyAmpersand().deserialize(text);
    }
}
