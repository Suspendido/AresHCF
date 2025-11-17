package me.keano.azurite.utils;

import net.minecraft.server.v1_8_R3.NBTTagCompound;
import org.bukkit.ChatColor;
import org.bukkit.craftbukkit.v1_8_R3.inventory.CraftItemStack;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.text.DecimalFormat;
import java.util.*;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/9/2025
 * Project: Ares
 */

public final class DecimalEnchantUtil {

    private static final String TAG_DECIMALS = "az_decimal_enchants";
    private static final String LORE_MARKER = ChatColor.COLOR_CHAR + "f" + ChatColor.COLOR_CHAR + "7";
    private static final DecimalFormat DECIMAL_FORMAT = new DecimalFormat("0.##");
    private static final Map<Enchantment, String> DISPLAY_NAMES = new HashMap<>();

    private DecimalEnchantUtil() {
    }

    static {
        register(Enchantment.DAMAGE_ALL, "Sharpness");
        register(Enchantment.DAMAGE_UNDEAD, "Smite");
        register(Enchantment.DAMAGE_ARTHROPODS, "Bane of Arthropods");
        register(Enchantment.DURABILITY, "Unbreaking");
        register(Enchantment.PROTECTION_ENVIRONMENTAL, "Protection");
        register(Enchantment.PROTECTION_FIRE, "Fire Protection");
        register(Enchantment.PROTECTION_EXPLOSIONS, "Blast Protection");
        register(Enchantment.PROTECTION_PROJECTILE, "Projectile Protection");
        register(Enchantment.PROTECTION_FALL, "Feather Falling");
        register(Enchantment.THORNS, "Thorns");
        register(Enchantment.OXYGEN, "Respiration");
        register(Enchantment.WATER_WORKER, "Aqua Affinity");
        register(Enchantment.DEPTH_STRIDER, "Depth Strider");
        register(Enchantment.LOOT_BONUS_MOBS, "Looting");
        register(Enchantment.LOOT_BONUS_BLOCKS, "Fortune");
        register(Enchantment.KNOCKBACK, "Knockback");
        register(Enchantment.FIRE_ASPECT, "Fire Aspect");
        register(Enchantment.ARROW_DAMAGE, "Power");
        register(Enchantment.ARROW_KNOCKBACK, "Punch");
        register(Enchantment.ARROW_FIRE, "Flame");
        register(Enchantment.ARROW_INFINITE, "Infinity");
        register(Enchantment.DIG_SPEED, "Efficiency");
        register(Enchantment.SILK_TOUCH, "Silk Touch");
        register(Enchantment.LURE, "Lure");
        register(Enchantment.LUCK, "Luck of the Sea");
    }

    private static void register(Enchantment enchantment, String display) {
        if (enchantment != null && display != null) {
            DISPLAY_NAMES.put(enchantment, display);
        }
    }

    public static ItemStack setDecimalLevel(ItemStack item, Enchantment enchantment, double level) {
        if (item == null || enchantment == null) {
            return item;
        }

        net.minecraft.server.v1_8_R3.ItemStack nms = CraftItemStack.asNMSCopy(item);
        if (nms == null) {
            return item;
        }

        NBTTagCompound tag = nms.hasTag() ? nms.getTag() : new NBTTagCompound();
        NBTTagCompound decimals = tag.hasKey(TAG_DECIMALS) ? tag.getCompound(TAG_DECIMALS) : new NBTTagCompound();

        boolean fractional = !isWhole(level);
        if (level <= 0) {
            decimals.remove(enchantment.getName());
        } else if (fractional) {
            decimals.setDouble(enchantment.getName(), level);
        } else {
            decimals.remove(enchantment.getName());
        }

        if (decimals.c().isEmpty()) {
            tag.remove(TAG_DECIMALS);
        } else {
            tag.set(TAG_DECIMALS, decimals);
        }

        nms.setTag(tag);
        ItemStack updated = CraftItemStack.asBukkitCopy(nms);
        updateLore(updated);
        return updated;
    }

