package me.keano.azurite.modules.staff.command;

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.framework.Config;
import me.keano.azurite.modules.framework.commands.Command;
import me.keano.azurite.modules.staff.StaffManager;
import me.keano.azurite.modules.staff.menu.FreezeDecisionMenu;
import me.keano.azurite.modules.staff.task.FreezeMessageTask;
import me.keano.azurite.modules.staff.extra.StaffLogType;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.*;

/**
 * Copyright (c) 2023. Keano
 * Use or redistribution of source or file is
 * only permitted if given explicit permission.
 */
public class FreezeCommand extends Command {

    private final Map<UUID, FreezeMessageTask> tasks;

    public FreezeCommand(CommandManager manager) {
        super(
                manager,
                "freeze"
        );
        this.tasks = new HashMap<>();
        this.setPermissible("azurite.freeze");
    }

    @Override
    public List<String> aliases() {
        return Collections.singletonList(
                "ss"
        );
    }

    @Override
    public List<String> usage() {
        return getLanguageConfig().getStringList("FREEZE_COMMAND.USAGE");
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length == 0) {
            sendUsage(sender);
            return;
        }

        StaffManager staffManager = getInstance().getStaffManager();
        Player target = Bukkit.getPlayer(args[0]);

        if (target == null) {
            sendMessage(sender, Config.PLAYER_NOT_FOUND
                    .replace("%player%", args[0])
            );
            return;
        }

        if (target.hasPermission("azurite.freeze.bypass")) {
            sendMessage(sender, getLanguageConfig().getString("FREEZE_COMMAND.CANNOT_FREEZE"));
            return;
        }

        if (staffManager.isFrozen(target)) {
            staffManager.unfreezePlayer(target);
            FreezeMessageTask task = tasks.remove(target.getUniqueId());
            if (task != null) {
                task.cancel();
            }
            sendMessage(sender, getLanguageConfig().getString("FREEZE_COMMAND.UNFROZE_PLAYER")
                    .replace("%player%", target.getName())
            );
            if (sender instanceof Player) {
                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("%target%", target.getName());
                placeholders.put("%command%", "/freeze");
                getInstance().getStaffManager().recordStaffLog((Player) sender, StaffLogType.UNFREEZE_PLAYER, placeholders);
            }
            return;
        }

        staffManager.freezePlayer(target);
        FreezeMessageTask task = new FreezeMessageTask(staffManager, target);
        tasks.put(target.getUniqueId(), task);
        new FreezeDecisionMenu(getInstance().getMenuManager(), target).open();
        sendMessage(sender, getLanguageConfig().getString("FREEZE_COMMAND.FROZE_PLAYER")
                .replace("%player%", target.getName())
        );
        if (sender instanceof Player) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%target%", target.getName());
            placeholders.put("%command%", "/freeze");
            getInstance().getStaffManager().recordStaffLog((Player) sender, StaffLogType.FREEZE_PLAYER, placeholders);
        }
    }
}
