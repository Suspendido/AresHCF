package me.keano.azurite.modules.teams.commands.systeam.args;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 9/10/2025
 * Project: Ares
 */

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.framework.Config;
import me.keano.azurite.modules.framework.commands.Argument;
import me.keano.azurite.modules.teams.Team;
import me.keano.azurite.modules.teams.TeamManager;
import me.keano.azurite.modules.teams.claims.Claim;
import me.keano.azurite.modules.teams.type.RoadTeam;
import me.keano.azurite.modules.teams.type.SafezoneTeam;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;

/**
 * This code was made by jsexp, in case of any unauthorized
 * use, at least please leave credits.
 * Find more about me @ my <a href="https://github.com/hardcorefactions">GitHub</a> :D
 * Â© 2025 - jsexp
 */

public class SysTeamSetupArg extends Argument {
    public SysTeamSetupArg(CommandManager manager) {
        super(manager, java.util.Collections.singletonList("setup"));
    }

    @Override
    public String usage() {
        return "&cUsage: /systeam setup <spawnRadius> <roadWidth>";
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        TeamManager teamManager = getInstance().getTeamManager();

        if (args.length < 2) {
            sendUsage(sender);
            return;
        }

        if (!teamManager.getTeams().isEmpty()) {
            sendMessage(sender, "&cThere are teams created, therefore, you can't use this command.");
            return;
        }

        Integer spawnRadius = getInt(args[0]);
        Integer roadWidth = getInt(args[1]);

        if (spawnRadius == null) {
            sendMessage(sender, Config.NOT_VALID_NUMBER
                    .replace("%number%", args[0])
            );
            return;
        }

        if (roadWidth == null) {
            sendMessage(sender, Config.NOT_VALID_NUMBER
                    .replace("%number%", args[1])
            );
            return;
        }

        if (spawnRadius <= 0) {
            sendMessage(sender, "&cSpawn radius must be greater than 0.");
            return;
        }

        if (roadWidth <= 0) {
            sendMessage(sender, "&cRoad width must be greater than 0.");
            return;
        }

        World world;
        if (sender instanceof Player) {
            world = ((Player) sender).getWorld();
        } else {
            // Optional third argument to specify world from console
            if (args.length >= 3) {
                world = Bukkit.getWorld(args[2]);
            } else {
                world = Bukkit.getWorld("world");
            }
        }
        if (world == null) {
            sendMessage(sender, "&cWorld not found! Specify a valid world.");
            return;
        }

        Map<BlockFace, Team> roadTeamMap = new HashMap<>();

        // Create spawn team (safezone)
        Team spawnTeam = new SafezoneTeam(teamManager, "Spawn");
        spawnTeam.save();

        // Create road teams for each cardinal direction
        Team southTeam = new RoadTeam(teamManager, "South");
        southTeam.save();
        roadTeamMap.put(BlockFace.SOUTH, southTeam);

        Team northTeam = new RoadTeam(teamManager, "North");
        northTeam.save();
        roadTeamMap.put(BlockFace.NORTH, northTeam);

        Team westTeam = new RoadTeam(teamManager, "West");
        westTeam.save();
        roadTeamMap.put(BlockFace.WEST, westTeam);

        Team eastTeam = new RoadTeam(teamManager, "East");
        eastTeam.save();
        roadTeamMap.put(BlockFace.EAST, eastTeam);

        Claim spawnClaim = new Claim(spawnTeam.getUniqueID(),
                new Location(world, -spawnRadius, 0, -spawnRadius),
                new Location(world, spawnRadius, 0, spawnRadius));
        getInstance().getTeamManager().getClaimManager().saveClaim(spawnClaim);
        spawnTeam.getClaims().add(spawnClaim);
        spawnTeam.save();

        if (sender instanceof Player) sendMessage(sender, Config.COLOR_PRIMARY + "[Setup] " + Config.COLOR_SECONDARY + "Spawn claimed " + spawnTeam.getDisplayName((Player) sender) + "&f.");

        for (Map.Entry<BlockFace, Team> entry : roadTeamMap.entrySet()) {
            BlockFace direction = entry.getKey();
            Team roadTeam = entry.getValue();
            int borderAmount = getConfig().contains("BORDERS." + world.getName())
                    ? getConfig().getInt("BORDERS." + world.getName())
                    : 2000;

            Location corner1, corner2;

            int offsetRadius = spawnRadius + 1; // add a block to avoid overlap with spawn claim
            switch (direction) {
                case NORTH:
                    corner1 = new Location(world, -roadWidth, 0, -offsetRadius - borderAmount);
                    corner2 = new Location(world, roadWidth, 0, -offsetRadius);
                    break;

                case SOUTH:
                    corner1 = new Location(world, -roadWidth, 0, offsetRadius);
                    corner2 = new Location(world, roadWidth, 0, offsetRadius + borderAmount);
                    break;

                case WEST:
                    corner1 = new Location(world, -offsetRadius - borderAmount, 0, -roadWidth);
                    corner2 = new Location(world, -offsetRadius, 0, roadWidth);
                    break;

                case EAST:
                    corner1 = new Location(world, offsetRadius, 0, -roadWidth);
                    corner2 = new Location(world, offsetRadius + borderAmount, 0, roadWidth);
                    break;

                default:
                    continue;
            }

            Claim roadClaim = new Claim(roadTeam.getUniqueID(), corner1, corner2);
            getInstance().getTeamManager().getClaimManager().saveClaim(roadClaim);
            roadTeam.getClaims().add(roadClaim);
            roadTeam.save();
            if (sender instanceof Player) sendMessage(sender, Config.COLOR_PRIMARY + "[Setup] " + Config.COLOR_SECONDARY + "setup claimed " + roadTeam.getDisplayName((Player) sender) + "&f.");
        }

        sendMessage(sender, "&aSuccessfully automatically claimed Spawn (radius: " + spawnRadius + ") and all Roads (width: " + roadWidth + ")!");
    }
}
