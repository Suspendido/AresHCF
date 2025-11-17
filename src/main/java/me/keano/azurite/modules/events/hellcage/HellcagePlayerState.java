package me.keano.azurite.modules.events.hellcage;

import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.UUID;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/8/2025
 * Project: Ares
 */


@Getter
public class HellcagePlayerState {

    private final UUID uuid;
    private final ItemStack[] contents;
    private final ItemStack[] armor;
    private final Location returnLocation;
    private final double health;
    private final int food;
    private final float exp;
    private final Collection<PotionEffect> effects;
    private boolean pendingRestore;

    public HellcagePlayerState(Player player) {
        this.uuid = player.getUniqueId();
        this.contents = cloneArray(player.getInventory().getContents());
        this.armor = cloneArray(player.getInventory().getArmorContents());
        this.returnLocation = player.getLocation().clone();
        this.health = player.getHealth();
        this.food = player.getFoodLevel();
        this.exp = player.getExp();
        this.effects = new ArrayList<>(player.getActivePotionEffects());
        this.pendingRestore = true;
    }

    private ItemStack[] cloneArray(ItemStack[] source) {
        if (source == null) {
            return new ItemStack[0];
        }

        ItemStack[] copy = new ItemStack[source.length];
        for (int i = 0; i < source.length; i++) {
            ItemStack item = source[i];
            copy[i] = (item == null ? null : item.clone());
        }
        return copy;
    }

    public void restore(Player player) {
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        player.getInventory().setContents(cloneArray(contents));
        player.getInventory().setArmorContents(cloneArray(armor));
        player.setExp(exp);
        player.setFoodLevel(food);
        player.setHealth(Math.min(health, player.getMaxHealth()));
        player.teleport(returnLocation);
        player.getActivePotionEffects().forEach(effect -> player.removePotionEffect(effect.getType()));
        for (PotionEffect effect : effects) {
            player.addPotionEffect(effect);
        }
        player.updateInventory();
        pendingRestore = false;
    }

    public void tryRestoreOnline() {
        Player player = Bukkit.getPlayer(uuid);
        if (player != null && player.isOnline()) {
            restore(player);
        }
    }
}
