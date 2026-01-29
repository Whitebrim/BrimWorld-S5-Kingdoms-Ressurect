package su.brim.kdr.listeners;

import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import su.brim.kdr.KingdomsResurrect;
import su.brim.kdr.data.Grave;
import su.brim.kdr.data.GraveState;
import su.brim.kdr.utils.MessageUtils;

import java.util.ArrayList;
import java.util.List;

public class PlayerDeathListener implements Listener {

    private final KingdomsResurrect plugin;

    public PlayerDeathListener(KingdomsResurrect plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();

        // Получаем могилу игрока
        Grave grave = plugin.getGraveManager().getPlayerGrave(player.getUniqueId());

        if (grave == null) {
            // У игрока нет могилы - стандартное поведение
            // Отправляем сообщение после респавна
            player.getScheduler().runDelayed(plugin, task -> {
                MessageUtils.send(player, "items-not-saved-no-grave");
            }, null, 20L); // 1 секунда после смерти
            return;
        }

        if (grave.getState() != GraveState.OCCUPIED) {
            // Могила уже использована или свободна
            player.getScheduler().runDelayed(plugin, task -> {
                MessageUtils.send(player, "items-not-saved-grave-used");
            }, null, 20L);
            return;
        }

        // Сохраняем все предметы в могилу
        List<ItemStack> itemsToSave = new ArrayList<>();

        // Собираем все дропнутые предметы
        for (ItemStack item : event.getDrops()) {
            if (item == null || item.getType().isAir()) {
                continue;
            }

            // Проверяем на проклятие утраты (Curse of Vanishing)
            if (item.containsEnchantment(Enchantment.VANISHING_CURSE)) {
                continue; // Пропускаем предметы с проклятием утраты
            }

            itemsToSave.add(item.clone());
        }

        // Если нечего сохранять
        if (itemsToSave.isEmpty()) {
            return;
        }

        // Сохраняем предметы в могилу
        grave.setStoredItems(itemsToSave);
        grave.setState(GraveState.USED);

        // Обновляем Text Display
        plugin.getGraveManager().updateTextDisplay(grave);
        plugin.getGraveManager().saveGraves();

        // Очищаем дроп
        event.getDrops().clear();

        // Сообщаем игроку после респавна
        player.getScheduler().runDelayed(plugin, task -> {
            MessageUtils.send(player, "items-saved");
        }, null, 20L);
    }
}
