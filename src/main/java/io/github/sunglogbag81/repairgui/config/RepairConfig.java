package io.github.sunglogbag81.repairgui.config;

import io.github.sunglogbag81.repairgui.model.RepairTicketDefinition;
import io.github.sunglogbag81.repairgui.util.ColorUtil;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class RepairConfig {
    private final JavaPlugin plugin;
    private final Map<String, RepairTicketDefinition> tickets = new LinkedHashMap<>();
    private final Set<Integer> citizensNpcIds = new LinkedHashSet<>();

    private String prefix;
    private String guiTitle;
    private int guiSize;
    private int itemSlot;
    private int ticketSlot;
    private int previewSlot;
    private int applySlot;
    private Material fillerMaterial;
    private String fillerName;
    private boolean requirePermission;
    private boolean closeReturnItems;
    private boolean blockShiftMoveIntoGui;
    private boolean onlyDamagedItems;
    private boolean citizensEnabled;
    private boolean citizensRequirePermission;

    public RepairConfig(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        plugin.reloadConfig();
        FileConfiguration config = plugin.getConfig();
        tickets.clear();
        citizensNpcIds.clear();

        prefix = optionalText(config, "messages.prefix");
        guiTitle = ColorUtil.colorize(config.getString("gui.title", "&b수리소"));
        guiSize = normalizeSize(config.getInt("gui.size", 27));
        itemSlot = config.getInt("gui.item-slot", 11);
        ticketSlot = config.getInt("gui.ticket-slot", 15);
        previewSlot = config.getInt("gui.preview-slot", 13);
        applySlot = config.getInt("gui.apply-slot", 22);
        fillerMaterial = material(config.getString("gui.filler-material"), Material.GRAY_STAINED_GLASS_PANE);
        fillerName = ColorUtil.colorize(config.getString("gui.filler-name", " "));

        requirePermission = config.getBoolean("features.require-permission", true);
        closeReturnItems = config.getBoolean("features.close-return-items", true);
        blockShiftMoveIntoGui = config.getBoolean("features.block-shift-move-into-gui", true);
        onlyDamagedItems = config.getBoolean("features.only-damaged-items", true);

        citizensEnabled = config.getBoolean("citizens.enabled", false);
        citizensRequirePermission = config.getBoolean("citizens.require-permission", true);
        for (Object value : config.getList("citizens.npc-ids", List.of())) {
            Integer parsed = parseOptionalInt(value);
            if (parsed != null && parsed >= 0) {
                citizensNpcIds.add(parsed);
            }
        }

        ConfigurationSection section = config.getConfigurationSection("repair-tickets");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection entry = section.getConfigurationSection(key);
                if (entry == null) {
                    continue;
                }
                RepairTicketDefinition definition = new RepairTicketDefinition(
                        key,
                        entry.getBoolean("enabled", true),
                        material(entry.getString("material"), Material.PAPER),
                        ColorUtil.colorize(entry.getString("display-name", key)),
                        ColorUtil.colorize(entry.getStringList("lore")),
                        Math.max(0.0D, entry.getDouble("repair-percent", 100.0D))
                );
                tickets.put(key.toLowerCase(Locale.ROOT), definition);
            }
        }
    }

    private int normalizeSize(int raw) {
        int value = Math.max(9, raw);
        return Math.min(54, ((value + 8) / 9) * 9);
    }

    private Material material(String raw, Material fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        Material material = Material.matchMaterial(raw.trim().toUpperCase(Locale.ROOT));
        return material == null ? fallback : material;
    }

    private String optionalText(FileConfiguration config, String path) {
        String raw = config.getString(path);
        if (raw == null || raw.isBlank()) {
            return "";
        }
        return ColorUtil.colorize(raw);
    }

    private Integer parseOptionalInt(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public String message(String key) {
        String raw = plugin.getConfig().getString("messages." + key);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return ColorUtil.colorize(prefix + raw);
    }

    public String message(String key, Map<String, String> replacements) {
        String value = message(key);
        if (value == null) {
            return null;
        }
        for (Map.Entry<String, String> entry : replacements.entrySet()) {
            value = value.replace(entry.getKey(), entry.getValue());
        }
        return value;
    }

    public void sendMessage(CommandSender sender, String key) {
        String value = message(key);
        if (value != null && sender != null) {
            sender.sendMessage(value);
        }
    }

    public void sendMessage(CommandSender sender, String key, Map<String, String> replacements) {
        String value = message(key, replacements);
        if (value != null && sender != null) {
            sender.sendMessage(value);
        }
    }

    public boolean isSlotInBounds(int slot) {
        return slot >= 0 && slot < guiSize;
    }

    public Map<String, RepairTicketDefinition> getTickets() {
        return Collections.unmodifiableMap(tickets);
    }

    public RepairTicketDefinition getTicket(String key) {
        return key == null ? null : tickets.get(key.toLowerCase(Locale.ROOT));
    }

    public String getGuiTitle() { return guiTitle; }
    public int getGuiSize() { return guiSize; }
    public int getItemSlot() { return itemSlot; }
    public int getTicketSlot() { return ticketSlot; }
    public int getPreviewSlot() { return previewSlot; }
    public int getApplySlot() { return applySlot; }
    public Material getFillerMaterial() { return fillerMaterial; }
    public String getFillerName() { return fillerName; }
    public boolean isRequirePermission() { return requirePermission; }
    public boolean isCloseReturnItems() { return closeReturnItems; }
    public boolean isBlockShiftMoveIntoGui() { return blockShiftMoveIntoGui; }
    public boolean isOnlyDamagedItems() { return onlyDamagedItems; }
    public boolean isCitizensEnabled() { return citizensEnabled; }
    public boolean isCitizensRequirePermission() { return citizensRequirePermission; }
    public Set<Integer> getCitizensNpcIds() { return Collections.unmodifiableSet(citizensNpcIds); }
}
