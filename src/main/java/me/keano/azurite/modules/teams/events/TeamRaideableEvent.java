package me.keano.azurite.modules.teams.events;

import lombok.Getter;
import me.keano.azurite.modules.teams.type.PlayerTeam;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/7/2025
 * Project: Ares
 */

@Getter
public class TeamRaideableEvent extends Event {

    private static final HandlerList handlers = new HandlerList();

    private final Player player;
    private final PlayerTeam team;
    private final Player killer;
    private final PlayerTeam killerTeam;

    public TeamRaideableEvent(Player player, PlayerTeam team, Player killer, PlayerTeam killerTeam) {
        this.player = player;
        this.team = team;
        this.killer = killer;
        this.killerTeam = killerTeam;

        Bukkit.getPluginManager().callEvent(this);
    }

    @Override
    public HandlerList getHandlers() {
        return handlers;
    }

    public static HandlerList getHandlerList() {
        return handlers;
    }
}
