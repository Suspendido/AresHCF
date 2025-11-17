package me.keano.azurite.modules.teams.commands.team.args;

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.framework.Config;
import me.keano.azurite.modules.framework.commands.Argument;
import me.keano.azurite.modules.timers.listeners.playertimers.HostageTimer;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Collections;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/6/2025
 * Project: Ares
 */

public class TeamHostageArg extends Argument {

    public TeamHostageArg(CommandManager manager){
        super(
                manager,
                Collections.singletonList(
                        "hostage"
                )
        );
    }

    @Override
    public String usage(){
        return null;
    }

    @Override
    public void execute(CommandSender sender, String[] args){
        if (!(sender instanceof Player)) {
            sendMessage(sender, Config.PLAYER_ONLY);
            return;
        }

        Player player = (Player) sender;
        HostageTimer timer = getInstance().getTimerManager().getHostageTimer();

        if (player.getWorld().getEnvironment() != World.Environment.NORMAL) {
            sendMessage(sender, getLanguageConfig().getString("TEAM_COMMAND.TEAM_HOSTAGE.CANNOT_HOSTAGE"));
            return;
        }

        if (timer.hasTimer(player)) {
            sendMessage(sender, getLanguageConfig().getString("TEAM_COMMAND.TEAM_HOSTAGE.ALREADY_RUNNING"));
            return;
        }

        if (!getConfig().getBoolean("COMBAT_TIMER.HOSTAGE_TELEPORT")
                && getInstance().getTimerManager().getCombatTimer().hasTimer(player)) {
            sendMessage(sender, getLanguageConfig().getString("TEAM_COMMAND.TEAM_HOSTAGE.COMBAT_TAGGED"));
            return;
        }

        timer.applyTimer(player);
        sendMessage(sender, getLanguageConfig().getString("TEAM_COMMAND.TEAM_HOSTAGE.STARTED_HOSTAGE")
                .replace("%seconds%", String.valueOf(timer.getSeconds()))
                .replace("%blocks%", String.valueOf(timer.getMaxMoveBlocks()))
                .replace("%hits%", String.valueOf(timer.getMaxHits()))
                .replace("%pots%", String.valueOf(timer.getMaxHealPotions()))
                .replace("%abilities%", String.valueOf(timer.getMaxAbilityUses()))
        );
    }


}
