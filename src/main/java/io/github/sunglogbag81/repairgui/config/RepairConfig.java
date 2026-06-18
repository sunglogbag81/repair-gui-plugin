package io.github.sunglogbag81.repairgui.config;

import io.github.sunglogbag81.repairgui.model.RepairTicketDefinition;
import io.github.sunglogbag81.repairgui.util.ColorUtil;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class RepairConfig {
    private static final DecimalFormat PERCENT_FORMAT = new DecimalFormat("0.##");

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
    private String previewName;
    private List<String> previewLore;
    private String applyName;
    private List<String> applyLore;
    private String successPreviewName;
    private List<String> successPreviewLore;
    private boolean requirePermission;
    private boolean closeReturnItems;
    private boolean blockShiftMoveIntoGui;
    private boolean onlyDamagedItems;
    private boolean allowUnsafeItems;
    private boolean allowDynamicPercentGive;
    private boolean allowTicketKeyFallback;
    private int maxGiveAmount;
    private Material dynamicTicketMaterial;
    private Integer dynamicTicketCustomModelData;
    private boolean dynamicTicketGlowing;
    private String dynamicTicketNameTemplate;
    private List<String> dynamicTicketLoreTemplate;
    private boolean citizensEnabled;
    private boolean citizensRequirePermission;
    private String openSound;
    private String successSound;
    private String failSound;
    private String giveSound;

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
        previewName = ColorUtil.colorize(config.getString("gui.preview-name", "&b수리 정보"));
        previewLore = ColorUtil.colorize(config.getStringList("gui.preview-lore"));
        applyName = ColorUtil.colorize(config.getString("gui.apply-name", "&a수리 실행"));
        applyLore = ColorUtil.colorize(config.getStringList("gui.apply-lore"));
        successPreviewName = ColorUtil.colorize(config.getString("gui.success-preview-name", "&a수리 완료"));
        successPreviewLore = ColorUtil.colorize(config.getStringList("gui.success-preview-lore"));

        requirePermission = config.getBoolean("features.require-permission", true);
        closeReturnItems = config.getBoolean("features.close-return-items", true);
        blockShiftMoveIntoGui = config.getBoolean("features.block-shift-move-into-gui", true);
        onlyDamagedItems = config.getBoolean("features.only-damaged-items", true);
        allowUnsafeItems = config.getBoolean("features.allow-unsafe-items", false);
        allowDynamicPercentGive = config.getBoolean("admin.allow-dynamic-percent-give", true);
        allowTicketKeyFallback = config.getBoolean("admin.allow-ticket-key-fallback", true);
        maxGiveAmount = Math.max(1, config.getInt("admin.max-give-amount", 64));

        dynamicTicketMaterial = material(config.getString("dynamic-ticket.material", "PAPER"), Material.PAPER);
        dynamicTicketCustomModelData = optionalInt(config, "dynamic-ticket.custom-model-data");
        dynamicTicketGlowing = config.getBoolean("dynamic-ticket.glowing", false);
        dynamicTicketNameTemplate = ColorUtil.colorize(config.getString("dynamic-ticket.display-name-template", "&#7fd4ff%percent%% 수리권"));
        dynamicTicketLoreTemplate = ColorUtil.colorize(config.getStringList("dynamic-ticket.lore-template"));

        citizensEnabled = config.getBoolean("citizens.enabled", false);
        citizensRequirePermission = config.getBoolean("citizens.require-permission", true);
        for (Object value : config.getList("citizens.npc-ids", List.of())) {
            Integer parsed = parseOptionalInt(value);
            if (parsed != null && parsed >= 0) {
                citizensNpcIds.add(parsed);
            }
        }

        openSound = config.getString("sounds.open", "BLOCK_ANVIL_USE");
        successSound = config.getString("sounds.success", "ENTITY_PLAYER_LEVELUP");
        failSound = config.getString("sounds.fail", "ENTITY_VILLAGER_NO");
        giveSound = config.getString("sounds.give", "ENTITY_ITEM_PICKUP");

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
                        material(entry.getString("material"), dynamicTicketMaterial),
                        ColorUtil.colorize(entry.getString("display-name", key)),
                        ColorUtil.colorize(entry.getStringList("lore")),
                        clampPercent(entry.getDouble("repair-percent", 100.0D)),
                        optionalInt(entry, "custom-model-data"),
                        entry.getBoolean("glowing", dynamicTicketGlowing)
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

    private Integer optionalInt(ConfigurationSection section, String path) {
        if (section == null || !section.contains(path)) {
            return null;
        }
        return parseOptionalInt(section.get(path));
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

    public double clampPercent(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0.0D;
        }
        return Math.max(0.0D, Math.min(100.0D, value));
    }

    public String formatPercent(double value) {
        return PERCENT_FORMAT.format(clampPercent(value));
    }

    public String buildDynamicDisplayName(double percent) {
        return dynamicTicketNameTemplate.replace("%percent%", formatPercent(percent));
    }

    public List<String> buildDynamicLore(double percent) {
        List<String> lore = new ArrayList<>();
        for (String line : dynamicTicketLoreTemplate) {
            lore.add(line.replace("%percent%", formatPercent(percent)));
        }
        return lore;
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

    public List<String> renderSuccessPreviewLore(Map<String, String> replacements) {
        return replaceAll(successPreviewLore, replacements);
    }

    public List<String> renderPreviewLore(Map<String, String> replacements) {
        return replaceAll(previewLore, replacements);
    }

    public List<String> renderApplyLore(Map<String, String> replacements) {
        return replaceAll(applyLore, replacements);
    }

    private List<String> replaceAll(List<String> source, Map<String, String> replacements) {
        List<String> result = new ArrayList<>();
        for (String line : source) {
            String value = line;
            for (Map.Entry<String, String> entry : replacements.entrySet()) {
                value = value.replace(entry.getKey(), entry.getValue());
            }
            result.add(value);
        }
        return result;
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
    public String getPreviewName() { return previewName; }
    public String getApplyName() { return applyName; }
    public String getSuccessPreviewName() { return successPreviewName; }
    public boolean isRequirePermission() { return requirePermission; }
    public boolean isCloseReturnItems() { return closeReturnItems; }
    public boolean isBlockShiftMoveIntoGui() { return blockShiftMoveIntoGui; }
    public boolean isOnlyDamagedItems() { return onlyDamagedItems; }
    public boolean isAllowUnsafeItems() { return allowUnsafeItems; }
    public boolean isAllowDynamicPercentGive() { return allowDynamicPercentGive; }
    public boolean isAllowTicketKeyFallback() { return allowTicketKeyFallback; }
    public int getMaxGiveAmount() { return maxGiveAmount; }
    public Material getDynamicTicketMaterial() { return dynamicTicketMaterial; }
    public Integer getDynamicTicketCustomModelData() { return dynamicTicketCustomModelData; }
    public boolean isDynamicTicketGlowing() { return dynamicTicketGlowing; }
    public boolean isCitizensEnabled() { return citizensEnabled; }
    public boolean isCitizensRequirePermission() { return citizensRequirePermission; }
    public Set<Integer> getCitizensNpcIds() { return Collections.unmodifiableSet(citizensNpcIds); }
    public String getOpenSound() { return openSound; }
    public String getSuccessSound() { return successSound; }
    public String getFailSound() { return failSound; }
    public String getGiveSound() { return giveSound; }
}
