package me.keano.azurite.modules.ability.type;

import me.keano.azurite.modules.ability.Ability;
import me.keano.azurite.modules.ability.AbilityManager;
import me.keano.azurite.modules.ability.extra.AbilityUseType;
import me.keano.azurite.utils.Serializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Copyright (c) 2025. Peruphobiaa
 * Use or redistribution of source or file is
 * only permitted if given explicit permission.
 */
public class ResistanceAbility extends Ability {

    private final List<PotionEffect> effects;
    private final int radius;

    public ResistanceAbility(AbilityManager manager) {
        super(
                manager,
                AbilityUseType.INTERACT,
                "Resistance"
        );
        this.effects = getAbilitiesConfig().getStringList("TYPES.RESISTANCE.EFFECTS")
                .stream()
                .map(Serializer::getEffect)
                .collect(Collectors.toList());
        this.radius = getAbilitiesConfig().getInt("TYPES.RESISTANCE.RADIUS", 5);
    }

    @Override
    public void onClick(Player player) {
        if (cannotUse(player)) return;
        if (hasCooldown(player)) return;

        takeItem(player);
        applyCooldown(player);

        var teamManager = getInstance().getTeamManager();
        var playerTeam = teamManager.getByPlayer(player.getUniqueId());
        var classManager = getInstance().getClassManager();


        for (PotionEffect effect : effects) {
            classManager.addEffect(player, effect);
        }


        for (Entity entity : player.getNearbyEntities(radius, radius, radius)) {
            if (!(entity instanceof Player)) continue;

            Player other = (Player) entity;

            if (other == player) continue;
            if (teamManager.canHit(player, other, false)) continue;
            if (playerTeam != null && playerTeam.getPlayers().contains(other.getUniqueId())) {
                for (PotionEffect effect : effects) {
                    classManager.addEffect(other, effect);
                }
            }
        }

        for (String s : getLanguageConfig().getStringList("ABILITIES.RESISTANCE.USED")) {
            player.sendMessage(s);
        }
    }
}