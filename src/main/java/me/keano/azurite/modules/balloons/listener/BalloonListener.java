package me.keano.azurite.modules.balloons.listener;

import me.keano.azurite.modules.balloons.Balloon;
import me.keano.azurite.modules.balloons.BalloonManager;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 27/9/2025
 * Project: Ares
 */

public class BalloonListener implements Listener {

    private final BalloonManager manager;

    public BalloonListener(BalloonManager manager) {
        this.manager = manager;
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        switch (event.getAction()) {
            case RIGHT_CLICK_AIR:
            case RIGHT_CLICK_BLOCK:
                break;
            default:
                return;
        }

        ItemStack item = event.getItem();
        if (item == null || item.getType() == Material.AIR) return;

        Balloon balloon = manager.getBalloonFromItem(item);
        if (balloon == null) return;

        event.setCancelled(true);
        manager.toggleBalloon(event.getPlayer(), balloon);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.NORMAL)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        InventoryView view = event.getView();
        Inventory top = view.getTopInventory();
        if (top == null || top.getType() != InventoryType.ENDER_CHEST) return;

        Player player = (Player) event.getWhoClicked();
        ItemStack current = event.getCurrentItem();
        ItemStack cursor = event.getCursor();

        if (current != null && current.getType() != Material.AIR && manager.getBalloonFromItem(current) != null) {
            event.setCancelled(true);
            manager.handleBlockedStorage(player);
            return;
        }

        if (cursor != null && cursor.getType() != Material.AIR && manager.getBalloonFromItem(cursor) != null) {
            event.setCancelled(true);
            manager.handleBlockedStorage(player);
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.NORMAL)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        InventoryView view = event.getView();
        Inventory top = view.getTopInventory();
        if (top == null || top.getType() != InventoryType.ENDER_CHEST) return;

        ItemStack cursor = event.getOldCursor();
        if (cursor == null || cursor.getType() == Material.AIR) return;
        if (manager.getBalloonFromItem(cursor) == null) return;

        event.setCancelled(true);
        manager.handleBlockedStorage((Player) event.getWhoClicked());
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onDrop(PlayerDropItemEvent event) {
        ItemStack stack = event.getItemDrop().getItemStack();
        Balloon balloon = manager.getBalloonFromItem(stack);
        if (balloon == null) return;
        manager.handleBalloonDrop(event.getPlayer(), balloon);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        manager.handleBalloonDeath(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        manager.handleBalloonQuit(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        manager.handleJoin(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onChat(AsyncPlayerChatEvent event) {
        if (!manager.hasPendingInput(event.getPlayer().getUniqueId())) return;
        event.setCancelled(true);
        manager.handleChatInput(event.getPlayer(), event.getMessage());
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onTeleport(PlayerTeleportEvent event) {
        TeleportCause cause = event.getCause();
        if (cause == TeleportCause.SPECTATE || cause == TeleportCause.UNKNOWN) return;
        manager.handleTeleport(event.getPlayer());
    }
}
