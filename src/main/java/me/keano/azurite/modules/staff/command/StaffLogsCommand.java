package me.keano.azurite.modules.staff.command;

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.framework.Config;
import me.keano.azurite.modules.framework.commands.Command;
import me.keano.azurite.modules.staff.StaffManager;
import me.keano.azurite.modules.staff.menu.StaffLogsMenu;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 03/11/2025
 * Project: Ares
 */

public class StaffLogsCommand extends Command {

    public StaffLogsCommand(CommandManager manager) {
        super(manager, "stafflogs");
    }

    @Override
    public List<String> aliases() {
        return Collections.emptyList();
    }

    @Override
    public List<String> usage() {
        return Arrays.asList(
                "&c/stafflogs <staff>",
                "&c/stafflogs toggle"
        );
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sendMessage(sender, Config.PLAYER_ONLY);
            return;
        }

        Player player = (Player) sender;
        if (!player.isOp()) {
            sendMessage(player, Config.INSUFFICIENT_PERM);
            return;
        }

        if (args.length == 0) {
            sendUsage(player);
            return;
        }

        StaffManager staffManager = getInstance().getStaffManager();

        if (args.length == 1 && args[0].equalsIgnoreCase("toggle")) {
            boolean enabled = staffManager.toggleStaffLogAlerts(player);
            String path = enabled ? "STAFF_LOGS_COMMAND.TOGGLE_ENABLED" : "STAFF_LOGS_COMMAND.TOGGLE_DISABLED";
            sendMessage(player, getLanguageConfig().getString(path));
            return;
        }

        String lookup = args[0];
        Player onlineTarget = Bukkit.getPlayerExact(lookup);
        UUID staffUuid;
        String staffName;

        if (onlineTarget != null) {
            staffUuid = onlineTarget.getUniqueId();
            staffName = onlineTarget.getName();
        } else {
            staffUuid = staffManager.findLoggedStaffUuid(lookup);
            if (staffUuid == null) {
                sendMessage(player, Config.PLAYER_NOT_FOUND.replace("%player%", lookup));
                return;
            }
            String storedName = staffManager.getLoggedStaffName(staffUuid);
            staffName = storedName == null ? lookup : storedName;
        }

        if (!staffManager.hasStaffLogs(staffUuid)) {
            String message = getLanguageConfig().getString("STAFF_LOGS_MENU.NO_LOGS_MESSAGE", "&cNo hay registros disponibles para %staff%.");
            sendMessage(player, message.replace("%staff%", staffName));
            return;
        }

        new StaffLogsMenu(getInstance().getMenuManager(), player, staffUuid, staffName).open();
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            return Collections.emptyList();
        }

        Player player = (Player) sender;
        if (!player.isOp()) {
            return Collections.emptyList();
        }

        if (args.length == 1) {
            String token = args[0].toLowerCase(Locale.ROOT);
            StaffManager staffManager = getInstance().getStaffManager();
            Set<String> suggestions = new LinkedHashSet<>();
            suggestions.add("toggle");
            for (String stored : staffManager.getStaffLogNames().values()) {
                if (stored != null) {
                    suggestions.add(stored);
                }
            }
            Bukkit.getOnlinePlayers().forEach(p -> suggestions.add(p.getName()));

            return suggestions.stream()
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(token))
                    .collect(Collectors.toList());
        }

        return Collections.emptyList();
    }
}
