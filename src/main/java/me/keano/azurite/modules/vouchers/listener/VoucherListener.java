package me.keano.azurite.modules.vouchers.listener;

import me.keano.azurite.modules.framework.Module;
import me.keano.azurite.modules.vouchers.VoucherManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/8/2025
 * Project: Ares
 */

public class VoucherListener extends Module<VoucherManager> {

    private final VoucherManager manager;

    public VoucherListener(VoucherManager manager) {
        super(manager);
        this.manager = manager;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        switch (event.getAction()) {
            case RIGHT_CLICK_AIR:
            case RIGHT_CLICK_BLOCK:
                break;
            default:
                return;
        }

        ItemStack item = event.getItem();
        if (item == null) {
            return;
        }

        if (!manager.isVoucher(item)) {
            return;
        }

        event.setCancelled(true);
        manager.redeem(event.getPlayer(), item);
    }
}
