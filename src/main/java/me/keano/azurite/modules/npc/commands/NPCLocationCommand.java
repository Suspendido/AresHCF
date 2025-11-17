package me.keano.azurite.modules.npc.commands;

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.framework.commands.Command;
import me.keano.azurite.modules.npc.NPCLeaderboardManager;
import me.keano.azurite.utils.CC;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;

/**
 * This Project is property of Codenix © 2025
 * Redistribution of this Project is not allowed
 *
 * @author ricodevvv
 * Created: 09/11/2025
 * Project: Ares
 */
public class NPCLocationCommand extends Command {

    public NPCLocationCommand(CommandManager manager) {
        super(manager, "npclocation");
        this.setPermissible("azurite.admin");
    }

    @Override
    public List<String> aliases() {
        return Arrays.asList("npcloc");
    }

    @Override
    public List<String> usage() {
        return Arrays.asList("/npcloc <top>");
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("&cYou must be a player to use this command.");
            return;
        }

        Player player = (Player) sender;

        if (!player.hasPermission("azurite.admin")) {
            player.sendMessage(CC.t("&cYou do not have permission to use this command."));
            return;
        }

        if (args.length == 0) {
            player.sendMessage(CC.t("&cUsage: /npcloc <top>"));
            return;
        }

        int top;
        try {
            top = Integer.parseInt(args[0]);
        } catch (NumberFormatException e) {
            player.sendMessage(CC.t("&cUsage: /npcloc 1 | 2 | 3"));
            return;
        }

        if (top < 1 || top > 3) {
            player.sendMessage(CC.t("&cUsage: /npcloc 1 | 2 | 3"));
            return;
        }
        NPCLeaderboardManager npcLeaderboardManager = getInstance().getNpcLeaderboardManager();
        npcLeaderboardManager.getLocations().put(top, player.getLocation());
        npcLeaderboardManager.saveLocations();
        player.sendMessage(CC.t("&aLocation for top " + top + " has been set."));
    }
}
