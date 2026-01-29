package su.brim.kdr.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import su.brim.kdr.KingdomsResurrect;
import su.brim.kdr.data.Grave;
import su.brim.kdr.data.GraveState;
import su.brim.kdr.utils.MessageUtils;
import su.brim.kingdoms.api.KingdomsAPI;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class KdrCommand implements CommandExecutor, TabCompleter {

    private final KingdomsResurrect plugin;

    public KdrCommand(KingdomsResurrect plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("kdr.admin")) {
            MessageUtils.sendRaw(sender, "&cУ вас нет прав на эту команду.");
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        String subCommand = args[0].toLowerCase();

        switch (subCommand) {
            case "create":
                return handleCreate(sender, args);
            case "remove":
                return handleRemove(sender);
            case "tp":
                return handleTeleport(sender, args);
            case "tpcoord":
                return handleTpCoord(sender, args);
            case "info":
                return handleInfo(sender, args);
            case "list":
                return handleList(sender, args);
            case "reload":
                return handleReload(sender);
            case "textoffset":
                return handleTextOffset(sender, args);
            default:
                sendHelp(sender);
                return true;
        }
    }

    private void sendHelp(CommandSender sender) {
        MessageUtils.sendRaw(sender, "&6=== KingdomsResurrect Команды ===");
        MessageUtils.sendRaw(sender, "&e/kdr create <королевство> &7- Создать могилу из шалкера");
        MessageUtils.sendRaw(sender, "&e/kdr remove &7- Удалить могилу (смотря на шалкер)");
        MessageUtils.sendRaw(sender, "&e/kdr tp <игрок> &7- Телепортироваться к могиле игрока");
        MessageUtils.sendRaw(sender, "&e/kdr info <игрок> &7- Информация о могиле игрока");
        MessageUtils.sendRaw(sender, "&e/kdr list <королевство> [страница] &7- Список могил королевства");
        MessageUtils.sendRaw(sender, "&e/kdr textOffset <x> <y> <z> &7- Сменить смещение текста могилы");
        MessageUtils.sendRaw(sender, "&e/kdr reload &7- Перезагрузить конфигурацию");
    }

    private boolean handleCreate(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Эта команда только для игроков.");
            return true;
        }

        if (args.length < 2) {
            MessageUtils.sendRaw(sender, "&cИспользование: /kdr create <королевство>");
            return true;
        }

        String kingdomId = args[1];
        
        // Проверяем валидность королевства если KingdomsAddon доступен
        if (plugin.isKingdomsAvailable()) {
            KingdomsAPI api = KingdomsAPI.getInstance();
            if (api != null && !api.getAllKingdoms().contains(kingdomId)) {
                MessageUtils.sendRaw(sender, "&cКоролевство &e" + kingdomId + " &cне найдено!");
                MessageUtils.sendRaw(sender, "&7Доступные королевства: &e" + String.join(", ", api.getAllKingdoms()));
                return true;
            }
        }

        Block targetBlock = player.getTargetBlockExact(5);
        if (targetBlock == null || !isShulkerBox(targetBlock.getType())) {
            MessageUtils.send(sender, "not-shulker");
            return true;
        }

        Grave existingGrave = plugin.getGraveManager().getGraveAt(targetBlock.getLocation());
        if (existingGrave != null) {
            MessageUtils.send(sender, "grave-already-exists");
            return true;
        }

        Grave grave = plugin.getGraveManager().createGrave(targetBlock, kingdomId);
        if (grave != null) {
            MessageUtils.send(sender, "grave-created", "%kingdom%", kingdomId);
        } else {
            MessageUtils.sendRaw(sender, "&cОшибка создания могилы.");
        }

        return true;
    }

    private boolean handleRemove(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Эта команда только для игроков.");
            return true;
        }

        Block targetBlock = player.getTargetBlockExact(5);
        if (targetBlock == null || !isShulkerBox(targetBlock.getType())) {
            MessageUtils.send(sender, "not-shulker");
            return true;
        }

        if (plugin.getGraveManager().removeGrave(targetBlock)) {
            MessageUtils.send(sender, "grave-removed");
        } else {
            MessageUtils.send(sender, "grave-not-found");
        }

        return true;
    }

    private boolean handleTeleport(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Эта команда только для игроков.");
            return true;
        }

        if (args.length < 2) {
            MessageUtils.sendRaw(sender, "&cИспользование: /kdr tp <игрок>");
            return true;
        }

        String targetName = args[1];
        Player target = Bukkit.getPlayerExact(targetName);
        
        if (target == null) {
            // Пробуем найти по частичному имени
            target = Bukkit.getPlayer(targetName);
        }

        Grave grave = null;
        String playerNameForMessage = targetName;
        
        if (target != null) {
            grave = plugin.getGraveManager().getPlayerGrave(target.getUniqueId());
            playerNameForMessage = target.getName();
        } else {
            // Ищем среди оффлайн игроков по имени в могилах
            for (Grave g : plugin.getGraveManager().getAllGraves()) {
                if (g.getOwnerName() != null && g.getOwnerName().equalsIgnoreCase(targetName)) {
                    grave = g;
                    playerNameForMessage = g.getOwnerName();
                    break;
                }
            }
        }

        if (grave == null) {
            MessageUtils.send(sender, "player-no-grave", "%player%", targetName);
            return true;
        }

        final String finalPlayerName = playerNameForMessage;
        Location loc = grave.getLocation().add(0.5, 1, 0.5);
        player.teleportAsync(loc).thenAccept(success -> {
            if (success) {
                MessageUtils.send(player, "teleported", "%player%", finalPlayerName);
            }
        });

        return true;
    }

    private boolean handleInfo(CommandSender sender, String[] args) {
        if (args.length < 2) {
            MessageUtils.sendRaw(sender, "&cИспользование: /kdr info <игрок>");
            return true;
        }

        String targetName = args[1];
        Player target = Bukkit.getPlayer(targetName);
        
        Grave grave = null;
        String playerName = targetName;
        
        if (target != null) {
            grave = plugin.getGraveManager().getPlayerGrave(target.getUniqueId());
            playerName = target.getName();
        } else {
            // Ищем среди оффлайн игроков по имени
            for (Grave g : plugin.getGraveManager().getAllGraves()) {
                if (g.getOwnerName() != null && g.getOwnerName().equalsIgnoreCase(targetName)) {
                    grave = g;
                    playerName = g.getOwnerName();
                    break;
                }
            }
        }

        MessageUtils.sendNoPrefix(sender, "info-header", "%player%", playerName);

        if (grave == null) {
            MessageUtils.sendNoPrefix(sender, "info-no-grave");
            return true;
        }

        Location loc = grave.getLocation();
        MessageUtils.sendNoPrefix(sender, "info-grave-location",
                "%x%", String.valueOf(loc.getBlockX()),
                "%y%", String.valueOf(loc.getBlockY()),
                "%z%", String.valueOf(loc.getBlockZ()));

        String stateKey = switch (grave.getState()) {
            case FREE -> "state-free";
            case OCCUPIED -> "state-occupied";
            case USED -> "state-used";
        };
        String stateText = plugin.getConfigManager().getMessage(stateKey);
        MessageUtils.sendNoPrefix(sender, "info-grave-state", "%state%", stateText);
        
        MessageUtils.sendNoPrefix(sender, "info-items-count", "%count%", String.valueOf(grave.getStoredItemsCount()));

        return true;
    }

    private boolean handleReload(CommandSender sender) {
        plugin.reload();
        MessageUtils.send(sender, "config-reloaded");
        return true;
    }

    private boolean handleTextOffset(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Эта команда только для игроков.");
            return true;
        }

        if (args.length < 4) {
            MessageUtils.send(sender, "invalid-offset");
            return true;
        }

        Block targetBlock = player.getTargetBlockExact(5);
        if (targetBlock == null || !isShulkerBox(targetBlock.getType())) {
            MessageUtils.send(sender, "not-shulker");
            return true;
        }

        Grave grave = plugin.getGraveManager().getGraveAt(targetBlock.getLocation());
        if (grave == null) {
            MessageUtils.send(sender, "grave-not-found");
            return true;
        }

        try {
            double x = parseOffset(args[1], grave.getTextOffset().getX());
            double y = parseOffset(args[2], grave.getTextOffset().getY());
            double z = parseOffset(args[3], grave.getTextOffset().getZ());

            grave.setTextOffset(new Vector(x, y, z));
            plugin.getGraveManager().updateTextDisplayPosition(grave);

            MessageUtils.send(sender, "text-offset-set",
                    "%x%", String.format("%.1f", x),
                    "%y%", String.format("%.1f", y),
                    "%z%", String.format("%.1f", z));

        } catch (NumberFormatException e) {
            MessageUtils.send(sender, "invalid-offset");
        }

        return true;
    }

    private boolean handleList(CommandSender sender, String[] args) {
        if (args.length < 2) {
            MessageUtils.sendRaw(sender, "&cИспользование: /kdr list <королевство> [страница]");
            return true;
        }

        String kingdomId = args[1];
        int page = 1;
        
        if (args.length >= 3) {
            try {
                page = Integer.parseInt(args[2]);
                if (page < 1) page = 1;
            } catch (NumberFormatException e) {
                page = 1;
            }
        }

        // Собираем могилы этого королевства
        List<Grave> kingdomGraves = plugin.getGraveManager().getAllGraves().stream()
                .filter(g -> g.getKingdomId().equalsIgnoreCase(kingdomId))
                .collect(Collectors.toList());

        if (kingdomGraves.isEmpty()) {
            MessageUtils.sendNoPrefix(sender, "list-no-graves");
            return true;
        }

        int perPage = plugin.getConfigManager().getGravesPerPage();
        int totalPages = (int) Math.ceil((double) kingdomGraves.size() / perPage);
        
        if (page > totalPages) page = totalPages;

        // Получаем отображаемое имя королевства
        String kingdomDisplayName = kingdomId;
        if (plugin.isKingdomsAvailable()) {
            KingdomsAPI api = KingdomsAPI.getInstance();
            if (api != null) {
                String display = api.getKingdomDisplayName(kingdomId);
                if (display != null) {
                    kingdomDisplayName = display;
                }
            }
        }

        // Заголовок
        String header = plugin.getConfigManager().getMessage("list-header")
                .replace("%kingdom%", kingdomDisplayName)
                .replace("%page%", String.valueOf(page))
                .replace("%pages%", String.valueOf(totalPages));
        sender.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(header));

        // Выводим могилы текущей страницы
        int startIndex = (page - 1) * perPage;
        int endIndex = Math.min(startIndex + perPage, kingdomGraves.size());

        for (int i = startIndex; i < endIndex; i++) {
            Grave grave = kingdomGraves.get(i);
            Location loc = grave.getLocation();
            
            String stateKey = switch (grave.getState()) {
                case FREE -> "state-free";
                case OCCUPIED -> "state-occupied";
                case USED -> "state-used";
            };
            String stateText = plugin.getConfigManager().getMessage(stateKey);
            
            String ownerText = "";
            if (grave.getOwnerName() != null && grave.getState() != GraveState.FREE) {
                ownerText = "&7(" + grave.getOwnerName() + ")";
            }

            String entryText = plugin.getConfigManager().getMessage("list-entry")
                    .replace("%num%", String.valueOf(i + 1))
                    .replace("%x%", String.valueOf(loc.getBlockX()))
                    .replace("%y%", String.valueOf(loc.getBlockY()))
                    .replace("%z%", String.valueOf(loc.getBlockZ()))
                    .replace("%state%", stateText)
                    .replace("%owner%", ownerText);

            // Создаём кликабельный компонент для телепортации
            Component entry = LegacyComponentSerializer.legacyAmpersand().deserialize(entryText);
            
            if (sender instanceof Player) {
                String tpCommand = "/kdr tpcoord " + loc.getBlockX() + " " + loc.getBlockY() + " " + loc.getBlockZ();
                String hoverText = plugin.getConfigManager().getMessage("list-click-to-tp");
                
                entry = entry.clickEvent(ClickEvent.runCommand(tpCommand))
                        .hoverEvent(HoverEvent.showText(
                                LegacyComponentSerializer.legacyAmpersand().deserialize(hoverText)
                        ));
            }
            
            sender.sendMessage(entry);
        }

        // Футер с навигацией
        if (totalPages > 1) {
            Component footer = Component.empty();
            
            if (page > 1) {
                Component prev = LegacyComponentSerializer.legacyAmpersand().deserialize("&e[◄ Назад] ")
                        .clickEvent(ClickEvent.runCommand("/kdr list " + kingdomId + " " + (page - 1)))
                        .hoverEvent(HoverEvent.showText(Component.text("Страница " + (page - 1))));
                footer = footer.append(prev);
            }
            
            footer = footer.append(LegacyComponentSerializer.legacyAmpersand()
                    .deserialize("&7Страница " + page + "/" + totalPages));
            
            if (page < totalPages) {
                Component next = LegacyComponentSerializer.legacyAmpersand().deserialize(" &e[Вперёд ►]")
                        .clickEvent(ClickEvent.runCommand("/kdr list " + kingdomId + " " + (page + 1)))
                        .hoverEvent(HoverEvent.showText(Component.text("Страница " + (page + 1))));
                footer = footer.append(next);
            }
            
            sender.sendMessage(footer);
        }

        return true;
    }

    private boolean handleTpCoord(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Эта команда только для игроков.");
            return true;
        }

        if (args.length < 4) {
            return true;
        }

        try {
            int x = Integer.parseInt(args[1]);
            int y = Integer.parseInt(args[2]);
            int z = Integer.parseInt(args[3]);
            
            Location loc = new Location(player.getWorld(), x + 0.5, y + 1, z + 0.5);
            player.teleportAsync(loc).thenAccept(success -> {
                if (success) {
                    MessageUtils.sendRaw(player, "&aТелепортация к могиле.");
                }
            });
        } catch (NumberFormatException e) {
            // Игнорируем
        }

        return true;
    }

    private double parseOffset(String value, double current) {
        if (value.equals("~")) {
            return current;
        }
        if (value.startsWith("~")) {
            return current + Double.parseDouble(value.substring(1));
        }
        return Double.parseDouble(value);
    }

    private boolean isShulkerBox(Material material) {
        return material.name().contains("SHULKER_BOX");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("kdr.admin")) {
            return List.of();
        }

        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            completions.addAll(Arrays.asList("create", "remove", "tp", "info", "list", "reload", "textOffset"));
        } else if (args.length == 2) {
            switch (args[0].toLowerCase()) {
                case "create":
                case "list":
                    if (plugin.isKingdomsAvailable()) {
                        KingdomsAPI api = KingdomsAPI.getInstance();
                        if (api != null) {
                            completions.addAll(api.getAllKingdoms());
                        }
                    } else {
                        completions.addAll(Arrays.asList("snow_kingdom", "forest_kingdom", "tropical_kingdom"));
                    }
                    break;
                case "tp":
                case "info":
                    completions.addAll(Bukkit.getOnlinePlayers().stream()
                            .map(Player::getName)
                            .collect(Collectors.toList()));
                    // Добавляем оффлайн владельцев могил
                    for (Grave g : plugin.getGraveManager().getAllGraves()) {
                        if (g.getOwnerName() != null && !completions.contains(g.getOwnerName())) {
                            completions.add(g.getOwnerName());
                        }
                    }
                    break;
                case "textoffset":
                    completions.add("~");
                    completions.add("0");
                    break;
            }
        } else if (args.length == 3) {
            if (args[0].equalsIgnoreCase("textoffset")) {
                completions.add("~");
                completions.add("0");
                completions.add("1.5");
            } else if (args[0].equalsIgnoreCase("list")) {
                completions.addAll(Arrays.asList("1", "2", "3"));
            }
        } else if (args.length == 4) {
            if (args[0].equalsIgnoreCase("textoffset")) {
                completions.add("~");
                completions.add("0");
            }
        }

        String input = args[args.length - 1].toLowerCase();
        return completions.stream()
                .filter(s -> s.toLowerCase().startsWith(input))
                .collect(Collectors.toList());
    }
}
