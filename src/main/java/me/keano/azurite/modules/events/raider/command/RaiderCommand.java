package me.keano.azurite.modules.events.raider.command;

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.events.raider.RaiderManager;
import me.keano.azurite.modules.framework.Config;
import me.keano.azurite.modules.framework.commands.Command;
import me.keano.azurite.modules.framework.commands.extra.TabCompletion;
import me.keano.azurite.modules.teams.type.PlayerTeam;
import me.keano.azurite.utils.Formatter;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/7/2025
 * Project: Ares
 */

public class RaiderCommand extends Command {

    private static final int TOP_PER_PAGE = 10;

    public RaiderCommand(CommandManager manager){
        super(manager, "raider");
        this.completions.add(new TabCompletion(Arrays.asList("start", "stop", "end", "top", "info", "setpoints"), 0));
    }

    @Override
    public List<String> aliases() {
        return Collections.singletonList("raider");
    }

    @Override
    public List<String> usage() {
        return getLanguageConfig().getStringList("RAIDER_COMMAND.USAGE");
    }

    @Override
    public void sendUsage(CommandSender sender) {
        sendUsage(sender, isAdmin(sender));
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length == 0) {
            sendUsage(sender, isAdmin(sender));
            return;
        }

        RaiderManager raiderManager = getInstance().getRaiderManager();
        boolean isAdmin = isAdmin(sender);
        String sub = args[0].toLowerCase();

        if (!isAdmin && !sub.equals("top") && !sub.equals("info")) {
            sendUsage(sender, false);
            return;
        }

