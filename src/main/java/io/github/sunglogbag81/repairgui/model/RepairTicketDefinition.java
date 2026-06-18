package io.github.sunglogbag81.repairgui.model;

import org.bukkit.Material;

import java.util.List;

public record RepairTicketDefinition(String key,
                                     boolean enabled,
                                     Material material,
                                     String displayName,
                                     List<String> lore,
                                     double repairPercent,
                                     Integer customModelData,
                                     boolean glowing) {
}
