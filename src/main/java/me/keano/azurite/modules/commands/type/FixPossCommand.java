package me.keano.azurite.modules.commands.type;

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.framework.Config;
import me.keano.azurite.modules.framework.commands.Command;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Collections;
import java.util.List;

public class FixPossCommand extends Command {

    public FixPossCommand(CommandManager manager) {
        super(manager, "fixposs");
    }

    @Override
    public List<String> aliases() {
        return Collections.emptyList();
    }

    @Override
    public List<String> usage() {
        return Collections.singletonList("&cUsage: /fixposs");
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sendMessage(sender, Config.PLAYER_ONLY);
            return;
        }

        Player player = (Player) sender;
        Location centered = player.getLocation().clone();
        centered.setX(centered.getBlockX() + 0.5D);
        centered.setZ(centered.getBlockZ() + 0.5D);
        centered.setYaw(0.0F);
        centered.setPitch(0.0F);

        player.teleport(centered);
        sendMessage(player, "&aPosicion ajustada.");
    }
}
