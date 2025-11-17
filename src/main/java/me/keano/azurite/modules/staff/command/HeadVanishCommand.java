package me.keano.azurite.modules.staff.command;

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.framework.Config;
import me.keano.azurite.modules.framework.commands.Command;
import me.keano.azurite.modules.staff.StaffManager;
import me.keano.azurite.modules.staff.extra.StaffLogType;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.util.StringUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 26/9/2025
 * Project: Ares
 */

public class HeadVanishCommand extends Command {

    private static final List<String> MODE_KEYWORDS = Arrays.asList("on", "off", "enable", "disable");

    public HeadVanishCommand(CommandManager manager) {
        super(manager, "headvanish");
        this.setPermissible("azurite.head.vanish");
    }

    @Override
    public List<String> aliases() {
        return Arrays.asList("hv", "hvanished");
    }

    @Override
    public List<String> usage() {
        return Arrays.asList(
                "&c/headvanish",
                "&c/headvanish <on|off>",
                "&c/headvanish <player>",
                "&c/headvanish <on|off> <player>"
        );
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sendMessage(sender, Config.PLAYER_ONLY);
            return;
        }

        Player executor = (Player) sender;
        StaffManager manager = getInstance().getStaffManager();

        Boolean desiredState = null;
        int targetIndex = 0;

        if (args.length > 0) {
            String mode = args[0].toLowerCase(Locale.ROOT);
            if (mode.equals("on") || mode.equals("enable")) {
                desiredState = true;
                targetIndex = 1;
            } else if (mode.equals("off") || mode.equals("disable")) {
                desiredState = false;
                targetIndex = 1;
            }
        }

        if (desiredState == null && args.length > 1) {
            sendUsage(executor);
            return;
        }

        if (desiredState != null && args.length > targetIndex + 1) {
            sendUsage(executor);
            return;
        }

        Player target = executor;

        if (targetIndex < args.length) {
            String targetName = args[targetIndex];
            Player resolved = Bukkit.getPlayer(targetName);
            if (resolved == null) {
                sendMessage(executor, Config.PLAYER_NOT_FOUND.replace("%player%", targetName));
                return;
            }
            target = resolved;
        }

        boolean selfToggle = target.getUniqueId().equals(executor.getUniqueId());

        if (!selfToggle && !executor.hasPermission("azurite.staff.other")) {
            sendMessage(executor, Config.INSUFFICIENT_PERM);
            return;
        }

        boolean currentlyVanished = manager.isHeadVanished(target);

        if (desiredState == null) {
            desiredState = !currentlyVanished;
        }

        if (desiredState == currentlyVanished) {
            sendMessage(executor, "&cHead vanish is already " + (desiredState ? "enabled" : "disabled") + " for &f" + target.getName() + "&c.");
            return;
        }

        if (desiredState) {
            manager.enableHeadVanish(target);
            sendMessage(target, getLanguageConfig().getString("STAFF_MODE.ENABLED_HVANISH"));
            if (!selfToggle) {
                sendMessage(executor, getLanguageConfig().getString("STAFF_MODE.ENABLED_HVANISH_TARGET").replace("%player%", target.getName()));
            }
            recordHeadVanishLog(executor, target, StaffLogType.HEAD_VANISH_ON);
        } else {
            manager.disableHeadVanish(target);
            sendMessage(target, getLanguageConfig().getString("STAFF_MODE.DISABLED_HVANISH"));
            if (!selfToggle) {
                sendMessage(executor, getLanguageConfig().getString("STAFF_MODE.DISABLED_HVANISH_TARGET").replace("%player%", target.getName()));
            }
            recordHeadVanishLog(executor, target, StaffLogType.HEAD_VANISH_OFF);
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            return Collections.emptyList();
        }

        if (args.length == 1) {
            List<String> suggestions = new ArrayList<>(MODE_KEYWORDS);
            Bukkit.getOnlinePlayers().forEach(p -> suggestions.add(p.getName()));
            return match(suggestions, args[0]);
        }

        if (args.length == 2 && isMode(args[0])) {
            List<String> suggestions = new ArrayList<>();
            Bukkit.getOnlinePlayers().forEach(p -> suggestions.add(p.getName()));
            return match(suggestions, args[1]);
        }

        return Collections.emptyList();
    }

    private boolean isMode(String input) {
        if (input == null) {
            return false;
        }
        String lower = input.toLowerCase(Locale.ROOT);
        return lower.equals("on") || lower.equals("enable") || lower.equals("off") || lower.equals("disable");
    }

    private List<String> match(List<String> options, String token) {
        List<String> matches = new ArrayList<>();
        StringUtil.copyPartialMatches(token, options, matches);
        matches.sort(String.CASE_INSENSITIVE_ORDER);
        return matches;
    }

    private void recordHeadVanishLog(Player executor, Player target, StaffLogType type) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%target%", target.getName());
        if (!executor.getUniqueId().equals(target.getUniqueId())) {
            placeholders.put("%executor%", executor.getName());
        }
        getInstance().getStaffManager().recordStaffLog(executor, type, placeholders);
    }
}
