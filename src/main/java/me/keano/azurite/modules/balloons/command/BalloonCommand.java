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

public class BalloonCommand extends Command {

    private final BalloonManager balloonManager;

    public BalloonCommand(CommandManager manager, BalloonManager balloonManager) {
        super(manager, "ballon");
        this.balloonManager = balloonManager;
    }

    @Override
    public List<String> aliases() {
        return Arrays.asList("balloon", "balloons");
    }

    @Override
    public List<String> usage() {
        return Collections.singletonList("&e/ballon &7- Opens the balloon storage interface");
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sendUsage(sender);
            return;
        }

        Player player = (Player) sender;
        balloonManager.openPlayerMenu(player);
    }
}

