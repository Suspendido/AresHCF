package me.keano.azurite.modules.listeners.type;

import me.keano.azurite.modules.framework.Module;
import me.keano.azurite.modules.listeners.ListenerManager;
import me.keano.azurite.utils.DecimalEnchantUtil;
import me.keano.azurite.utils.Utils;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;

import java.util.EnumSet;
import java.util.OptionalDouble;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/9/2025
 * Project: Ares
 */

public class DecimalEnchantListener extends Module<ListenerManager> {

    private static final EnumSet<EntityType> UNDEAD = EnumSet.of(
            EntityType.SKELETON,
            EntityType.ZOMBIE,
            EntityType.PIG_ZOMBIE,
            EntityType.WITHER
    );
    private static final EnumSet<EntityType> ARTHROPODS = EnumSet.of(
            EntityType.SPIDER,
            EntityType.CAVE_SPIDER,
            EntityType.SILVERFISH,
            EntityType.ENDERMITE
    );

    public DecimalEnchantListener(ListenerManager manager) {
        super(manager);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        Player attacker = Utils.getDamager(event.getDamager());
        if (attacker == null) {
            return;
        }

        ItemStack inHand = attacker.getItemInHand();
        if (inHand == null) {
            return;
        }

        double bonus = 0D;
        bonus += getSharpnessBonus(inHand);
        bonus += getSmiteBonus(event.getEntity(), inHand);
        bonus += getBaneBonus(event.getEntity(), inHand);

        if (bonus > 0D) {
            event.setDamage(event.getDamage() + bonus);
        }
    }

    private double getSharpnessBonus(ItemStack itemStack) {
        return computeDifference(itemStack, Enchantment.DAMAGE_ALL, fractional -> fractional);
    }

    private double getSmiteBonus(Entity target, ItemStack itemStack) {
        if (!isUndead(target)) {
            return 0D;
        }
        return computeDifference(itemStack, Enchantment.DAMAGE_UNDEAD, fractional -> fractional * 2.5D);
    }

    private double getBaneBonus(Entity target, ItemStack itemStack) {
        if (!isArthropod(target)) {
            return 0D;
        }
        return computeDifference(itemStack, Enchantment.DAMAGE_ARTHROPODS, fractional -> fractional * 2.5D);
    }

    private double computeDifference(ItemStack itemStack, Enchantment enchantment, DamageFormula formula) {
        int appliedLevel = itemStack.getEnchantmentLevel(enchantment);
        OptionalDouble stored = DecimalEnchantUtil.getDecimalLevel(itemStack, enchantment);
        double decimalLevel = stored.orElse(appliedLevel);
        if (decimalLevel <= 0) {
            return 0D;
        }
        double fractional = decimalLevel - appliedLevel;
        if (fractional <= 0) {
            return 0D;
        }
        double diff = formula.calculate(fractional);
        return diff > 0D ? diff : 0D;
    }

    private boolean isUndead(Entity entity) {
        return entity instanceof LivingEntity && UNDEAD.contains(entity.getType());
    }

    private boolean isArthropod(Entity entity) {
        return entity instanceof LivingEntity && ARTHROPODS.contains(entity.getType());
    }

    @FunctionalInterface
    private interface DamageFormula {
        double calculate(double fractionalLevel);
    }
}
