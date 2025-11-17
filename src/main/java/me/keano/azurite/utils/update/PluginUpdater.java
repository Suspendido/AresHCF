package me.keano.azurite.utils.update;

import me.keano.azurite.HCF;
import me.keano.azurite.modules.storage.Storage;
import me.keano.azurite.utils.ReflectionUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.PluginIdentifiableCommand;
import org.bukkit.command.SimpleCommandMap;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.SimplePluginManager;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 03/11/2025
 * Project: Ares
 */

public final class PluginUpdater {

    private static final String UPDATES_DIRECTORY = "updates";

    private static final java.lang.reflect.Field PLUGINS_FIELD =
            ReflectionUtils.accessField(SimplePluginManager.class, "plugins");
    private static final java.lang.reflect.Field LOOKUP_NAMES_FIELD =
            ReflectionUtils.accessField(SimplePluginManager.class, "lookupNames");
    private static final java.lang.reflect.Field COMMAND_MAP_FIELD =
            ReflectionUtils.accessField(SimplePluginManager.class, "commandMap");
    private static final java.lang.reflect.Field KNOWN_COMMANDS_FIELD =
            ReflectionUtils.accessField(SimpleCommandMap.class, "knownCommands");

    private PluginUpdater() {
    }

    public static void update(HCF plugin) throws PluginUpdateException {
        SimplePluginManager pluginManager = castPluginManager();
        PluginSnapshot snapshot = PluginSnapshot.capture(plugin);

        File currentJar = resolvePluginFile(plugin);
        File updateJar = resolveUpdateJar(currentJar);

        if (!updateJar.exists()) {
            throw new PluginUpdateException("Updated file not found: " + updateJar.getAbsolutePath());
        }

        Path currentPath = currentJar.toPath();
        Path updatePath = updateJar.toPath();
        Path backupPath = currentPath.resolveSibling(createBackupName(currentJar));

        Storage storage = plugin.getStorageManager().getStorage();
        storage.saveTeams();
        storage.saveUsers();
        storage.saveTimers();

        plugin.getLogger().info("[Update] Saving a backup and stopping running instances...");

        PluginDescriptionFile description = plugin.getDescription();
        pluginManager.disablePlugin(plugin);
        unregisterPlugin(pluginManager, plugin);
        closeClassLoader(plugin);

        try {
            Files.copy(currentPath, backupPath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new PluginUpdateException("Could not create a security backup.", ex);
        }

        boolean success = false;
        HCF reloadedInstance = null;

        try {
            if (!currentPath.equals(updatePath)) {
                Files.copy(updatePath, currentPath, StandardCopyOption.REPLACE_EXISTING);
            }

            Plugin loadedPlugin = pluginManager.loadPlugin(currentJar);
            validatePluginName(description, loadedPlugin);

            pluginManager.enablePlugin(loadedPlugin);

            if (!(loadedPlugin instanceof HCF)) {
                throw new PluginUpdateException("The new JAR file does not contain the expected main HCF class.");
            }

            reloadedInstance = (HCF) loadedPlugin;
            snapshot.restore(reloadedInstance);

            plugin.getLogger().info("[Update] Memory restored successfully.");
            success = true;

        } catch (Exception ex) {
            rollback(pluginManager, currentJar, backupPath, snapshot, ex);
            throw new PluginUpdateException("The update failed. The previous version has been restored.", ex);

        } finally {
            cleanupArtifacts(updatePath, backupPath, success);
        }

        if (reloadedInstance != null) {
            try {
                Files.deleteIfExists(updatePath);
            } catch (IOException ignored) {
            }
        }
    }

    private static SimplePluginManager castPluginManager() throws PluginUpdateException {
        if (Bukkit.getPluginManager() instanceof SimplePluginManager) {
            return (SimplePluginManager) Bukkit.getPluginManager();
        }

        throw new PluginUpdateException("The active PluginManager is not a SimplePluginManager, cannot continue.");
    }

    private static File resolvePluginFile(HCF plugin) throws PluginUpdateException {
        try {
            return new File(plugin.getClass().getProtectionDomain().getCodeSource().getLocation().toURI());

        } catch (URISyntaxException ex) {
            throw new PluginUpdateException("Failed to resolve the current jar path.", ex);
        }
    }

    private static File resolveUpdateJar(File currentJar) {
        File updatesDir = new File(currentJar.getParentFile(), UPDATES_DIRECTORY);
        if (!updatesDir.exists()) {
            updatesDir.mkdirs();
        }

        return new File(updatesDir, currentJar.getName());
    }

    private static String createBackupName(File currentJar) {
        String name = currentJar.getName();
        int extensionIndex = name.lastIndexOf('.');
        String baseName = (extensionIndex == -1 ? name : name.substring(0, extensionIndex));
        return baseName + "-backup-" + System.currentTimeMillis() + ".jar";
    }

    private static void unregisterPlugin(SimplePluginManager pluginManager, Plugin plugin) throws PluginUpdateException {
        try {
            List<Plugin> plugins = ReflectionUtils.fetch(PLUGINS_FIELD, pluginManager);
            plugins.remove(plugin);

            Map<String, Plugin> lookupNames = ReflectionUtils.fetch(LOOKUP_NAMES_FIELD, pluginManager);
            lookupNames.values().removeIf(value -> value == plugin);

            SimpleCommandMap commandMap = ReflectionUtils.fetch(COMMAND_MAP_FIELD, pluginManager);

            if (commandMap != null) {
                Map<String, Command> knownCommands = ReflectionUtils.fetch(KNOWN_COMMANDS_FIELD, commandMap);

                if (knownCommands != null) {
                    knownCommands.entrySet().removeIf(entry -> {
                        Command command = entry.getValue();
                        if (command instanceof PluginIdentifiableCommand) {
                            return ((PluginIdentifiableCommand) command).getPlugin() == plugin;
                        }
                        return false;
                    });
                }
            }

        } catch (Exception ex) {
            throw new PluginUpdateException("Failed to clean up PluginManager registration.", ex);
        }
    }

    private static void closeClassLoader(Plugin plugin) {
        ClassLoader classLoader = plugin.getClass().getClassLoader();

        if (classLoader instanceof URLClassLoader) {
            try {
                ((URLClassLoader) classLoader).close();
            } catch (IOException ignored) {
            }
        }
    }

    private static void rollback(SimplePluginManager pluginManager, File currentJar, Path backupPath,
                                 PluginSnapshot snapshot, Exception originalCause) throws PluginUpdateException {
        try {
            if (Files.exists(backupPath)) {
                Files.copy(backupPath, currentJar.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }

            Plugin fallback = pluginManager.loadPlugin(currentJar);
            pluginManager.enablePlugin(fallback);

            if (fallback instanceof HCF) {
                snapshot.restore((HCF) fallback);
            }

        } catch (Exception rollbackFailure) {
            throw new PluginUpdateException("Error restoring the plugin after update failure.", originalCause);
        }
    }

    private static void cleanupArtifacts(Path updatePath, Path backupPath, boolean success) {
        if (success) {
            try {
                Files.deleteIfExists(backupPath);
            } catch (IOException ignored) {
            }
        }
    }

    private static void validatePluginName(PluginDescriptionFile previousDescription, Plugin loadedPlugin)
            throws PluginUpdateException {
        if (!loadedPlugin.getName().equalsIgnoreCase(previousDescription.getName())) {
            throw new PluginUpdateException("The loaded plugin name (" + loadedPlugin.getName() +
                    ") does not match the original (" + previousDescription.getName() + ").");
        }
    }
}
