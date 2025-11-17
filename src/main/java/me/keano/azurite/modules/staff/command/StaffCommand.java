package me.keano.azurite.modules.staff.command;

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.framework.Config;
import me.keano.azurite.modules.framework.commands.Command;
import me.keano.azurite.modules.staff.StaffManager;
import me.keano.azurite.modules.staff.extra.StaffLogType;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class StaffCommand extends Command {

    public StaffCommand(CommandManager manager) {
        super(manager, "staff");
        this.setPermissible("azurite.staff");
    }

    @Override
    public List<String> aliases() {
        return Arrays.asList("mod", "modmode", "sm", "staffmode", "h", "mm");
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
        StaffManager manager = getInstance().getStaffManager();

        // Si el jugador tiene permisos de Head Staff
        if (player.hasPermission("azurite.head.staff") || player.isOp()) {
            if (args.length == 1 && player.hasPermission("azurite.staff.other")) {
                toggleStaffMode(player, Bukkit.getPlayer(args[0]), true);
                return;
            }
            toggleStaffMode(player, player, true);
            return;
        }

        // Si el jugador solo tiene permisos de Staff normal
        if (args.length == 1 && player.hasPermission("azurite.staff.other")) {
            toggleStaffMode(player, Bukkit.getPlayer(args[0]), false);
            return;
        }
        toggleStaffMode(player, player, false);
    }

    private void toggleStaffMode(Player sender, Player target, boolean isHeadStaff) {
        if (target == null) {
            sendMessage(sender, Config.PLAYER_NOT_FOUND.replace("%player%", target.getName()));
            return;
        }

        StaffManager manager = getInstance().getStaffManager();
        boolean isEnabled = isHeadStaff ? manager.isHeadStaffEnabled(target) : manager.isStaffEnabled(target);

        if (isEnabled) {
            if (isHeadStaff) manager.disableHeadStaff(target);
            else manager.disableStaff(target);
            sendMessage(target, getLanguageConfig().getString("STAFF_MODE.DISABLED_STAFF"));
            notifyStaffModeChange(sender, target, false);
        } else {
            if (isHeadStaff) manager.enableHeadStaff(target);
            else manager.enableStaff(target);
            sendMessage(target, getLanguageConfig().getString("STAFF_MODE.ENABLED_STAFF"));
            notifyStaffModeChange(sender, target, true);
        }
    }

    private void notifyStaffModeChange(Player sender, Player target, boolean enabled) {
        StaffLogType type = enabled ? StaffLogType.MODMODE_ON : StaffLogType.MODMODE_OFF;
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%target%", target.getName());

        if (!sender.getUniqueId().equals(target.getUniqueId())) {
            placeholders.put("%executor%", sender.getName());
        }

        getInstance().getStaffManager().recordStaffLog(sender, type, placeholders);
    }
}
