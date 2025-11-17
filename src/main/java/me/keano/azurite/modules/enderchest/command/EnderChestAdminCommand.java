package me.keano.azurite.modules.enderchest.command;

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.enderchest.menu.EnderChestAdminMenu;
import me.keano.azurite.modules.framework.commands.Command;
import me.keano.azurite.modules.framework.commands.extra.TabCompletion;
import org.bson.Document;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

public class EnderChestAdminCommand extends Command {

    public EnderChestAdminCommand(CommandManager manager) {
        super(manager, "echestadmin");

        this.completions.add(new TabCompletion(Arrays.asList("eca", "ecadmin"), 0));
        this.setPermissible("azurite.enderchest.admin");
    }

    @Override
    public List<String> aliases() {
        return Arrays.asList(
                "eca",
                "ecadmin",
                "enderchestadmin"
        );
    }


    @Override
    public List<String> usage() {
        return getLanguageConfig().getStringList("ENDERCHEST_ADMIN_COMMAND");
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) { sendMessage(sender, "Players only."); return; }
        Player player = (Player) sender;
        if (args.length == 0 || args[0].equalsIgnoreCase("menu")) {
            new EnderChestAdminMenu(getInstance().getMenuManager(), player).open();
            return;
        }
        if (args[0].equalsIgnoreCase("open") || args[0].equalsIgnoreCase("view")) {
            if (args.length < 2) { sendUsage(sender); return; }
            if (!player.hasPermission("azurite.echest.other")) { sendMessage(sender, "No permission."); return; }
            Player target = Bukkit.getPlayer(args[1]);
            UUID uid = target != null ? target.getUniqueId() : getInstance().getUserManager().getUuidCache().get(args[1]);
            if (uid == null) { sendMessage(sender, "Player not found."); return; }
            getInstance().getEnderchestManager().viewOther(player, uid);
            return;
        }
        if (args[0].equalsIgnoreCase("edit")) {
            if (args.length < 2) { sendUsage(sender); return; }
            if (!player.hasPermission("azurite.enderchest.edit")) { sendMessage(sender, "No permission."); return; }
            Player target = Bukkit.getPlayer(args[1]);
            UUID uid = target != null ? target.getUniqueId() : getInstance().getUserManager().getUuidCache().get(args[1]);
            if (uid == null) { sendMessage(sender, "Player not found."); return; }
            getInstance().getEnderchestManager().editOther(player, uid);
            return;
        }
        if (args[0].equalsIgnoreCase("clear")) {
            if (args.length < 2) { sendUsage(sender); return; }
            if (!player.hasPermission("azurite.enderchest.clear")) { sendMessage(sender, "No permission."); return; }
            Player target = Bukkit.getPlayer(args[1]);
            UUID uid = target != null ? target.getUniqueId() : getInstance().getUserManager().getUuidCache().get(args[1]);
            if (uid == null) { sendMessage(sender, "Player not found."); return; }
            getInstance().getEnderchestManager().clearBy(player, uid);
            sendMessage(sender, "Cleared enderchest of " + args[1]);
            return;
        }
        if (args[0].equalsIgnoreCase("log") || args[0].equalsIgnoreCase("logs")) {
            if (args.length < 2) { sendUsage(sender); return; }
            if (!player.hasPermission("azurite.enderchest.logs")) { sendMessage(sender, "No permission."); return; }
            int limit = 10; if (args.length >= 3) { try { limit = Integer.parseInt(args[2]); } catch (Exception ignored) {} }
            Player target = Bukkit.getPlayer(args[1]);
            UUID uid = target != null ? target.getUniqueId() : getInstance().getUserManager().getUuidCache().get(args[1]);
            if (uid == null) { sendMessage(sender, "Player not found."); return; }
            // Pull last N logs directly via service; simple approach: use Mongo Java API from audit service
            sendMessage(sender, "§dEnderchest logs for §f" + args[1] + " §7(latest " + limit + "):");
            java.util.List<Document> logs = getInstance().getEnderchestManager().getAudit().findLastByOwner(uid, limit);
            if (logs.isEmpty()) { sendMessage(sender, "§7No logs found."); return; }
            for (Document d : logs) {
                long ts = d.getLong("ts");
                String action = d.getString("action");
                String actorName = d.getString("actorName");
                int size = d.getInteger("size", 0);
                int count = d.getInteger("count", 0);
                sendMessage(sender, String.format("§7- §f%s §7by §d%s §7[size=%d, items=%d]", action, (actorName == null ? "-" : actorName), size, count));
            }
            return;
        }
        if (args[0].equalsIgnoreCase("resize")) {
            if (args.length < 3) { sendUsage(sender); return; }
            if (!player.hasPermission("azurite.enderchest.resize")) { sendMessage(sender, "No permission."); return; }
            Player target = Bukkit.getPlayer(args[1]);
            UUID uid = target != null ? target.getUniqueId() : getInstance().getUserManager().getUuidCache().get(args[1]);
            if (uid == null) { sendMessage(sender, "Player not found."); return; }
            int rows;
            try { rows = Integer.parseInt(args[2]); } catch (Exception e) { sendMessage(sender, "Invalid rows."); return; }
            getInstance().getEnderchestManager().resizeBy(player, uid, rows);
            sendMessage(sender, "Resized enderchest of " + args[1] + " to " + rows + " rows.");
            return;
        }
        sendUsage(sender);
    }
}