    public static OptionalDouble getDecimalLevel(ItemStack item, Enchantment enchantment) {
        if (item == null || enchantment == null) {
            return OptionalDouble.empty();
        }

        net.minecraft.server.v1_8_R3.ItemStack nms = CraftItemStack.asNMSCopy(item);
        if (nms == null || !nms.hasTag()) {
            return OptionalDouble.empty();
        }

        NBTTagCompound tag = nms.getTag();
        if (!tag.hasKey(TAG_DECIMALS)) {
            return OptionalDouble.empty();
        }

        NBTTagCompound decimals = tag.getCompound(TAG_DECIMALS);
        if (!decimals.hasKey(enchantment.getName())) {
            return OptionalDouble.empty();
        }

        return OptionalDouble.of(decimals.getDouble(enchantment.getName()));
    }

    public static Map<Enchantment, Double> getDecimalLevels(ItemStack item) {
        Map<Enchantment, Double> map = new LinkedHashMap<>();

        if (item == null) {
            return map;
        }

        net.minecraft.server.v1_8_R3.ItemStack nms = CraftItemStack.asNMSCopy(item);
        if (nms == null || !nms.hasTag()) {
            return map;
        }

        NBTTagCompound tag = nms.getTag();
        if (!tag.hasKey(TAG_DECIMALS)) {
            return map;
        }

        NBTTagCompound decimals = tag.getCompound(TAG_DECIMALS);
        Set<String> keys = decimals.c();
        for (String key : keys) {
            Enchantment enchantment = Enchantment.getByName(key);
            if (enchantment == null) continue;
            map.put(enchantment, decimals.getDouble(key));
        }

        return map;
    }

    public static void updateLore(ItemStack item) {
        if (item == null) return;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;

        List<String> originalLore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
        originalLore.removeIf(line -> line != null && line.startsWith(LORE_MARKER));

        Map<Enchantment, Integer> enchants = item.getEnchantments();
        Map<Enchantment, Double> decimals = getDecimalLevels(item);

        if (decimals.isEmpty()) {
            meta.setLore(originalLore.isEmpty() ? null : originalLore);
            meta.removeItemFlags(ItemFlag.HIDE_ENCHANTS);
            item.setItemMeta(meta);
            return;
        }

        List<String> enchantLore = new ArrayList<>();
        enchants.keySet().stream()
                .sorted(Comparator.comparing(DecimalEnchantUtil::getDisplayName))
                .forEach(enchantment -> {
                    double level = decimals.getOrDefault(enchantment, (double) enchants.get(enchantment));
                    String formattedLevel = isWhole(level)
                            ? toRoman((int) Math.round(level))
                            : DECIMAL_FORMAT.format(level);
                    enchantLore.add(LORE_MARKER + ChatColor.GRAY + getDisplayName(enchantment) + " " + formattedLevel);
                });

        List<String> combined = new ArrayList<>(enchantLore);
        combined.addAll(originalLore);
        meta.setLore(combined);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        item.setItemMeta(meta);
    }

    private static boolean isWhole(double value) {
        return Math.abs(value - Math.round(value)) < 1.0E-6;
    }

    private static String getDisplayName(Enchantment enchantment) {
        if (DISPLAY_NAMES.containsKey(enchantment)) {
            return DISPLAY_NAMES.get(enchantment);
        }
        return formatFallback(enchantment);
    }

    private static String formatFallback(Enchantment enchantment) {
        String raw = enchantment.getName().toLowerCase(Locale.ENGLISH).replace('_', ' ');
        String[] parts = raw.split(" ");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            builder.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                builder.append(part.substring(1));
            }
            builder.append(' ');
        }
        return builder.toString().trim();
    }

    private static String toRoman(int number) {
        if (number <= 0) return "I";
        int[] values = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] numerals = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        StringBuilder builder = new StringBuilder();
        int remaining = number;
        for (int i = 0; i < values.length; i++) {
            while (remaining >= values[i]) {
                builder.append(numerals[i]);
                remaining -= values[i];
            }
        }
        return builder.toString();
    }
}
