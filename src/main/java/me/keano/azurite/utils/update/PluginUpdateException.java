package me.keano.azurite.utils.update;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 03/11/2025
 * Project: Ares
 */

public class PluginUpdateException extends Exception {

    public PluginUpdateException(String message) {
        super(message);
    }

    public PluginUpdateException(String message, Throwable cause) {
        super(message, cause);
    }
}
