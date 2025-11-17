package me.keano.azurite.modules.reclaims.command;

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.framework.Config;
import me.keano.azurite.modules.framework.commands.Command;
import me.keano.azurite.modules.reclaims.Reclaim;
import me.keano.azurite.modules.users.User;
import me.keano.azurite.utils.Formatter;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Copyright (c) 2023. Keano
 * Use or redistribution of source or file is
 * only permitted if given explicit permission.
 */
public class DailyCommand extends Command {

    private final long day;

    public DailyCommand(CommandManager manager) {
        super(
                manager,
                "daily"
        );
        this.day = TimeUnit.DAYS.toMillis(1);
    }

    @Override
    public List<String> aliases() {
        return Collections.emptyList();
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
        Reclaim daily = getInstance().getReclaimManager().getDaily(player);
        User user = getInstance().getUserManager().getByUUID(player.getUniqueId());

        if (daily == null) {
            sendMessage(sender, getLanguageConfig().getString("DAILY_COMMAND.NO_DAILY"));
            return;
        }

        long required = TimeUnit.HOURS.toMillis(1);
        long play = user.getUpdatedPlaytime();
        if (play < required) {
            sendMessage(sender, getLanguageConfig().getString("DAILY_COMMAND.INSUFFICIENT_PLAYTIME")
                    .replace("%time%", Formatter.formatDetailed(required))
            );
            return;
        }

        if (user.getDailyCooldown() > System.currentTimeMillis()) {
            sendMessage(sender, getLanguageConfig().getString("DAILY_COMMAND.DAILY_COOLDOWN")
                    .replace("%time%", Formatter.getRemaining(user.getDailyCooldown() - System.currentTimeMillis(), false))
            );
            return;
        }

        if (daily.getItems() != null && !daily.getItems().isEmpty()) {
            for (ItemStack item : daily.getItems()) {
                if (item == null || item.getType() == Material.AIR) continue;
                java.util.Map<Integer, ItemStack> left = player.getInventory().addItem(item.clone());
                if (!left.isEmpty()) {
                    left.values().forEach(i -> player.getWorld().dropItemNaturally(player.getLocation(), i));
                }
            }
            player.updateInventory();
        } else if (daily.getCommands() != null) {
            for (String command : daily.getCommands()) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command
                        .replace("%player%", player.getName())
                );
            }
        }

        user.setDailyCooldown(System.currentTimeMillis() + day);
        user.save();
    }
}
