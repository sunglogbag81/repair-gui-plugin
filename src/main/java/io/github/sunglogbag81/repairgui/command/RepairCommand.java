package io.github.sunglogbag81.repairgui.command;

import io.github.sunglogbag81.repairgui.RepairGuiPlugin;
import io.github.sunglogbag81.repairgui.config.RepairConfig;
import io.github.sunglogbag81.repairgui.model.RepairTicketDefinition;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class RepairCommand implements CommandExecutor, TabCompleter {
    private final RepairGuiPlugin plugin;
    private final RepairConfig config;

    public RepairCommand(RepairGuiPlugin plugin, RepairConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                config.sendMessage(sender, "player-only");
                return true;
            }
            if (config.isRequirePermission() && !player.hasPermission("repairgui.use")) {
                config.sendMessage(player, "no-permission");
                return true;
            }
            plugin.openMenu(player);
            return true;
        }

        return switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> handleReload(sender);
            case "list" -> handleList(sender);
            case "give" -> handleGive(sender, args);
            default -> {
                config.sendMessage(sender, "usage-admin");
                yield true;
            }
        };
    }

    private boolean handleReload(CommandSender sender) {
        if (!sender.hasPermission("repairgui.reload") && !sender.hasPermission("repairgui.admin")) {
            config.sendMessage(sender, "no-permission");
            return true;
        }
        plugin.reloadPlugin();
        config.sendMessage(sender, "config-reloaded");
        return true;
    }

    private boolean handleList(CommandSender sender) {
        if (!sender.hasPermission("repairgui.list") && !sender.hasPermission("repairgui.admin")) {
            config.sendMessage(sender, "no-permission");
            return true;
        }
        sender.sendMessage("수리권 키: " + String.join(", ", config.getTickets().keySet()));
        sender.sendMessage("추가로 /수리 give <플레이어> <0~100> [수량] 형식으로 자유 퍼센트 수리권도 지급할 수 있습니다.");
        return true;
    }

    private boolean handleGive(CommandSender sender, String[] args) {
        if (!sender.hasPermission("repairgui.give") && !sender.hasPermission("repairgui.admin")) {
            config.sendMessage(sender, "no-permission");
            return true;
        }
        if (args.length < 3) {
            config.sendMessage(sender, "usage-admin");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage("플레이어를 찾을 수 없습니다: " + args[1]);
            return true;
        }

        int amount = 1;
        if (args.length >= 4) {
            try {
                amount = Math.max(1, Math.min(config.getMaxGiveAmount(), Integer.parseInt(args[3])));
            } catch (NumberFormatException ignored) {
            }
        }

        Double percentValue = tryParseDouble(args[2]);
        var item = switchTicketOrPercent(args[2], percentValue);
        if (item == null) {
            config.sendMessage(sender, "unknown-ticket", Map.of("%key%", args[2]));
            return true;
        }
        item.setAmount(amount);
        target.getInventory().addItem(item);
        target.sendMessage("§a수리권을 지급받았습니다.");
        plugin.playGiveSound(target);
        String ticketLabel = item.hasItemMeta() && item.getItemMeta() != null && item.getItemMeta().hasDisplayName()
                ? item.getItemMeta().getDisplayName()
                : args[2];
        config.sendMessage(sender, "ticket-given", Map.of(
                "%player%", target.getName(),
                "%ticket%", ticketLabel,
                "%amount%", String.valueOf(amount)
        ));
        return true;
    }

    private org.bukkit.inventory.ItemStack switchTicketOrPercent(String token, Double percentValue) {
        if (percentValue != null && config.isAllowDynamicPercentGive()) {
            double clamped = config.clampPercent(percentValue);
            return plugin.createDynamicTicket(clamped);
        }
        if (!config.isAllowTicketKeyFallback()) {
            return null;
        }
        RepairTicketDefinition definition = config.getTicket(token);
        if (definition == null || !definition.enabled()) {
            return null;
        }
        return plugin.createTicketItem(definition);
    }

    private Double tryParseDouble(String input) {
        try {
            return Double.parseDouble(input.replace("%", "").trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return filter(List.of("reload", "list", "give"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            List<String> suggestions = new ArrayList<>(config.getTickets().keySet());
            suggestions.addAll(List.of("0", "10", "20", "30", "40", "50", "60", "70", "80", "90", "100"));
            return filter(suggestions, args[2]);
        }
        return List.of();
    }

    private List<String> filter(List<String> values, String input) {
        String lowered = input.toLowerCase(Locale.ROOT);
        return values.stream().filter(value -> value.toLowerCase(Locale.ROOT).startsWith(lowered)).toList();
    }
}
