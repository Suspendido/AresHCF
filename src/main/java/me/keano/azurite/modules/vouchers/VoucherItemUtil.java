package me.keano.azurite.modules.vouchers;

import net.minecraft.server.v1_8_R3.NBTTagCompound;
import org.bukkit.craftbukkit.v1_8_R3.inventory.CraftItemStack;
import org.bukkit.inventory.ItemStack;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/8/2025
 * Project: Ares
 */

final class VoucherItemUtil {

    private static final String TAG_KEY = "az_voucher_id";

    private VoucherItemUtil() {
    }

    static ItemStack applyTag(ItemStack item, String id) {
        if (item == null || id == null || id.isEmpty()) {
            return item;
        }

        net.minecraft.server.v1_8_R3.ItemStack nms = CraftItemStack.asNMSCopy(item);
        if (nms == null) {
            return item;
        }

        NBTTagCompound tag = nms.hasTag() ? nms.getTag() : new NBTTagCompound();
        tag.setString(TAG_KEY, id);
        nms.setTag(tag);
        return CraftItemStack.asBukkitCopy(nms);
    }

    static String getVoucherId(ItemStack item) {
        if (item == null) {
            return null;
        }

        net.minecraft.server.v1_8_R3.ItemStack nms = CraftItemStack.asNMSCopy(item);
        if (nms == null || !nms.hasTag()) {
            return null;
        }

        NBTTagCompound tag = nms.getTag();
        if (!tag.hasKey(TAG_KEY)) {
            return null;
        }
        return tag.getString(TAG_KEY);
    }
}
