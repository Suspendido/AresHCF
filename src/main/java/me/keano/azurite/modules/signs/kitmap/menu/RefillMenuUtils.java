package me.keano.azurite.modules.signs.kitmap.menu;

import me.keano.azurite.modules.framework.menu.MenuManager;
import me.keano.azurite.utils.CC;
import me.keano.azurite.utils.ItemUtils;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.Potion;
import org.bukkit.potion.PotionType;

import java.util.List;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 10/6/2025
 * Project: Ares
 */

final class RefillMenuUtils {

    private RefillMenuUtils() {
    }

    static ItemStack buildItem(MenuManager manager, ConfigurationSection section, ItemStack fallback) {
        ItemStack base = (fallback != null ? fallback.clone() : new ItemStack(Material.BARRIER));

        if (section == null) {
            return base;
        }

        ItemStack item = base;
        int amount = Math.max(1, section.getInt("AMOUNT", base.getAmount() == 0 ? 1 : base.getAmount()));

        if (section.isConfigurationSection("POTION")) {
            item = buildPotion(section.getConfigurationSection("POTION"), amount);
        } else if (section.contains("MATERIAL")) {
            item = createMaterialStack(section.getString("MATERIAL"), amount);
        } else {
            item = item.clone();
            item.setAmount(amount);
        }

        if (section.contains("DATA")) {
            manager.setData(item, section.getInt("DATA"));
        }

        applyMeta(item, section, amount);
        return item;
    }

    private static ItemStack createMaterialStack(String materialName, int amount) {
        if (materialName == null || materialName.isEmpty()) {
            return new ItemStack(Material.BARRIER, Math.max(1, amount));
        }

        ItemStack item;
        try {
            item = materialName.contains(":") ? ItemUtils.getMatItem(materialName) : new ItemStack(ItemUtils.getMat(materialName));
        } catch (IllegalArgumentException ignored) {
            return new ItemStack(Material.BARRIER, Math.max(1, amount));
        }

        item.setAmount(Math.max(1, amount));
        return item;
    }

    private static ItemStack buildPotion(ConfigurationSection potionSection, int amount) {
        if (potionSection == null) {
            return new ItemStack(Material.POTION, Math.max(1, amount));
        }

        String typeName = potionSection.getString("TYPE", "INSTANT_HEAL");
        PotionType type;

        try {
            type = PotionType.valueOf(typeName.toUpperCase());
        } catch (IllegalArgumentException exception) {
            type = PotionType.INSTANT_HEAL;
        }

        int level = Math.max(1, potionSection.getInt("LEVEL", 1));
        boolean splash = potionSection.getBoolean("SPLASH", false);
        boolean extended = potionSection.getBoolean("EXTENDED", false);

        Potion potion = new Potion(type, level);
        potion.setSplash(splash);

        try {
            potion.setHasExtendedDuration(extended);
        } catch (Throwable ignored) {
        }

        return potion.toItemStack(Math.max(1, amount));
    }

    private static void applyMeta(ItemStack item, ConfigurationSection section, int amount) {
        item.setAmount(Math.max(1, amount));
        ItemMeta meta = item.getItemMeta();

        if (meta == null) {
            return;
        }

        if (section.contains("NAME")) {
            meta.setDisplayName(CC.t(section.getString("NAME")));
        }

        if (section.contains("LORE")) {
            List<String> lore = section.getStringList("LORE");
            if (!lore.isEmpty()) {
                meta.setLore(CC.t(lore));
            } else {
                meta.setLore(null);
            }
        }

        if (meta instanceof SkullMeta && section.contains("SKULL_OWNER")) {
            ((SkullMeta) meta).setOwner(section.getString("SKULL_OWNER"));
        }

        if (section.getBoolean("GLOW", false)) {
            meta.addEnchant(Enchantment.DURABILITY, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }

        if (section.contains("ENCHANTMENTS")) {
            for (String entry : section.getStringList("ENCHANTMENTS")) {
                if (entry == null || entry.isEmpty()) {
                    continue;
                }

                String[] split = entry.split(":");
                Enchantment enchantment = Enchantment.getByName(split[0].toUpperCase());

                if (enchantment == null) {
                    continue;
                }

                int level = 1;

                if (split.length > 1) {
                    try {
                        level = Integer.parseInt(split[1]);
                    } catch (NumberFormatException ignored) {
                    }
                }

                meta.addEnchant(enchantment, level, true);
            }
        }

        if (section.contains("ITEM_FLAGS")) {
            for (String flagName : section.getStringList("ITEM_FLAGS")) {
                if (flagName == null || flagName.isEmpty()) {
                    continue;
                }

                try {
                    ItemFlag flag = ItemFlag.valueOf(flagName.toUpperCase());
                    meta.addItemFlags(flag);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        item.setItemMeta(meta);
    }
}
