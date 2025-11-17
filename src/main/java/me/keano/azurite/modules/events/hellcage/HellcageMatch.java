package me.keano.azurite.modules.events.hellcage;

import lombok.Getter;
import me.keano.azurite.modules.teams.type.PlayerTeam;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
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
public class HellcageMatch {

    private final PlayerTeam teamOne;
    private final PlayerTeam teamTwo;
    private final Set<UUID> teamOnePlayers;
    private final Set<UUID> teamTwoPlayers;
    private final Map<UUID, HellcagePlayerState> states;
    private final long startedAt;

    public HellcageMatch(PlayerTeam teamOne, PlayerTeam teamTwo) {
        this.teamOne = teamOne;
        this.teamTwo = teamTwo;
        this.teamOnePlayers = new HashSet<>();
        this.teamTwoPlayers = new HashSet<>();
        this.states = new HashMap<>();
        this.startedAt = System.currentTimeMillis();
    }

    public boolean isParticipant(UUID uuid) {
        return teamOnePlayers.contains(uuid) || teamTwoPlayers.contains(uuid);
    }

    public PlayerTeam getTeam(UUID uuid) {
        if (teamOnePlayers.contains(uuid)) {
            return teamOne;
        }
        if (teamTwoPlayers.contains(uuid)) {
            return teamTwo;
        }
        return null;
    }

    public Set<UUID> getAliveFor(PlayerTeam team) {
        if (teamOne.getUniqueID().equals(team.getUniqueID())) {
            return teamOnePlayers;
        }
        return teamTwoPlayers;
    }

    public PlayerTeam getOpponent(PlayerTeam team) {
        return teamOne.getUniqueID().equals(team.getUniqueID()) ? teamTwo : teamOne;
    }
}
