package io.github.sunglogbag81.repairgui;

import io.github.sunglogbag81.repairgui.command.RepairCommand;
import io.github.sunglogbag81.repairgui.config.RepairConfig;
import io.github.sunglogbag81.repairgui.gui.RepairMenuHolder;
import io.github.sunglogbag81.repairgui.listener.CitizensRepairListener;
import io.github.sunglogbag81.repairgui.listener.RepairGuiListener;
import io.github.sunglogbag81.repairgui.model.RepairTicketDefinition;
import io.github.sunglogbag81.repairgui.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.command.PluginCommand;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class RepairGuiPlugin extends JavaPlugin {
    private RepairConfig repairConfig;
    private NamespacedKey ticketKey;
    private NamespacedKey percentKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        ticketKey = new NamespacedKey(this, "repair-ticket-key");
        percentKey = new NamespacedKey(this, "repair-ticket-percent");
        repairConfig = new RepairConfig(this);
        repairConfig.reload();

        PluginCommand command = getCommand("수리");
        if (command != null) {
            RepairCommand repairCommand = new RepairCommand(this, repairConfig);
            command.setExecutor(repairCommand);
            command.setTabCompleter(repairCommand);
        }

        getServer().getPluginManager().registerEvents(new RepairGuiListener(this, repairConfig), this);
        if (Bukkit.getPluginManager().getPlugin("Citizens") != null) {
            getServer().getPluginManager().registerEvents(new CitizensRepairListener(this, repairConfig), this);
        }
    }

    public void reloadPlugin() {
        repairConfig.reload();
    }

    public RepairConfig getRepairConfig() {
        return repairConfig;
    }

    public String getTicketKey(ItemStack itemStack) {
        if (itemStack == null || itemStack.getType().isAir() || !itemStack.hasItemMeta()) {
            return null;
        }
        return itemStack.getItemMeta().getPersistentDataContainer().get(ticketKey, PersistentDataType.STRING);
    }

    public Double getTicketPercent(ItemStack itemStack) {
        if (itemStack == null || itemStack.getType().isAir() || !itemStack.hasItemMeta()) {
            return null;
        }
        Double stored = itemStack.getItemMeta().getPersistentDataContainer().get(percentKey, PersistentDataType.DOUBLE);
        return stored == null ? null : repairConfig.clampPercent(stored);
    }

    public ItemStack createTicketItem(RepairTicketDefinition definition) {
        return createTicketItem(definition.key(), definition.material(), definition.displayName(), definition.lore(), definition.repairPercent(), definition.customModelData(), definition.glowing());
    }

    public ItemStack createDynamicTicket(double percent) {
        double clamped = repairConfig.clampPercent(percent);
        String key = "dynamic_" + repairConfig.formatPercent(clamped).replace('.', '_');
        return createTicketItem(
                key,
                repairConfig.getDynamicTicketMaterial(),
                repairConfig.buildDynamicDisplayName(clamped),
                repairConfig.buildDynamicLore(clamped),
                clamped,
                repairConfig.getDynamicTicketCustomModelData(),
                repairConfig.isDynamicTicketGlowing()
        );
    }

    private ItemStack createTicketItem(String key, Material material, String displayName, List<String> lore, double percent, Integer customModelData, boolean glowing) {
        ItemStack itemStack = new ItemStack(material);
        ItemMeta meta = itemStack.getItemMeta();
        if (meta == null) {
            return itemStack;
        }
        meta.setDisplayName(displayName);
        meta.setLore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        if (customModelData != null) {
            meta.setCustomModelData(customModelData);
        }
        if (glowing) {
            meta.addEnchant(Enchantment.DURABILITY, 1, true);
        }
        meta.getPersistentDataContainer().set(ticketKey, PersistentDataType.STRING, key.toLowerCase(Locale.ROOT));
        meta.getPersistentDataContainer().set(percentKey, PersistentDataType.DOUBLE, repairConfig.clampPercent(percent));
        itemStack.setItemMeta(meta);
        return itemStack;
    }

    public Inventory createMenu() {
        RepairMenuHolder holder = new RepairMenuHolder();
        Inventory inventory = Bukkit.createInventory(holder, repairConfig.getGuiSize(), repairConfig.getGuiTitle());
        holder.setInventory(inventory);

        ItemStack filler = new ItemStack(repairConfig.getFillerMaterial());
        ItemMeta fillerMeta = filler.getItemMeta();
        if (fillerMeta != null) {
            fillerMeta.setDisplayName(repairConfig.getFillerName());
            filler.setItemMeta(fillerMeta);
        }
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, filler);
        }

        setIfValid(inventory, repairConfig.getItemSlot(), null);
        setIfValid(inventory, repairConfig.getTicketSlot(), null);
        setIfValid(inventory, repairConfig.getPreviewSlot(), guide(Material.ANVIL, repairConfig.getPreviewName(), repairConfig.renderPreviewLore(Map.of("%percent%", "0", "%repair_amount%", "0", "%remaining_damage%", "0"))));
        setIfValid(inventory, repairConfig.getApplySlot(), guide(Material.EMERALD, repairConfig.getApplyName(), repairConfig.renderApplyLore(Map.of("%percent%", "0", "%repair_amount%", "0", "%remaining_damage%", "0"))));
        return inventory;
    }

    public void openMenu(Player player) {
        player.openInventory(createMenu());
        repairConfig.sendMessage(player, "opened");
        playSound(player, repairConfig.getOpenSound());
    }

    public void attemptRepair(Player player, Inventory inventory) {
        if (!repairConfig.isSlotInBounds(repairConfig.getItemSlot()) || !repairConfig.isSlotInBounds(repairConfig.getTicketSlot())) {
            return;
        }
        ItemStack item = inventory.getItem(repairConfig.getItemSlot());
        ItemStack ticket = inventory.getItem(repairConfig.getTicketSlot());
        if (item == null || item.getType().isAir()) {
            repairConfig.sendMessage(player, "invalid-item");
            playSound(player, repairConfig.getFailSound());
            return;
        }
        if (!(item.getItemMeta() instanceof Damageable damageable)) {
            repairConfig.sendMessage(player, "item-not-damageable");
            playSound(player, repairConfig.getFailSound());
            return;
        }
        int maxDurability = item.getType().getMaxDurability();
        if (maxDurability <= 0) {
            repairConfig.sendMessage(player, "item-not-damageable");
            playSound(player, repairConfig.getFailSound());
            return;
        }
        int currentDamage = damageable.getDamage();
        if (!repairConfig.isAllowUnsafeItems() && repairConfig.isOnlyDamagedItems() && currentDamage <= 0) {
            repairConfig.sendMessage(player, "item-not-damaged");
            playSound(player, repairConfig.getFailSound());
            return;
        }

        Double storedPercent = getTicketPercent(ticket);
        String ticketId = getTicketKey(ticket);
        RepairTicketDefinition definition = repairConfig.getTicket(ticketId);
        double repairPercent;
        String ticketName;
        if (storedPercent != null) {
            repairPercent = storedPercent;
            ticketName = ticket.hasItemMeta() && ticket.getItemMeta() != null && ticket.getItemMeta().hasDisplayName()
                    ? ticket.getItemMeta().getDisplayName()
                    : repairConfig.buildDynamicDisplayName(repairPercent);
        } else if (definition != null && definition.enabled()) {
            repairPercent = definition.repairPercent();
            ticketName = definition.displayName();
        } else {
            repairConfig.sendMessage(player, "invalid-ticket");
            playSound(player, repairConfig.getFailSound());
            return;
        }

        int repairAmount = (int) Math.ceil(maxDurability * (repairPercent / 100.0D));
        if (repairPercent >= 100.0D) {
            repairAmount = currentDamage;
        }
        int newDamage = Math.max(0, currentDamage - repairAmount);
        damageable.setDamage(newDamage);
        item.setItemMeta((ItemMeta) damageable);
        inventory.setItem(repairConfig.getItemSlot(), item);
        inventory.setItem(repairConfig.getPreviewSlot(), guide(
                Material.NETHER_STAR,
                repairConfig.getSuccessPreviewName(),
                repairConfig.renderSuccessPreviewLore(Map.of(
                        "%ticket%", ticketName,
                        "%percent%", repairConfig.formatPercent(repairPercent),
                        "%repair_amount%", String.valueOf(currentDamage - newDamage),
                        "%remaining_damage%", String.valueOf(newDamage)
                ))
        ));
        consumeOne(inventory, repairConfig.getTicketSlot());
        repairConfig.sendMessage(player, "success", Map.of(
                "%ticket%", ticketName,
                "%percent%", repairConfig.formatPercent(repairPercent),
                "%repaired%", String.valueOf(currentDamage - newDamage),
                "%remaining_damage%", String.valueOf(newDamage)
        ));
        playSound(player, repairConfig.getSuccessSound());
    }

    public void playGiveSound(Player player) {
        playSound(player, repairConfig.getGiveSound());
    }

    private void consumeOne(Inventory inventory, int slot) {
        ItemStack item = inventory.getItem(slot);
        if (item == null) {
            return;
        }
        if (item.getAmount() <= 1) {
            inventory.setItem(slot, null);
            return;
        }
        item.setAmount(item.getAmount() - 1);
        inventory.setItem(slot, item);
    }

    private void setIfValid(Inventory inventory, int slot, ItemStack itemStack) {
        if (repairConfig.isSlotInBounds(slot) && slot < inventory.getSize()) {
            inventory.setItem(slot, itemStack);
        }
    }

    private ItemStack guide(Material material, String name, List<String> lore) {
        ItemStack itemStack = new ItemStack(material);
        ItemMeta meta = itemStack.getItemMeta();
        if (meta == null) {
            return itemStack;
        }
        meta.setDisplayName(ColorUtil.colorize(name));
        meta.setLore(ColorUtil.colorize(lore));
        itemStack.setItemMeta(meta);
        return itemStack;
    }

    private void playSound(Player player, String soundName) {
        if (player == null || soundName == null || soundName.isBlank()) {
            return;
        }
        try {
            player.playSound(player.getLocation(), Sound.valueOf(soundName.toUpperCase(Locale.ROOT)), 1.0F, 1.0F);
        } catch (IllegalArgumentException ignored) {
        }
    }
}
