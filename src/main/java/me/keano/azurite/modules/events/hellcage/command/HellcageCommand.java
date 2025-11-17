package me.keano.azurite.modules.events.hellcage.command;

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.events.hellcage.HellcageManager;
import me.keano.azurite.modules.framework.Config;
import me.keano.azurite.modules.framework.commands.Command;
import me.keano.azurite.modules.framework.commands.extra.TabCompletion;
import me.keano.azurite.modules.teams.TeamManager;
import me.keano.azurite.modules.teams.type.PlayerTeam;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/8/2025
 * Project: Ares
 */

public class HellcageCommand extends Command {

    private final HellcageManager hellcageManager;

    public HellcageCommand(CommandManager manager) {
        super(manager, "hellcage");
        this.hellcageManager = manager.getInstance().getHellcageManager();
        this.completions.add(new TabCompletion(Arrays.asList("join", "leave", "list", "info", "stats", "start", "stop", "force", "setkit", "setspawn", "reload"), 0));
    }

    @Override
    public List<String> aliases() {
        return Collections.singletonList("hcage");
    }

    @Override
    public List<String> usage() {
        return getLanguageConfig().getStringList("HELLCAGE_COMMAND.USAGE_PLAYER");
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length == 0) {
            sendUsage(sender);
            return;
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "join":
                if (!(sender instanceof Player)) {
                    sendMessage(sender, Config.PLAYER_ONLY);
                    return;
                }
                hellcageManager.join((Player) sender);
                break;

            case "leave":
                if (!(sender instanceof Player)) {
                    sendMessage(sender, Config.PLAYER_ONLY);
                    return;
                }
                hellcageManager.leave((Player) sender);
                break;

            case "info":
                hellcageManager.sendInfo(sender);
                break;

            case "list":
                handleList(sender);
                break;

            case "stats":
                handleStats(sender, args);
                break;

            case "start":
                if (!sender.hasPermission("ares.hellcage.admin")) {
                    sendMessage(sender, Config.INSUFFICIENT_PERM);
                    return;
                }
                hellcageManager.startEvent(sender);
                break;

            case "stop":
                if (!sender.hasPermission("ares.hellcage.admin")) {
                    sendMessage(sender, Config.INSUFFICIENT_PERM);
                    return;
                }
                hellcageManager.stopEvent(sender);
                break;

            case "force":
                if (!sender.hasPermission("ares.hellcage.admin")) {
                    sendMessage(sender, Config.INSUFFICIENT_PERM);
                    return;
                }
                handleForce(sender, args);
                break;

            case "setkit":
                if (!(sender instanceof Player)) {
                    sendMessage(sender, Config.PLAYER_ONLY);
                    return;
                }
                if (!sender.hasPermission("ares.hellcage.admin")) {
                    sendMessage(sender, Config.INSUFFICIENT_PERM);
                    return;
                }
                hellcageManager.setKit((Player) sender);
                break;

            case "setspawn":
                if (!(sender instanceof Player)) {
                    sendMessage(sender, Config.PLAYER_ONLY);
                    return;
                }
                if (!sender.hasPermission("ares.hellcage.admin")) {
                    sendMessage(sender, Config.INSUFFICIENT_PERM);
                    return;
                }
                handleSetSpawn((Player) sender, args);
                break;

            case "reload":
                if (!sender.hasPermission("ares.hellcage.admin")) {
                    sendMessage(sender, Config.INSUFFICIENT_PERM);
                    return;
                }
                hellcageManager.reload();
                sendMessage(sender, getLanguageConfig().getString("HELLCAGE_COMMAND.RELOADED"));
                break;

            default:
                sendUsage(sender);
                break;
        }
    }

    private void handleStats(CommandSender sender, String[] args) {
        PlayerTeam targetTeam = null;
        if (args.length >= 2) {
            targetTeam = findTeam(String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
        } else if (sender instanceof Player) {
            targetTeam = getTeamManager().getByPlayer(((Player) sender).getUniqueId());
        }

        if (targetTeam == null) {
            sendMessage(sender, getLanguageConfig().getString("HELLCAGE_COMMAND.TEAM_NOT_FOUND"));
            return;
        }

        hellcageManager.sendStats(sender, targetTeam);
    }

    private void handleForce(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sendMessage(sender, getLanguageConfig().getString("HELLCAGE_COMMAND.FORCE_USAGE"));
            return;
        }
        PlayerTeam teamOne = findTeam(args[1]);
        PlayerTeam teamTwo = findTeam(args[2]);
        if (teamOne == null || teamTwo == null) {
            sendMessage(sender, getLanguageConfig().getString("HELLCAGE_COMMAND.TEAM_NOT_FOUND"));
            return;
        }
        hellcageManager.forceMatch(teamOne, teamTwo, sender);
    }

    private void handleSetSpawn(Player player, String[] args) {
        if (args.length < 2) {
            sendMessage(player, getLanguageConfig().getString("HELLCAGE_COMMAND.SPAWN_USAGE"));
            return;
        }
        Location location = player.getLocation();
        hellcageManager.setSpawn(args[1], location, player);
    }

    private void handleList(CommandSender sender) {
        if (!hellcageManager.isActive()) {
            sendMessage(sender, getLanguageConfig().getString("HELLCAGE_COMMAND.NOT_ACTIVE"));
            return;
        }

        List<String> queuedTeams = hellcageManager.getQueuedTeamNames();
        if (queuedTeams.isEmpty()) {
            sendMessage(sender, getLanguageConfig().getString("HELLCAGE_COMMAND.LIST_EMPTY"));
            return;
        }

        sendIfPresent(sender, getLanguageConfig().getString("HELLCAGE_COMMAND.LIST_HEADER"));
        String title = getLanguageConfig().getString("HELLCAGE_COMMAND.LIST_TITLE");
        if (title == null || title.isEmpty()) {
            title = "&4&lHellCage Queue &7(&c%count%&7)";
        }
        sendIfPresent(sender, title.replace("%count%", String.valueOf(queuedTeams.size())));

        String format = getLanguageConfig().getString("HELLCAGE_COMMAND.LIST_ENTRY");
        if (format == null || format.isEmpty()) {
            format = "&c%position%. &7%team%";
        }

        int position = 1;
        for (String teamName : queuedTeams) {
            sender.sendMessage(format
                    .replace("%position%", String.valueOf(position++))
                    .replace("%team%", teamName));
        }

        sendIfPresent(sender, getLanguageConfig().getString("HELLCAGE_COMMAND.LIST_FOOTER"));
    }

    private void sendIfPresent(CommandSender sender, String line) {
        if (line != null && !line.isEmpty()) {
            sender.sendMessage(line);
        }
    }

    private PlayerTeam findTeam(String name) {
        TeamManager teamManager = getTeamManager();
        PlayerTeam team = teamManager.getByPlayerOrTeam(name);
        if (team != null) return team;

        return null;
    }

    public void sendUsage(CommandSender sender) {
        boolean admin = sender.hasPermission("ares.hellcage.admin");
        List<String> lines = getLanguageConfig().getStringList(admin ? "HELLCAGE_COMMAND.USAGE_ADMIN" : "HELLCAGE_COMMAND.USAGE_PLAYER");
        for (String line : lines) {
            sender.sendMessage(line);
        }
    }

    private TeamManager getTeamManager() {
        return getInstance().getTeamManager();
    }
}
