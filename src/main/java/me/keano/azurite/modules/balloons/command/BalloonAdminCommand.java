package me.keano.azurite.modules.balloons.command;

import me.keano.azurite.modules.balloons.BalloonManager;
import me.keano.azurite.modules.framework.commands.Command;
import me.keano.azurite.modules.commands.CommandManager;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 27/9/2025
 * Project: Ares
 */

public class BalloonAdminCommand extends Command {

    private final BalloonManager balloonManager;

    public BalloonAdminCommand(CommandManager manager, BalloonManager balloonManager) {
        super(manager, "balloonadmin");
        this.balloonManager = balloonManager;
        setPermissible("azurite.balloon.admin");
    }

    @Override
    public List<String> aliases() {
        return Arrays.asList("ballonadmin", "balloonsadmin", "badm");
    }

    @Override
    public List<String> usage() {
        return Collections.singletonList("&e/balloonadmin &7- Opens the balloon admin menu");
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sendUsage(sender);
            return;
        }

        Player player = (Player) sender;
        if (getInstance().getTimerManager().getCombatTimer().hasTimer(player)) {
            sendMessage(player, getLanguageConfig().getString("COMBAT_TIMER.BLOCKED_COMMAND"));
            return;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            balloonManager.reload();
            sendMessage(player, "&aBalloons reloaded.");
            return;
        }

        balloonManager.openAdminMenu(player);
    }
}
