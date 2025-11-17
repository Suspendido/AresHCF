package me.keano.azurite.modules.hooks.tags.type;

import me.keano.azurite.modules.hooks.tags.Tag;
import org.bukkit.entity.Player;
import xyz.refinedev.phoenix.Phoenix;
import xyz.refinedev.phoenix.profile.IProfile;
import xyz.refinedev.phoenix.profile.tag.ITag;

/**
 * Copyright (c) 2023. Keano
 * Use or redistribution of source or file is
 * only permitted if given explicit permission.
 */
public class PhoenixTag implements Tag {

    @Override
    public String getTag(Player player) {
        IProfile profile = Phoenix.getInstance().getProfileHandler().getProfile(player.getUniqueId());
        ITag tag = profile != null ? profile.getTag() : null;
        return tag != null ? tag.getPrefix() : "";
    }
}
