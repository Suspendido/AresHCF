package me.keano.azurite.modules.enderchest;

import lombok.Getter;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.UUID;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 9/7/2025
 * Project: Ares
 */

@Getter
public class EnderChestHolder implements InventoryHolder {
    private final UUID owner;
    private final boolean viewOnly;
    private final int editableSlots;

    public EnderChestHolder(UUID owner, boolean viewOnly) {
        this(owner, viewOnly, viewOnly ? 0 : 54);
    }

    public EnderChestHolder(UUID owner, boolean viewOnly, int editableSlots) {
        this.owner = owner;
        this.viewOnly = viewOnly;
        this.editableSlots = Math.max(0, Math.min(54, editableSlots));
    }

    @Override
    public Inventory getInventory() {
        return null;
    }
}
