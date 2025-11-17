package me.keano.azurite.utils.update;

import me.keano.azurite.HCF;
import me.keano.azurite.utils.extra.Cooldown;
import me.keano.azurite.utils.extra.TeamCooldown;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 03/11/2025
 * Project: Ares
 */

final class PluginSnapshot {

    private final Map<String, Map<UUID, Long>> playerCooldowns;
    private final Map<String, Map<UUID, Long>> teamCooldowns;

    private PluginSnapshot(Map<String, Map<UUID, Long>> playerCooldowns,
                           Map<String, Map<UUID, Long>> teamCooldowns) {
        this.playerCooldowns = playerCooldowns;
        this.teamCooldowns = teamCooldowns;
    }

    static PluginSnapshot capture(HCF plugin) {
        Map<String, Map<UUID, Long>> playerCooldowns = new HashMap<>();
        for (Cooldown cooldown : plugin.getCooldowns()) {
            playerCooldowns.put(cooldown.getIdentifier(), new HashMap<>(cooldown.getCooldowns()));
        }

        Map<String, Map<UUID, Long>> teamCooldowns = new HashMap<>();
        for (TeamCooldown cooldown : plugin.getTeamCooldowns()) {
            teamCooldowns.put(cooldown.getIdentifier(), new HashMap<>(cooldown.getCooldowns()));
        }

        return new PluginSnapshot(playerCooldowns, teamCooldowns);
    }

    void restore(HCF plugin) {
        for (Cooldown cooldown : plugin.getCooldowns()) {
            Map<UUID, Long> data = playerCooldowns.get(cooldown.getIdentifier());

            if (data == null) continue;

            cooldown.getCooldowns().clear();
            cooldown.getCooldowns().putAll(data);
        }

        for (TeamCooldown cooldown : plugin.getTeamCooldowns()) {
            Map<UUID, Long> data = teamCooldowns.get(cooldown.getIdentifier());

            if (data == null) continue;

            cooldown.getCooldowns().clear();
            cooldown.getCooldowns().putAll(data);
        }
    }
}
