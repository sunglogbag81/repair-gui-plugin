package io.github.sunglogbag81.repairgui.listener;

import io.github.sunglogbag81.repairgui.RepairGuiPlugin;
import io.github.sunglogbag81.repairgui.config.RepairConfig;
import net.citizensnpcs.api.event.NPCRightClickEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

public final class CitizensRepairListener implements Listener {
    private final RepairGuiPlugin plugin;
    private final RepairConfig config;

    public CitizensRepairListener(RepairGuiPlugin plugin, RepairConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    @EventHandler(ignoreCancelled = true)
    public void onNpcRightClick(NPCRightClickEvent event) {
        if (!config.isCitizensEnabled()) {
            return;
        }
        if (!config.getCitizensNpcIds().contains(event.getNPC().getId())) {
            return;
        }
        Player player = event.getClicker();
        if (config.isCitizensRequirePermission() && config.isRequirePermission() && !player.hasPermission("repairgui.use")) {
            config.sendMessage(player, "no-permission");
            return;
        }
        plugin.openMenu(player);
    }
}
