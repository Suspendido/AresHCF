package me.keano.azurite.modules.balloons.handler;

import me.keano.azurite.modules.balloons.Balloon;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 27/9/2025
 * Project: Ares
 */

public class BalloonHandler {

    public void applyEffects(Player player, Balloon balloon) {
        for (java.util.Map.Entry<PotionEffectType, Integer> entry : balloon.getEffects().entrySet()) {
            PotionEffectType type = entry.getKey();
            int amplifier = Math.max(0, entry.getValue());
            if (type == null) continue;
            PotionEffect effect = new PotionEffect(type, Integer.MAX_VALUE, amplifier, true, false);
            player.addPotionEffect(effect, true);
        }
    }

    public void removeEffects(Player player, Balloon balloon) {
        for (PotionEffectType type : balloon.getEffects().keySet()) {
            if (type == null) continue;
            player.removePotionEffect(type);
        }
    }
}

