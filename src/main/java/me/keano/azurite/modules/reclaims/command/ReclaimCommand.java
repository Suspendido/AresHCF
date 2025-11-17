package me.keano.azurite.modules.reclaims.command;

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.framework.Config;
import me.keano.azurite.modules.framework.commands.Command;
import me.keano.azurite.modules.reclaims.Reclaim;
import me.keano.azurite.modules.users.User;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collections;
import java.util.List;

/**
 * Copyright (c) 2023. Keano
 * Use or redistribution of source or file is
 * only permitted if given explicit permission.
 */
public class ReclaimCommand extends Command {

    public ReclaimCommand(CommandManager manager) {
        super(
                manager,
                "reclaim"
        );
    }

    @Override
    public List<String> aliases() {
        return Collections.singletonList("claim");
    }

    @Override
    public List<String> usage() {
        return null;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sendMessage(sender, Config.PLAYER_ONLY);
            return;
        }

        Player player = (Player) sender;
        Reclaim reclaim = getInstance().getReclaimManager().getReclaim(player);
        User user = getInstance().getUserManager().getByUUID(player.getUniqueId());

        if (reclaim == null) {
            sendMessage(sender, getLanguageConfig().getString("RECLAIM_COMMAND.NO_RECLAIM"));
            return;
        }

        if (user.isReclaimed()) {
            sendMessage(sender, getLanguageConfig().getString("RECLAIM_COMMAND.ALREADY_RECLAIMED"));
            return;
        }

        if (reclaim.getItems() != null && !reclaim.getItems().isEmpty()) {
            for (ItemStack item : reclaim.getItems()) {
                if (item == null || item.getType() == Material.AIR) continue;
                java.util.Map<Integer, ItemStack> left = player.getInventory().addItem(item.clone());
                if (!left.isEmpty()) {
                    left.values().forEach(i -> player.getWorld().dropItemNaturally(player.getLocation(), i));
                }
            }
            player.updateInventory();
        } else if (reclaim.getCommands() != null) {
            for (String command : reclaim.getCommands()) {
                Bukkit.getServer().dispatchCommand(Bukkit.getConsoleSender(), command
                        .replace("%player%", player.getName())
                );
            }
        }

        user.setReclaimed(true);
        user.save();

        // Optional global broadcast using default message template
        if (me.keano.azurite.modules.framework.Config.RECLAIM_BROADCAST_ON_USE) {
            String template = getLanguageConfig().getString("RECLAIM_COMMAND.BROADCAST");
            if (template != null && !template.isEmpty()) {
                String msg = template
                        .replace("%player%", player.getName())
                        .replace("%rank-prefix%", me.keano.azurite.utils.CC.t(getInstance().getRankHook().getRankPrefix(player)))
                        .replace("%rank-color%", me.keano.azurite.utils.CC.t(getInstance().getRankHook().getRankColor(player)))
                        .replace("%rank-name%", me.keano.azurite.utils.CC.t(getInstance().getRankHook().getRankName(player)))
                        .replace("%rank-suffix%", me.keano.azurite.utils.CC.t(getInstance().getRankHook().getRankSuffix(player)))
                        .replace("%reclaim%", reclaim.getName());
                Bukkit.broadcastMessage(me.keano.azurite.utils.CC.t(msg));
            }
        }
    }
}
