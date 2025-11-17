package me.keano.azurite.modules.staff.extra;

import lombok.Getter;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 03/11/2025
 * Project: Ares
 */

@Getter
public class StaffLogEntry {

    private final StaffLogType type;
    private final String message;
    private final long createdAt;

    public StaffLogEntry(StaffLogType type, String message, long createdAt) {
        this.type = type;
        this.message = message;
        this.createdAt = createdAt;
    }
}
