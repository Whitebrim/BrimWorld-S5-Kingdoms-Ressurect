package su.brim.kdr.listeners;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.Merchant;
import org.bukkit.inventory.meta.ItemMeta;
import su.brim.kdr.KingdomsResurrect;
import su.brim.kdr.data.Grave;
import su.brim.kdr.data.GraveState;
import su.brim.kdr.utils.MessageUtils;
import su.brim.kingdoms.api.KingdomsAPI;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class GraveInteractListener implements Listener {

    private final KingdomsResurrect plugin;
    // Отслеживаем активные торговые сессии: playerId -> graveId
    private final ConcurrentHashMap<UUID, UUID> activeTrades = new ConcurrentHashMap<>();

    public GraveInteractListener(KingdomsResurrect plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        Block block = event.getClickedBlock();
        if (block == null || !isShulkerBox(block.getType())) {
            return;
        }

        Grave grave = plugin.getGraveManager().getGraveAt(block.getLocation());
        if (grave == null) {
            return; // Обычный шалкер, не могила
        }

        event.setCancelled(true);
        Player player = event.getPlayer();

        // Воспроизводим звук песка душ при открытии могилы
        player.playSound(player.getLocation(), Sound.BLOCK_SOUL_SAND_PLACE, 1.0f, 0.5f);

        // Проверка прав администратора (админы могут открывать любые могилы)
        if (player.hasPermission("kdr.admin") && player.isSneaking()) {
            // Админ с шифтом - открыть содержимое напрямую для просмотра
            openGraveInventory(player, grave, true);
            return;
        }

        switch (grave.getState()) {
            case FREE:
                handleFreeGrave(player, grave);
                break;
            case OCCUPIED:
                handleOccupiedGrave(player, grave);
                break;
            case USED:
                handleUsedGrave(player, grave);
                break;
        }
    }

    private void handleFreeGrave(Player player, Grave grave) {
        // Проверка королевства
        if (!checkKingdom(player, grave)) {
            return;
        }

        // Проверка, есть ли уже могила у игрока
        Grave existingGrave = plugin.getGraveManager().getPlayerGrave(player.getUniqueId());
        if (existingGrave != null) {
            MessageUtils.send(player, "already-have-grave");
            return;
        }

        // Открываем окно торговли
        openTradeWindow(player, grave);
    }

    private void handleOccupiedGrave(Player player, Grave grave) {
        // Занятая могила - просто показываем информацию
        if (grave.getOwnerId() != null && grave.getOwnerId().equals(player.getUniqueId())) {
            MessageUtils.sendRaw(player, "&7Это ваша могила. Она активна и ожидает... вас.");
        } else {
            MessageUtils.sendRaw(player, "&7Эта могила принадлежит игроку &e" + 
                    (grave.getOwnerName() != null ? grave.getOwnerName() : "???") + "&7.");
        }
    }

    private void handleUsedGrave(Player player, Grave grave) {
        // Только владелец может забрать лут
        if (grave.getOwnerId() == null || !grave.getOwnerId().equals(player.getUniqueId())) {
            MessageUtils.send(player, "not-your-grave");
            return;
        }

        // Открываем инвентарь с лутом
        openGraveInventory(player, grave, false);
    }

    private boolean checkKingdom(Player player, Grave grave) {
        if (!plugin.isKingdomsAvailable()) {
            return true; // Без KingdomsAddon пропускаем проверку
        }

        KingdomsAPI api = KingdomsAPI.getInstance();
        if (api == null) {
            return true;
        }

        // Админы обходят проверку королевства
        if (api.isAdmin(player)) {
            return true;
        }

        String playerKingdom = api.getPlayerKingdom(player.getUniqueId());
        if (playerKingdom == null || !playerKingdom.equals(grave.getKingdomId())) {
            String kingdomDisplayName = api.getKingdomDisplayName(grave.getKingdomId());
            if (kingdomDisplayName == null) {
                kingdomDisplayName = grave.getKingdomId();
            }
            MessageUtils.send(player, "wrong-kingdom", "%kingdom%", kingdomDisplayName);
            return false;
        }

        return true;
    }

    private void openTradeWindow(Player player, Grave grave) {
        Location loc = grave.getLocation();

        // Создаем предмет-чек
        ItemStack receipt = new ItemStack(Material.PAPER);
        ItemMeta meta = receipt.getItemMeta();
        
        String receiptName = plugin.getConfigManager().getReceiptName();
        meta.displayName(LegacyComponentSerializer.legacyAmpersand().deserialize(receiptName));
        
        List<Component> lore = new ArrayList<>();
        for (String line : plugin.getConfigManager().getReceiptLore()) {
            line = line.replace("%x%", String.valueOf(loc.getBlockX()))
                       .replace("%y%", String.valueOf(loc.getBlockY()))
                       .replace("%z%", String.valueOf(loc.getBlockZ()));
            lore.add(LegacyComponentSerializer.legacyAmpersand().deserialize(line));
        }
        meta.lore(lore);
        receipt.setItemMeta(meta);

        // Создаем торговый рецепт с ингредиентами из конфига
        MerchantRecipe recipe = new MerchantRecipe(receipt, 1); // Максимум 1 покупка
        
        ItemStack ingredient1 = plugin.getConfigManager().getIngredient1();
        recipe.addIngredient(ingredient1);
        
        ItemStack ingredient2 = plugin.getConfigManager().getIngredient2();
        if (ingredient2 != null) {
            recipe.addIngredient(ingredient2);
        }
        
        recipe.setMaxUses(1);

        // Создаем торговца
        Merchant merchant = Bukkit.createMerchant(
                LegacyComponentSerializer.legacyAmpersand().deserialize(plugin.getConfigManager().getTradeTitle())
        );
        merchant.setRecipes(List.of(recipe));

        // Сохраняем сессию
        activeTrades.put(player.getUniqueId(), grave.getGraveId());

        // Открываем торговлю
        player.openMerchant(merchant, true);
    }

    private void openGraveInventory(Player player, Grave grave, boolean adminView) {
        // Создаем виртуальный инвентарь размером 54 (как большой сундук)
        String title = adminView ? "§c[Админ] Могила" : "§6Ваша могила";
        org.bukkit.inventory.Inventory inv = Bukkit.createInventory(
                new GraveInventoryHolder(grave, adminView),
                54,
                LegacyComponentSerializer.legacyAmpersand().deserialize(title)
        );

        // Заполняем предметами
        List<ItemStack> items = grave.getStoredItems();
        for (int i = 0; i < Math.min(items.size(), 54); i++) {
            ItemStack item = items.get(i);
            if (item != null && !item.getType().isAir()) {
                inv.setItem(i, item.clone());
            }
        }

        player.openInventory(inv);
    }

    public ConcurrentHashMap<UUID, UUID> getActiveTrades() {
        return activeTrades;
    }

    public ItemStack getIngredient1() {
        return plugin.getConfigManager().getIngredient1();
    }

    public ItemStack getIngredient2() {
        return plugin.getConfigManager().getIngredient2();
    }

    private boolean isShulkerBox(Material material) {
        return material.name().contains("SHULKER_BOX");
    }

    // Вспомогательный класс для идентификации инвентаря могилы
    public static class GraveInventoryHolder implements org.bukkit.inventory.InventoryHolder {
        private final Grave grave;
        private final boolean adminView;

        public GraveInventoryHolder(Grave grave, boolean adminView) {
            this.grave = grave;
            this.adminView = adminView;
        }

        public Grave getGrave() {
            return grave;
        }

        public boolean isAdminView() {
            return adminView;
        }

        @Override
        public org.bukkit.inventory.Inventory getInventory() {
            return null;
        }
    }
}
