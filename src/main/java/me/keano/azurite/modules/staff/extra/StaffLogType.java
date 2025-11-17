package me.keano.azurite.modules.staff.extra;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 03/11/2025
 * Project: Ares
 */

@Getter
@RequiredArgsConstructor
public enum StaffLogType {

    INVENTORY_INSPECT("INVENTORY_INSPECT"),
    TELEPORT_TO_PLAYER("TELEPORT_TO_PLAYER"),
    TELEPORT_PLAYER_TO_SELF("TELEPORT_PLAYER_TO_SELF"),
    TELEPORT_PLAYER_TO_PLAYER("TELEPORT_PLAYER_TO_PLAYER"),
    TELEPORT_PLAYER_TO_COORDS("TELEPORT_PLAYER_TO_COORDS"),
    TELEPORT_COORDS("TELEPORT_COORDS"),
    COMBAT_TELEPORT("COMBAT_TELEPORT"),
    RANDOM_TELEPORT("RANDOM_TELEPORT"),
    GAMEMODE_CHANGE("GAMEMODE_CHANGE"),
    MODMODE_ON("MODMODE_ON"),
    MODMODE_OFF("MODMODE_OFF"),
    VANISH_ON("VANISH_ON"),
    VANISH_OFF("VANISH_OFF"),
    HEAD_VANISH_ON("HVANISH_ON"),
    HEAD_VANISH_OFF("HVANISH_OFF"),
    FREEZE_PLAYER("FREEZE_PLAYER"),
    UNFREEZE_PLAYER("UNFREEZE_PLAYER"),
    COMMAND_EXECUTION("COMMAND_EXECUTION");

    private final String key;

    public String getAlertPath() {
        return "STAFF_LOGS." + key;
    }

    public String getDescriptionPath() {
        return "STAFF_LOG_DESCRIPTIONS." + key;
    }
}
