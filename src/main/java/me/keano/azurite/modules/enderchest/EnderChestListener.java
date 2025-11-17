package me.keano.azurite.modules.enderchest;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

public class EnderChestListener implements Listener {

    private final EnderChestManager manager;

    public EnderChestListener(EnderChestManager manager) {
        this.manager = manager;
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getInventory() == null || !(e.getInventory().getHolder() instanceof EnderChestHolder)) return;
        EnderChestHolder holder = (EnderChestHolder) e.getInventory().getHolder();
        // Save only if it was not viewOnly
        if (!holder.isViewOnly()) {
            manager.saveFromInventory(holder, e.getInventory());
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (e.getInventory() == null || !(e.getInventory().getHolder() instanceof EnderChestHolder)) return;
        EnderChestHolder holder = (EnderChestHolder) e.getInventory().getHolder();
        if (holder.isViewOnly()) {
            e.setCancelled(true);
            return;
        }
        if (e.getRawSlot() < e.getInventory().getSize() && e.getRawSlot() >= holder.getEditableSlots()) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory() == null || !(e.getInventory().getHolder() instanceof EnderChestHolder)) return;
        EnderChestHolder holder = (EnderChestHolder) e.getInventory().getHolder();
        if (holder.isViewOnly()) {
            e.setCancelled(true);
            return;
        }
        int limit = holder.getEditableSlots();
        if (limit <= 0) {
            e.setCancelled(true);
            return;
        }
        for (int slot : e.getRawSlots()) {
            if (slot < e.getInventory().getSize() && slot >= limit) {
                e.setCancelled(true);
                return;
            }
        }
    }
}
