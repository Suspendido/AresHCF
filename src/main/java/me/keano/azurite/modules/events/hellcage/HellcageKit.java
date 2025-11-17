package me.keano.azurite.modules.events.hellcage;

import lombok.Getter;
import me.keano.azurite.utils.BukkitSerialization;
import me.keano.azurite.utils.configs.ConfigYML;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/8/2025
 * Project: Ares
 */


@Getter
public class HellcageKit {

    private final ItemStack[] armor;
    private final ItemStack[] contents;

    public HellcageKit(ItemStack[] armor, ItemStack[] contents) {
        this.armor = cloneArray(armor);
        this.contents = cloneArray(contents);
    }

    public static HellcageKit load(ConfigYML config) {
        String armorData = config.getString("KIT.ARMOR");
        String inventoryData = config.getString("KIT.INVENTORY");

        ItemStack[] armor = armorData == null || armorData.isEmpty() ? new ItemStack[0] : BukkitSerialization.itemStackArrayFromBase64(armorData);
        ItemStack[] contents = inventoryData == null || inventoryData.isEmpty() ? new ItemStack[0] : BukkitSerialization.itemStackArrayFromBase64(inventoryData);
        if (armor.length == 0 && contents.length == 0) {
            return null;
        }
        return new HellcageKit(armor, contents);
    }

    public void save(ConfigYML config) {
        config.set("KIT.ARMOR", BukkitSerialization.itemStackArrayToBase64(armor));
        config.set("KIT.INVENTORY", BukkitSerialization.itemStackArrayToBase64(contents));
        config.save();
    }

    public boolean isConfigured() {
        return armor.length > 0 || contents.length > 0;
    }

    public void apply(Player player) {
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);

        if (contents.length > 0) {
            for (int i = 0; i < contents.length; i++) {
                ItemStack item = contents[i];
                if (item == null) continue;
                if (i < player.getInventory().getSize()) {
                    player.getInventory().setItem(i, item.clone());
                } else {
                    player.getInventory().addItem(item.clone());
                }
            }
        }

        if (armor.length > 0) {
            ItemStack[] copy = new ItemStack[armor.length];
            for (int i = 0; i < armor.length; i++) {
                ItemStack item = armor[i];
                copy[i] = (item == null ? null : item.clone());
            }
            player.getInventory().setArmorContents(copy);
        }
        player.updateInventory();
    }

    private ItemStack[] cloneArray(ItemStack[] source) {
        if (source == null) {
            return new ItemStack[0];
        }

        ItemStack[] copy = new ItemStack[source.length];
        for (int i = 0; i < source.length; i++) {
            ItemStack item = source[i];
            copy[i] = item == null ? null : item.clone();
        }
        return copy;
    }
}
