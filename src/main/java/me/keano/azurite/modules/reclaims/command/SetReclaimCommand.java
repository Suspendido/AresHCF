package me.keano.azurite.modules.reclaims.command;

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.framework.Config;
import me.keano.azurite.modules.framework.commands.Command;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/**
 * Adds/updates a reclaim by capturing the executor's inventory items.
 */
public class SetReclaimCommand extends Command {

    public SetReclaimCommand(CommandManager manager) {
        super(manager, "setreclaim");
        this.setPermissible("azurite.setreclaim");
    }

    @Override
    public List<String> aliases() {
        return Collections.singletonList("setraclaim"); // convenience alias
    }

    @Override
    public List<String> usage() {
        return getLanguageConfig().getStringList("SET_RECLAIM_COMMAND.USAGE");
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sendMessage(sender, Config.PLAYER_ONLY);
            return;
        }

        if (args.length < 1) {
            sendUsage(sender);
            return;
        }

        Player player = (Player) sender;
        String rank = args[0].toUpperCase(Locale.ROOT);

        List<ItemStack> toSave = new ArrayList<>();

        // Main inventory
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null || item.getType() == Material.AIR) continue;
            toSave.add(item.clone());
        }

        // Armor contents (1.7/1.8 compatible)
        for (ItemStack item : player.getInventory().getArmorContents()) {
            if (item == null || item.getType() == Material.AIR) continue;
            toSave.add(item.clone());
        }

        if (toSave.isEmpty()) {
            sendMessage(sender, getLanguageConfig().getString("SET_RECLAIM_COMMAND.EMPTY_INVENTORY"));
            return;
        }

        String base = "RECLAIMS." + rank + ".";

        // Preserve PRIORITY if exists; otherwise initialize with 0
        if (!getReclaimsConfig().contains(base + "PRIORITY")) {
            getReclaimsConfig().set(base + "PRIORITY", 0);
        }

        // Replace items, and clear commands for clarity (items take precedence anyway)
        getReclaimsConfig().set(base + "ITEMS", toSave);
        if (getReclaimsConfig().contains(base + "COMMANDS")) {
            getReclaimsConfig().set(base + "COMMANDS", null);
        }

        getReclaimsConfig().save();
        getInstance().getReclaimManager().reload();

        sendMessage(sender, getLanguageConfig().getString("SET_RECLAIM_COMMAND.SET")
                .replace("%rank%", rank)
                .replace("%amount%", String.valueOf(toSave.size()))
        );
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            if (!sender.hasPermission("azurite.setreclaim")) return Collections.emptyList();
            if (!getReclaimsConfig().contains("RECLAIMS")) return Collections.emptyList();
            Set<String> keys = getReclaimsConfig().getConfigurationSection("RECLAIMS").getKeys(false);
            String prefix = args[0];
            List<String> list = new ArrayList<>();
            for (String k : keys) {
                if (k.regionMatches(true, 0, prefix, 0, prefix.length())) list.add(k);
            }
            return list;
        }
        return Collections.emptyList();
    }
}