        switch (sub) {
            case "start":
            case "begin":
                if (!isAdmin) {
                    sendMessage(sender, Config.INSUFFICIENT_PERM);
                    return;
                }

                if (raiderManager.isActive()) {
                    sendMessage(sender, getLanguageConfig().getString("RAIDER_COMMAND.ALREADY_ACTIVE"));
                    return;
                }

                long duration = args.length > 1 ? Formatter.parse(args[1]) : raiderManager.getDefaultDuration();
                if (duration <= 0) {
                    sendMessage(sender, getLanguageConfig().getString("RAIDER_COMMAND.INVALID_DURATION"));
                    return;
                }

                int reward = -1;
                if (args.length > 2) {
                    try {
                        reward = Integer.parseInt(args[2]);
                    } catch (NumberFormatException ex) {
                        sendMessage(sender, getLanguageConfig().getString("RAIDER_COMMAND.INVALID_POINTS"));
                        return;
                    }
                }

                raiderManager.startRaider(duration, reward);
                sendMessage(sender, getLanguageConfig().getString("RAIDER_COMMAND.START"));
                break;

            case "stop":
            case "end":
                if (!isAdmin) {
                    sendMessage(sender, Config.INSUFFICIENT_PERM);
                    return;
                }

                if (!raiderManager.isActive()) {
                    sendMessage(sender, getLanguageConfig().getString("RAIDER_COMMAND.NOT_ACTIVE"));
                    return;
                }

                raiderManager.endRaider();
                sendMessage(sender, getLanguageConfig().getString("RAIDER_COMMAND.STOP"));
                break;

            case "top":
                handleTop(sender, raiderManager, args);
                break;

            case "info":
                handleInfo(sender, raiderManager);
                break;

            case "setpoints":
                handleSetPoints(sender, args);
                break;

            default:
                sendUsage(sender, isAdmin);
                break;
        }
    }

    private void handleTop(CommandSender sender, RaiderManager manager, String[] args) {
        int page = 1;
        if (args.length > 1) {
            try {
                page = Math.max(1, Integer.parseInt(args[1]));
            } catch (NumberFormatException ignored) {
                sendMessage(sender, getLanguageConfig().getString("RAIDER_COMMAND.INVALID_NUMBER"));
                return;
            }
        }

        List<PlayerTeam> data = manager.getTopTeams(Integer.MAX_VALUE);
        if (data.isEmpty()) {
            sendMessage(sender, getLanguageConfig().getString("RAIDER_COMMAND.TOP_EMPTY"));
            return;
        }

        int totalPages = (int) Math.ceil(data.size() / (double) TOP_PER_PAGE);
        if (page > totalPages) page = totalPages;

        int startIndex = (page - 1) * TOP_PER_PAGE;
        int endIndex = Math.min(startIndex + TOP_PER_PAGE, data.size());

        sendMessage(sender, getLanguageConfig().getString("RAIDER_COMMAND.TOP_HEADER")
                .replace("%page%", String.valueOf(page))
                .replace("%pages%", String.valueOf(totalPages)));

        for (int i = startIndex; i < endIndex; i++) {
            PlayerTeam team = data.get(i);
            sendMessage(sender, getLanguageConfig().getString("RAIDER_COMMAND.TOP_LINE")
                    .replace("%pos%", String.valueOf(i + 1))
                    .replace("%team%", team.getName())
                    .replace("%points%", String.valueOf(team.getRaiderPoints())));
        }
    }

    private void handleInfo(CommandSender sender, RaiderManager manager) {
        PlayerTeam team = null;
        if (sender instanceof Player) {
            team = getInstance().getTeamManager().getByPlayer(((Player) sender).getUniqueId());
        }

        List<String> lines = manager.isActive()
                ? getLanguageConfig().getStringList("RAIDER_COMMAND.INFO_ACTIVE")
                : getLanguageConfig().getStringList("RAIDER_COMMAND.INFO_INACTIVE");

        if (lines.isEmpty()) {
            return;
        }

        for (String line : lines) {
            sender.sendMessage(line
                    .replace("%status%", manager.isActive() ? Config.COLOR_PRIMARY + "Active" : Config.COLOR_ERROR + "Inactive")
                    .replace("%rem%", manager.getRemainingString())
                    .replace("%points_per_raid%", String.valueOf(manager.getPointsPerRaid()))
                    .replace("%team_points%", String.valueOf(manager.getTeamPoints(team))));
        }
    }

    private void handleSetPoints(CommandSender sender, String[] args) {
        if (!isAdmin(sender)) {
            sendMessage(sender, Config.INSUFFICIENT_PERM);
            return;
        }

        if (args.length < 3) {
            sendMessage(sender, getLanguageConfig().getString("RAIDER_COMMAND.SETPOINTS_USAGE"));
            return;
        }

        String teamName = args[1];
        PlayerTeam target = null;
        if (teamName != null) {
            teamName = teamName.replace('_', ' ');
            if (getInstance().getTeamManager().getTeam(teamName) instanceof PlayerTeam) {
                target = (PlayerTeam) getInstance().getTeamManager().getTeam(teamName);
            }
        }

        if (target == null) {
            sendMessage(sender, getLanguageConfig().getString("RAIDER_COMMAND.TEAM_NOT_FOUND"));
            return;
        }

        int points;
        try {
            points = Integer.parseInt(args[2]);
        } catch (NumberFormatException ex) {
            sendMessage(sender, getLanguageConfig().getString("RAIDER_COMMAND.INVALID_POINTS"));
            return;
        }

        points = Math.max(0, points);
        target.setRaiderPoints(points);
        target.save();

        sendMessage(sender, getLanguageConfig().getString("RAIDER_COMMAND.SETPOINTS_SUCCESS")
                .replace("%team%", target.getName())
                .replace("%points%", String.valueOf(points)));
    }

    private void sendUsage(CommandSender sender, boolean admin) {
        List<String> lines = getLanguageConfig().getStringList(admin ? "RAIDER_COMMAND.USAGE_ADMIN" : "RAIDER_COMMAND.USAGE_PLAYER");
        if (lines == null || lines.isEmpty()) {
            lines = getLanguageConfig().getStringList("RAIDER_COMMAND.USAGE");
        }
        if (lines == null || lines.isEmpty()) {
            if (admin) {
                lines = Arrays.asList(
                        "&9&m----------------------",
                        "<p>&lRaider Event",
                        "",
                        "&c/raider start <time> [points]",
                        "&c/raider stop",
                        "&c/raider top [page]",
                        "&c/raider info",
                        "&9&m----------------------"
                );
            } else {
                lines = Arrays.asList(
                        "&9&m----------------------",
                        "<p>&lRaider Event",
                        "",
                        "&c/raider top [page]",
                        "&c/raider info",
                        "&9&m----------------------"
                );
            }
        }

        for (String line : lines) {
            sender.sendMessage(line);
        }
    }

    private boolean isAdmin(CommandSender sender) {
        return !(sender instanceof Player) || sender.hasPermission("ares.raider.admin");
    }
}
