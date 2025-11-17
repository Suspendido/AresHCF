package me.keano.azurite.modules.vouchers.command;

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.framework.Config;
import me.keano.azurite.modules.framework.commands.Command;
import me.keano.azurite.modules.framework.commands.extra.TabCompletion;
import me.keano.azurite.modules.vouchers.Voucher;
import me.keano.azurite.modules.vouchers.VoucherManager;
import me.keano.azurite.utils.ItemUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/8/2025
 * Project: Ares
 */

public class VoucherCommand extends Command {

    private static final String PERMISSION = "ares.voucher.admin";

    private final VoucherManager voucherManager;

    public VoucherCommand(CommandManager manager) {
        super(manager, "voucher");
        this.voucherManager = manager.getInstance().getVoucherManager();
        this.completions.add(new TabCompletion(Arrays.asList("create", "delete", "give", "list", "info", "setitem", "addcommand", "removecommand", "reload"), 0));
    }

    @Override
    public List<String> aliases() {
        return Collections.singletonList("vouchers");
    }

    @Override
    public List<String> usage() {
        return getLanguageConfig().getStringList("VOUCHER_COMMAND.USAGE");
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            sendMessage(sender, Config.INSUFFICIENT_PERM);
            return;
        }

        if (args.length == 0) {
            sendUsage(sender);
            return;
        }

