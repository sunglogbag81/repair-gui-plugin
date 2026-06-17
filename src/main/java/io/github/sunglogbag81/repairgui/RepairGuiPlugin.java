package io.github.sunglogbag81.repairgui;

import io.github.sunglogbag81.repairgui.command.RepairCommand;
import io.github.sunglogbag81.repairgui.config.RepairConfig;
import io.github.sunglogbag81.repairgui.gui.RepairMenuHolder;
import io.github.sunglogbag81.repairgui.listener.CitizensRepairListener;
import io.github.sunglogbag81.repairgui.listener.RepairGuiListener;
import io.github.sunglogbag81.repairgui.model.RepairTicketDefinition;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Map;

public final class RepairGuiPlugin extends JavaPlugin {
    private RepairConfig repairConfig;
    private NamespacedKey ticketKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        ticketKey = new NamespacedKey(this, "repair-ticket-key");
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

    public ItemStack createTicketItem(RepairTicketDefinition definition) {
        ItemStack itemStack = new ItemStack(definition.material());
        ItemMeta meta = itemStack.getItemMeta();
        if (meta == null) {
            return itemStack;
        }
        meta.setDisplayName(definition.displayName());
        meta.setLore(definition.lore());
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        meta.getPersistentDataContainer().set(ticketKey, PersistentDataType.STRING, definition.key());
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
        setIfValid(inventory, repairConfig.getPreviewSlot(), guide(Material.ANVIL, "&b수리 정보", List.of("&7장비와 수리권을 넣어주세요.")));
        setIfValid(inventory, repairConfig.getApplySlot(), guide(Material.EMERALD, "&a수리 실행", List.of("&7클릭하면 수리를 진행합니다.")));
        return inventory;
    }

    public void openMenu(Player player) {
        player.openInventory(createMenu());
        repairConfig.sendMessage(player, "opened");
    }

    public void attemptRepair(Player player, Inventory inventory) {
        if (!repairConfig.isSlotInBounds(repairConfig.getItemSlot()) || !repairConfig.isSlotInBounds(repairConfig.getTicketSlot())) {
            return;
        }
        ItemStack item = inventory.getItem(repairConfig.getItemSlot());
        ItemStack ticket = inventory.getItem(repairConfig.getTicketSlot());
        if (item == null || item.getType().isAir()) {
            repairConfig.sendMessage(player, "invalid-item");
            return;
        }
        if (!(item.getItemMeta() instanceof Damageable damageable)) {
            repairConfig.sendMessage(player, "item-not-damageable");
            return;
        }
        int maxDurability = item.getType().getMaxDurability();
        if (maxDurability <= 0) {
            repairConfig.sendMessage(player, "item-not-damageable");
            return;
        }
        int currentDamage = damageable.getDamage();
        if (repairConfig.isOnlyDamagedItems() && currentDamage <= 0) {
            repairConfig.sendMessage(player, "item-not-damaged");
            return;
        }
        String ticketId = getTicketKey(ticket);
        RepairTicketDefinition definition = repairConfig.getTicket(ticketId);
        if (definition == null || !definition.enabled()) {
            repairConfig.sendMessage(player, "invalid-ticket");
            return;
        }

        int repairAmount = (int) Math.ceil(maxDurability * (definition.repairPercent() / 100.0D));
        if (definition.repairPercent() >= 100.0D) {
            repairAmount = currentDamage;
        }
        int newDamage = Math.max(0, currentDamage - repairAmount);
        damageable.setDamage(newDamage);
        item.setItemMeta((ItemMeta) damageable);
        inventory.setItem(repairConfig.getItemSlot(), item);
        inventory.setItem(repairConfig.getPreviewSlot(), guide(Material.NETHER_STAR, "&a수리 완료", List.of(
                "&7수리권: " + definition.displayName(),
                "&7복구량: &f" + (currentDamage - newDamage),
                "&7남은 손상도: &f" + newDamage
        )));
        consumeOne(inventory, repairConfig.getTicketSlot());
        repairConfig.sendMessage(player, "success", Map.of(
                "%ticket%", definition.displayName(),
                "%repaired%", String.valueOf(currentDamage - newDamage)
        ));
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
        meta.setDisplayName(io.github.sunglogbag81.repairgui.util.ColorUtil.colorize(name));
        meta.setLore(io.github.sunglogbag81.repairgui.util.ColorUtil.colorize(lore));
        itemStack.setItemMeta(meta);
        return itemStack;
    }
}
