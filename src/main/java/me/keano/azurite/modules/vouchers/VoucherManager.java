package me.keano.azurite.modules.vouchers;

import me.keano.azurite.HCF;
import me.keano.azurite.modules.framework.Manager;
import me.keano.azurite.modules.vouchers.listener.VoucherListener;
import me.keano.azurite.utils.BukkitSerialization;
import me.keano.azurite.utils.ItemUtils;
import me.keano.azurite.utils.Tasks;
import me.keano.azurite.utils.configs.ConfigYML;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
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

public class VoucherManager extends Manager {

    private final Map<String, Voucher> vouchers;

    public VoucherManager(HCF instance) {
        super(instance);
        this.vouchers = new LinkedHashMap<>();
        this.loadVouchers();
        new VoucherListener(this);
    }

    public void reload() {
        ConfigYML config = getVouchersConfig();
        config.reload();
        config.reloadCache();
        loadVouchers();
    }

    private void loadVouchers() {
        vouchers.clear();
        ConfigYML config = getVouchersConfig();
        ConfigurationSection section = config.getConfigurationSection("vouchers");
        if (section == null) {
            return;
        }

        for (String key : section.getKeys(false)) {
            String path = "vouchers." + key;
            String itemData = config.contains(path + ".item") ? config.getString(path + ".item") : null;
            List<String> commands = config.contains(path + ".commands") ? config.getStringList(path + ".commands") : Collections.emptyList();

            if (itemData == null || itemData.isEmpty()) {
                continue;
            }

            try {
                ItemStack item = BukkitSerialization.itemStackFromBase64(itemData);
                if (item == null || item.getType() == Material.AIR) {
                    continue;
                }
                item.setAmount(1);
                item = VoucherItemUtil.applyTag(item, key);
                Voucher voucher = new Voucher(key, item, commands);
                vouchers.put(normalize(key), voucher);
            } catch (Exception ignored) {
            }
        }
    }

    public Collection<Voucher> getVouchers() {
        return Collections.unmodifiableCollection(vouchers.values());
    }

    public Voucher getVoucher(String name) {
        if (name == null) return null;
        return vouchers.get(normalize(name));
    }

    public Voucher getVoucher(ItemStack itemStack) {
        String id = VoucherItemUtil.getVoucherId(itemStack);
        return id == null ? null : getVoucher(id);
    }

    public boolean isVoucher(ItemStack itemStack) {
        return getVoucher(itemStack) != null;
    }

    public boolean createVoucher(String name, ItemStack template, List<String> commands) {
        if (name == null || name.isEmpty() || template == null || template.getType() == Material.AIR) {
            return false;
        }
        if (vouchers.containsKey(normalize(name))) {
            return false;
        }
        ItemStack formatted = formatVoucherItem(template.clone(), name);
        Voucher voucher = new Voucher(name, formatted, commands == null ? Collections.emptyList() : commands);
        vouchers.put(normalize(name), voucher);
        saveVoucher(voucher);
        return true;
    }

    public boolean deleteVoucher(String name) {
        Voucher voucher = getVoucher(name);
        if (voucher == null) return false;
        vouchers.remove(normalize(name));
        ConfigYML config = getVouchersConfig();
        config.set("vouchers." + voucher.getId(), null);
        config.save();
        return true;
    }

    public boolean updateVoucherItem(String name, ItemStack template) {
        Voucher voucher = getVoucher(name);
        if (voucher == null || template == null || template.getType() == Material.AIR) {
            return false;
        }
        ItemStack formatted = formatVoucherItem(template.clone(), voucher.getId());
        voucher.setTemplate(formatted);
        saveVoucher(voucher);
        return true;
    }

    public boolean addCommand(String name, String command) {
        Voucher voucher = getVoucher(name);
        if (voucher == null || command == null || command.isEmpty()) {
            return false;
        }
        voucher.addCommand(command);
        saveVoucher(voucher);
        return true;
    }

    public boolean removeCommand(String name, int index) {
        Voucher voucher = getVoucher(name);
        if (voucher == null) return false;
        boolean removed = voucher.removeCommand(index);
        if (removed) {
            saveVoucher(voucher);
        }
        return removed;
    }

    public boolean giveVoucher(Player player, Voucher voucher, int amount) {
        if (player == null || voucher == null || amount <= 0) {
            return false;
        }

        ItemStack base = voucher.getTemplate().clone();
        base.setAmount(1);

        for (int i = 0; i < amount; i++) {
            ItemStack toGive = base.clone();
            ItemUtils.giveItem(player, toGive, player.getLocation());
        }

        return true;
    }

    public boolean redeem(Player player, ItemStack itemStack) {
        Voucher voucher = getVoucher(itemStack);
        if (voucher == null || voucher.getCommands().isEmpty()) {
            return false;
        }

        consumeOne(player);

        for (String command : voucher.getCommands()) {
            String parsed = command
                    .replace("%player%", player.getName())
                    .replace("%voucher%", voucher.getId());
            Tasks.execute(this, () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed));
        }

        String message = getLanguageConfig().getString("VOUCHERS.REDEEM_MESSAGE");
        if (message != null && !message.isEmpty()) {
            player.sendMessage(message
                    .replace("%voucher%", voucher.getId()));
        }
        return true;
    }

    private void consumeOne(Player player) {
        ItemStack hand = player.getItemInHand();
        if (hand == null || hand.getType() == Material.AIR) {
            return;
        }
        if (hand.getAmount() <= 1) {
            player.setItemInHand(null);
        } else {
            hand.setAmount(hand.getAmount() - 1);
            player.setItemInHand(hand);
        }
        player.updateInventory();
    }

    private void saveVoucher(Voucher voucher) {
        ConfigYML config = getVouchersConfig();
        String path = "vouchers." + voucher.getId();
        config.set(path + ".commands", new ArrayList<>(voucher.getCommands()));
        try {
            config.set(path + ".item", BukkitSerialization.itemStackToBase64(voucher.getTemplate()));
        } catch (Exception ignored) {
        }
        config.save();
    }

    private ItemStack formatVoucherItem(ItemStack itemStack, String id) {
        itemStack.setAmount(1);
        return VoucherItemUtil.applyTag(itemStack, id);
    }

    private String normalize(String name) {
        return name.toLowerCase(Locale.ENGLISH);
    }
}
