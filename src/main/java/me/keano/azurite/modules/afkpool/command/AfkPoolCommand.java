package me.keano.azurite.modules.afkpool.command;

import me.keano.azurite.modules.afkpool.AfkPoolManager;
import me.keano.azurite.modules.afkpool.AfkPoolSelection;
import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.framework.Config;
import me.keano.azurite.modules.framework.commands.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/10/2025
 * Project: Ares
 */

public class AfkPoolCommand extends Command {

    private final AfkPoolManager afkPoolManager;

    public AfkPoolCommand(CommandManager manager) {
        super(manager, "afkpool");
        this.setPermissible("azurite.afkpool");
        this.afkPoolManager = manager.getInstance().getAfkPoolManager();
    }

    @Override
    public List<String> aliases() {
        return Collections.singletonList("afkpool");
    }

    @Override
    public List<String> usage() {
        return getLanguageConfig().getStringList("AFK_POOL_COMMAND.USAGE");
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sendMessage(sender, Config.PLAYER_ONLY);
            return;
        }

        Player player = (Player) sender;
        if (!player.hasPermission("azurite.afkpool")) {
            sendMessage(player, Config.INSUFFICIENT_PERM);
            return;
        }

        if (args.length == 0) {
            sendUsage(player);
            return;
        }

        String sub = args[0].toLowerCase(Locale.ENGLISH);
        switch (sub) {
            case "setpos1":
                handleSetPos(player, 1);
                break;
            case "setpos2":
                handleSetPos(player, 2);
                break;
            case "save":
                handleSave(player);
                break;
            case "timer":
                handleTimer(player, args);
                break;
            case "reload":
                afkPoolManager.reload();
                sendMessage(player, getLanguageConfig().getString("AFK_POOL_COMMAND.RELOADED"));
                break;
            case "prizes":
                handlePrizes(player);
                break;
            case "holo":
                handleHolo(player);
                break;
            default:
                sendUsage(player);
                break;
        }
    }

    private void handleSetPos(Player player, int index) {
        AfkPoolSelection selection = afkPoolManager.getSelection(player.getUniqueId());
        if (index == 1) {
            selection.setPos1(player.getLocation());
        } else {
            selection.setPos2(player.getLocation());
        }
        String path = index == 1 ? "AFK_POOL_COMMAND.POS1_SET" : "AFK_POOL_COMMAND.POS2_SET";
        sendMessage(player, getLanguageConfig().getString(path)
                .replace("%x%", String.valueOf(player.getLocation().getBlockX()))
                .replace("%y%", String.valueOf(player.getLocation().getBlockY()))
                .replace("%z%", String.valueOf(player.getLocation().getBlockZ()))
        );
    }

    private void handleSave(Player player) {
        AfkPoolSelection selection = afkPoolManager.getSelection(player.getUniqueId());
        if (selection == null || !selection.isComplete()) {
            sendMessage(player, getLanguageConfig().getString("AFK_POOL_COMMAND.SELECTION_INCOMPLETE"));
            return;
        }
        afkPoolManager.saveRegion(selection.getPos1(), selection.getPos2());
        sendMessage(player, getLanguageConfig().getString("AFK_POOL_COMMAND.REGION_SAVED"));
    }

    private void handleTimer(Player player, String[] args) {
        if (args.length < 2) {
            sendMessage(player, getLanguageConfig().getString("AFK_POOL_COMMAND.TIMER_USAGE"));
            return;
        }
        long seconds;
        try {
            seconds = Long.parseLong(args[1]);
        } catch (NumberFormatException ex) {
            sendMessage(player, Config.NOT_VALID_NUMBER.replace("%number%", args[1]));
            return;
        }
        if (seconds <= 0) {
            sendMessage(player, Config.NOT_VALID_NUMBER.replace("%number%", args[1]));
            return;
        }
        afkPoolManager.setRewardIntervalSeconds(seconds);
        sendMessage(player, getLanguageConfig().getString("AFK_POOL_COMMAND.TIMER_SET")
                .replace("%seconds%", String.valueOf(seconds)));
    }

    private void handlePrizes(Player player) {
        String opening = getLanguageConfig().getString("AFK_POOL_COMMAND.PRIZES_OPENING");
        if (opening != null && !opening.isEmpty()) {
            sendMessage(player, opening);
        }
        afkPoolManager.openPrizesMenu(player);
    }

    private void handleHolo(Player player) {
        AfkPoolManager.HoloToggleResult result = afkPoolManager.toggleHologram(player);
        String path;
        switch (result) {
            case ENABLED:
                path = "AFK_POOL_COMMAND.HOLO_ENABLED";
                break;
            case DISABLED:
                path = "AFK_POOL_COMMAND.HOLO_DISABLED";
                break;
            default:
                path = "AFK_POOL_COMMAND.HOLO_UNAVAILABLE";
                break;
        }
        String message = getLanguageConfig().getString(path);
        if (message != null && !message.isEmpty()) {
            sendMessage(player, message);
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            return Collections.emptyList();
        }
        Player player = (Player) sender;
        if (!player.hasPermission("azurite.afkpool")) {
            return Collections.emptyList();
        }

        if (args.length == 1) {
            return Arrays.asList("setpos1", "setpos2", "save", "timer", "prizes", "holo", "reload")
                    .stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase(Locale.ENGLISH)))
                    .collect(Collectors.toList());
        }

        return Collections.emptyList();
    }
}