        String sub = args[0].toLowerCase(Locale.ENGLISH);
        switch (sub) {
            case "create":
                handleCreate(sender, args);
                break;
            case "delete":
                handleDelete(sender, args);
                break;
            case "give":
                handleGive(sender, args);
                break;
            case "list":
                handleList(sender);
                break;
            case "info":
                handleInfo(sender, args);
                break;
            case "setitem":
                handleSetItem(sender, args);
                break;
            case "addcommand":
                handleAddCommand(sender, args);
                break;
            case "removecommand":
                handleRemoveCommand(sender, args);
                break;
            case "reload":
                voucherManager.reload();
                sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.RELOADED"));
                break;
            default:
                sendUsage(sender);
                break;
        }
    }

    private void handleCreate(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sendMessage(sender, Config.PLAYER_ONLY);
            return;
        }

        if (args.length < 3) {
            sendUsage(sender);
            return;
        }

        Player player = (Player) sender;
        ItemStack inHand = player.getItemInHand();
        if (inHand == null || inHand.getType() == Material.AIR) {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.NO_ITEM"));
            return;
        }

        String name = args[1];
        String command = joinArgs(args, 2);

        if (voucherManager.getVoucher(name) != null) {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.ALREADY_EXISTS").replace("%name%", name));
            return;
        }

        boolean created = voucherManager.createVoucher(name, inHand, Collections.singletonList(command));
        if (created) {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.CREATED")
                    .replace("%name%", name)
                    .replace("%command%", command)
                    .replace("%item%", ItemUtils.getItemName(inHand)));
        } else {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.CREATE_ERROR"));
        }
    }

    private void handleDelete(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendUsage(sender);
            return;
        }

        String name = args[1];
        if (voucherManager.deleteVoucher(name)) {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.DELETED").replace("%name%", name));
        } else {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.NOT_FOUND").replace("%name%", name));
        }
    }

    private void handleGive(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sendUsage(sender);
            return;
        }

        Voucher voucher = voucherManager.getVoucher(args[1]);
        if (voucher == null) {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.NOT_FOUND").replace("%name%", args[1]));
            return;
        }

        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.TARGET_OFFLINE").replace("%player%", args[2]));
            return;
        }

        int amount;
        try {
            amount = Integer.parseInt(args[3]);
        } catch (NumberFormatException e) {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.INVALID_NUMBER"));
            return;
        }

        if (amount <= 0) {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.INVALID_NUMBER"));
            return;
        }

        voucherManager.giveVoucher(target, voucher, amount);
        sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.GAVE")
                .replace("%name%", voucher.getId())
                .replace("%amount%", String.valueOf(amount))
                .replace("%player%", target.getName()));
    }

    private void handleList(CommandSender sender) {
        Collection<Voucher> all = voucherManager.getVouchers();
        if (all.isEmpty()) {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.LIST_EMPTY"));
            return;
        }

        sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.LIST_HEADER"));
        int index = 1;
        String format = getLanguageConfig().getString("VOUCHER_COMMAND.LIST_ENTRY");
        if (format == null || format.isEmpty()) {
            format = "&c%position%. &f%name%";
        }
        for (Voucher voucher : all) {
            sender.sendMessage(format
                    .replace("%position%", String.valueOf(index++))
                    .replace("%name%", voucher.getId())
                    .replace("%commands%", String.valueOf(voucher.getCommands().size())));
        }
        sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.LIST_FOOTER"));
    }

    private void handleInfo(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendUsage(sender);
            return;
        }

        Voucher voucher = voucherManager.getVoucher(args[1]);
        if (voucher == null) {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.NOT_FOUND").replace("%name%", args[1]));
            return;
        }

        List<String> infoLines = getLanguageConfig().getStringList("VOUCHER_COMMAND.INFO");
        String commandFormat = getLanguageConfig().getString("VOUCHER_COMMAND.INFO_COMMAND");
        if (commandFormat == null || commandFormat.isEmpty()) {
            commandFormat = "&7 - &f%command%";
        }
        if (infoLines.isEmpty()) {
            infoLines = Arrays.asList(
                    "&7&m----------------------",
                    "&4&lVoucher &f%name%",
                    "&7Commands:"
            );
        }

        for (String line : infoLines) {
            sender.sendMessage(line
                    .replace("%name%", voucher.getId())
                    .replace("%commands%", String.valueOf(voucher.getCommands().size())));
        }

        int index = 1;
        for (String command : voucher.getCommands()) {
            sender.sendMessage(commandFormat
                    .replace("%index%", String.valueOf(index++))
                    .replace("%command%", command));
        }
    }

    private void handleSetItem(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sendMessage(sender, Config.PLAYER_ONLY);
            return;
        }
        if (args.length < 2) {
            sendUsage(sender);
            return;
        }

        Voucher voucher = voucherManager.getVoucher(args[1]);
        if (voucher == null) {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.NOT_FOUND").replace("%name%", args[1]));
            return;
        }

        Player player = (Player) sender;
        ItemStack inHand = player.getItemInHand();
        if (inHand == null || inHand.getType() == Material.AIR) {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.NO_ITEM"));
            return;
        }

        if (voucherManager.updateVoucherItem(voucher.getId(), inHand)) {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.ITEM_SET")
                    .replace("%name%", voucher.getId())
                    .replace("%item%", ItemUtils.getItemName(inHand)));
        } else {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.ITEM_ERROR"));
        }
    }

    private void handleAddCommand(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sendUsage(sender);
            return;
        }

        Voucher voucher = voucherManager.getVoucher(args[1]);
        if (voucher == null) {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.NOT_FOUND").replace("%name%", args[1]));
            return;
        }

        String command = joinArgs(args, 2);
        voucherManager.addCommand(voucher.getId(), command);
        sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.COMMAND_ADDED")
                .replace("%name%", voucher.getId())
                .replace("%command%", command));
    }

    private void handleRemoveCommand(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sendUsage(sender);
            return;
        }

        Voucher voucher = voucherManager.getVoucher(args[1]);
        if (voucher == null) {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.NOT_FOUND").replace("%name%", args[1]));
            return;
        }

        int index;
        try {
            index = Integer.parseInt(args[2]) - 1;
        } catch (NumberFormatException e) {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.INVALID_NUMBER"));
            return;
        }

        if (voucherManager.removeCommand(voucher.getId(), index)) {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.COMMAND_REMOVED")
                    .replace("%name%", voucher.getId())
                    .replace("%index%", String.valueOf(index + 1)));
        } else {
            sendMessage(sender, getLanguageConfig().getString("VOUCHER_COMMAND.INVALID_INDEX"));
        }
    }

    private String joinArgs(String[] args, int start) {
        return String.join(" ", Arrays.copyOfRange(args, start, args.length));
    }
}
