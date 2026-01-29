package su.brim.kdr.listeners;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantInventory;
import su.brim.kdr.KingdomsResurrect;
import su.brim.kdr.data.Grave;
import su.brim.kdr.data.GraveState;
import su.brim.kdr.listeners.GraveInteractListener.GraveInventoryHolder;
import su.brim.kdr.utils.MessageUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class InventoryListener implements Listener {

    private final KingdomsResurrect plugin;
    // Отслеживаем успешные покупки: playerId -> graveId
    private final Set<UUID> confirmedPurchases = ConcurrentHashMap.newKeySet();

    public InventoryListener(KingdomsResurrect plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        // Проверяем торговлю с могилой
        if (event.getInventory().getType() == InventoryType.MERCHANT) {
            handleMerchantClick(event, player);
            return;
        }

        // Проверяем инвентарь могилы
        if (event.getInventory().getHolder() instanceof GraveInventoryHolder holder) {
            handleGraveInventoryClick(event, player, holder);
        }
    }

    private void handleMerchantClick(InventoryClickEvent event, Player player) {
        GraveInteractListener interactListener = getInteractListener();
        if (interactListener == null) {
            return;
        }

        UUID graveId = interactListener.getActiveTrades().get(player.getUniqueId());
        if (graveId == null) {
            return; // Не наша торговля
        }

        // Отслеживаем клик по слоту результата
        if (event.getSlotType() == InventoryType.SlotType.RESULT) {
            ItemStack result = event.getCurrentItem();
            if (result != null && !result.getType().isAir()) {
                // Проверяем наличие ингредиентов
                MerchantInventory merchantInv = (MerchantInventory) event.getInventory();
                
                ItemStack ingredient1Config = interactListener.getIngredient1();
                ItemStack ingredient2Config = interactListener.getIngredient2();
                
                ItemStack slot0 = merchantInv.getItem(0);
                ItemStack slot1 = merchantInv.getItem(1);
                
                boolean hasIngredient1 = slot0 != null && 
                        slot0.getType() == ingredient1Config.getType() && 
                        slot0.getAmount() >= ingredient1Config.getAmount();
                
                boolean hasIngredient2 = ingredient2Config == null || 
                        (slot1 != null && 
                         slot1.getType() == ingredient2Config.getType() && 
                         slot1.getAmount() >= ingredient2Config.getAmount());
                
                if (hasIngredient1 && hasIngredient2) {
                    // Покупка будет успешной - отмечаем
                    confirmedPurchases.add(player.getUniqueId());
                }
            }
        }
    }

    private void handleGraveInventoryClick(InventoryClickEvent event, Player player, GraveInventoryHolder holder) {
        Grave grave = holder.getGrave();

        // Админ в режиме просмотра не может изменять инвентарь
        if (holder.isAdminView()) {
            event.setCancelled(true);
            return;
        }

        // Обычный игрок может только забирать предметы (из верхнего инвентаря)
        if (event.getClickedInventory() == event.getView().getTopInventory()) {
            // Разрешаем забирать, но не класть
            if (event.getAction() == InventoryAction.PLACE_ALL ||
                event.getAction() == InventoryAction.PLACE_ONE ||
                event.getAction() == InventoryAction.PLACE_SOME ||
                event.getAction() == InventoryAction.SWAP_WITH_CURSOR) {
                
                // Проверяем, кладет ли игрок предмет
                if (event.getCursor() != null && !event.getCursor().getType().isAir()) {
                    event.setCancelled(true);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }

        // Обработка закрытия торговли
        if (event.getInventory().getType() == InventoryType.MERCHANT) {
            handleMerchantClose(player);
            return;
        }

        // Обработка закрытия инвентаря могилы
        if (event.getInventory().getHolder() instanceof GraveInventoryHolder holder) {
            handleGraveInventoryClose(event, player, holder);
        }
    }

    private void handleMerchantClose(Player player) {
        GraveInteractListener interactListener = getInteractListener();
        if (interactListener == null) {
            return;
        }

        UUID graveId = interactListener.getActiveTrades().remove(player.getUniqueId());
        if (graveId == null) {
            return;
        }

        // Проверяем, была ли подтверждена покупка
        boolean purchased = confirmedPurchases.remove(player.getUniqueId());
        if (!purchased) {
            return;
        }

        // Ищем могилу
        Grave grave = null;
        for (Grave g : plugin.getGraveManager().getAllGraves()) {
            if (g.getGraveId().equals(graveId)) {
                grave = g;
                break;
            }
        }

        if (grave == null || grave.getState() != GraveState.FREE) {
            return;
        }

        // Дополнительная проверка - ищем чек в инвентаре для подтверждения
        boolean hasReceipt = false;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getType() == Material.PAPER && item.hasItemMeta()) {
                if (item.getItemMeta().hasDisplayName()) {
                    String displayName = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                            .plainText().serialize(item.getItemMeta().displayName());
                    if (displayName.contains("Свидетельство") || displayName.contains("могил")) {
                        hasReceipt = true;
                        break;
                    }
                }
            }
        }

        if (!hasReceipt) {
            // Покупка не завершена (игрок закрыл окно до завершения)
            return;
        }

        // Проверяем, не занял ли игрок другую могилу
        Grave existingGrave = plugin.getGraveManager().getPlayerGrave(player.getUniqueId());
        if (existingGrave != null) {
            MessageUtils.send(player, "already-have-grave");
            return;
        }

        // Привязываем могилу к игроку
        plugin.getGraveManager().assignGraveToPlayer(grave, player);

        Location loc = grave.getLocation();
        MessageUtils.send(player, "grave-purchased",
                "%x%", String.valueOf(loc.getBlockX()),
                "%y%", String.valueOf(loc.getBlockY()),
                "%z%", String.valueOf(loc.getBlockZ()));
    }

    private void handleGraveInventoryClose(InventoryCloseEvent event, Player player, GraveInventoryHolder holder) {
        if (holder.isAdminView()) {
            return; // Админ просто смотрел
        }

        Grave grave = holder.getGrave();

        // Сохраняем оставшиеся предметы
        List<ItemStack> remainingItems = new ArrayList<>();
        for (ItemStack item : event.getInventory().getContents()) {
            if (item != null && !item.getType().isAir()) {
                remainingItems.add(item.clone());
            }
        }

        if (remainingItems.isEmpty()) {
            // Все предметы забраны - освобождаем могилу
            plugin.getGraveManager().releaseGrave(grave);
            MessageUtils.send(player, "grave-now-free");
        } else {
            // Сохраняем оставшиеся предметы
            grave.setStoredItems(remainingItems);
            plugin.getGraveManager().saveGraves();
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        // Запрещаем перетаскивание в инвентарь могилы
        if (event.getInventory().getHolder() instanceof GraveInventoryHolder holder) {
            if (!holder.isAdminView()) {
                // Проверяем, затрагивает ли перетаскивание верхний инвентарь
                int topSize = event.getView().getTopInventory().getSize();
                for (int slot : event.getRawSlots()) {
                    if (slot < topSize) {
                        event.setCancelled(true);
                        return;
                    }
                }
            }
        }
    }

    private GraveInteractListener getInteractListener() {
        return plugin.getGraveInteractListener();
    }
}
