package me.keano.azurite.modules.afkpool.listener;

import me.keano.azurite.modules.afkpool.AfkPoolManager;
import me.keano.azurite.modules.framework.Module;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class AfkPoolListener extends Module<AfkPoolManager> {

    public AfkPoolListener(AfkPoolManager manager) {
        super(manager);
        Bukkit.getPluginManager().registerEvents(this, manager.getInstance());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        getManager().removePlayerHologram(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onKick(PlayerKickEvent event) {
        getManager().removePlayerHologram(event.getPlayer().getUniqueId());
    }
}
