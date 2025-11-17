package me.keano.azurite.modules.hooks.ranks.type;

import me.keano.azurite.modules.hooks.ranks.Rank;
import org.bukkit.entity.Player;
import xyz.refinedev.phoenix.Phoenix;
import xyz.refinedev.phoenix.profile.IProfile;
import xyz.refinedev.phoenix.rank.IRank;

/**
 * Copyright (c) 2023. Keano
 * Use or redistribution of source or file is
 * only permitted if given explicit permission.
 */
public class PhoenixRank implements Rank {

    @Override
    public String getRankName(Player player) {
        IProfile profile = Phoenix.getInstance().getProfileHandler().getProfile(player.getUniqueId());
        IRank rank = profile != null ? profile.getHighestRank() : null;
        return rank != null ? rank.getName() : "";
    }

    @Override
    public String getRankPrefix(Player player) {
        IProfile profile = Phoenix.getInstance().getProfileHandler().getProfile(player.getUniqueId());
        IRank rank = profile != null ? profile.getHighestRank() : null;
        return rank != null ? rank.getPrefix() : "";
    }

    @Override
    public String getRankSuffix(Player player) {
        IProfile profile = Phoenix.getInstance().getProfileHandler().getProfile(player.getUniqueId());
        IRank rank = profile != null ? profile.getHighestRank() : null;
        return rank != null ? rank.getSuffix() : "";
    }

    @Override
    public String getRankColor(Player player) {
        IProfile profile = Phoenix.getInstance().getProfileHandler().getProfile(player.getUniqueId());
        IRank rank = profile != null ? profile.getHighestRank() : null;
        return rank != null ? rank.getColor() : "";
    }
}
