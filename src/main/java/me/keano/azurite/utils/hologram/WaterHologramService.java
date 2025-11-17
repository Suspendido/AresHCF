package me.keano.azurite.utils.hologram;

import me.keano.azurite.utils.CC;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

public final class WaterHologramService {

    private final Object apiInstance;
    private final Method builderMethod;
    private final Method spawnForAllMethod;
    private final Method removeMethod;
    private final Method createTextLineMethod;
    private final Method updateTextMethod;
    private final boolean available;

    public WaterHologramService(JavaPlugin plugin) {
        Object api = null;
        Method builder = null;
        Method spawnAll = null;
        Method remove = null;
        Method createLine = null;
        Method updateText = null;

        try {
            Class<?> apiClass = Class.forName("dev.dani.waterhologram.api.HologramAPI");
            Method getMethod = apiClass.getMethod("get", JavaPlugin.class);
            api = getMethod.invoke(null, plugin);
            builder = apiClass.getMethod("builder", Location.class);
            spawnAll = findMethod(apiClass, "spawnForAll", 1);
            remove = findMethod(apiClass, "removeHologram", 1);
            createLine = apiClass.getMethod("createTextLine", String.class);
            updateText = findMethod(apiClass, "updateText", 3);
        } catch (Throwable ignored) {
        }

        this.apiInstance = api;
        this.builderMethod = builder;
        this.spawnForAllMethod = spawnAll;
        this.removeMethod = remove;
        this.createTextLineMethod = createLine;
        this.updateTextMethod = updateText;
        this.available = apiInstance != null && builderMethod != null;
    }

    public boolean isAvailable() {
        return available;
    }

    public Object create(Location location, List<String> lines) {
        if (!available) return null;

        try {
            Object builder = builderMethod.invoke(apiInstance, location);
            if (builder == null) return null;

            Class<?> builderClass = builder.getClass();
            Method setTextLines = findMethod(builderClass, "setTextLines", 1);
            List<String> colored = new ArrayList<>();
            for (String line : lines) {
                colored.add(CC.t(line));
            }

            if (setTextLines != null) {
                setTextLines.invoke(builder, colored);
            } else {
                Method addTextLine = findMethod(builderClass, "addTextLine", 1);
                if (addTextLine != null) {
                    for (String line : colored) {
                        addTextLine.invoke(builder, line);
                    }
                }
            }

            Method create = findMethod(builderClass, "create", 0);
            if (create == null) {
                create = findMethod(builderClass, "build", 0);
            }
            if (create == null) {
                return null;
            }

            return create.invoke(builder);

        } catch (Throwable ignored) {
            return null;
        }
    }

    public void spawnForAll(Object hologram) {
        if (!available || hologram == null) return;
        if (spawnForAllMethod != null) {
            try {
                spawnForAllMethod.invoke(apiInstance, hologram);
                return;
            } catch (Throwable ignored) {
            }
        }
        invokeHologramMethod(hologram, "respawnAll");
    }

    public void spawnForPlayer(Object hologram, Player player) {
        if (!available || hologram == null || player == null) return;
        invokeHologramMethod(hologram, "spawn", player);
    }

    public Object updateForAll(Object hologram, Location location, List<String> lines) {
        if (!available) return hologram;
        if (hologram == null) {
            Object created = create(location, lines);
            if (created != null) {
                spawnForAll(created);
            }
            return created;
        }

        if (tryUpdate(hologram, location, lines, null, false)) {
            return hologram;
        }

        remove(hologram);
        Object created = create(location, lines);
        if (created != null) {
            spawnForAll(created);
        }
        return created;
    }

    public Object updateForPlayer(Object hologram, Location location, List<String> lines, Player player) {
        if (!available || hologram == null || player == null) return hologram;
        tryUpdate(hologram, location, lines, player, true);
        return hologram;
    }

    public void remove(Object hologram) {
        if (hologram == null) return;
        boolean removed = false;
        if (removeMethod != null) {
            try {
                removeMethod.invoke(apiInstance, hologram);
                removed = true;
            } catch (Throwable ignored) {
            }
        }
        if (!removed) {
            removed |= invokeHologramMethod(hologram, "delete");
            removed |= invokeHologramMethod(hologram, "remove");
            removed |= invokeHologramMethod(hologram, "removeAll");
            removed |= invokeHologramMethod(hologram, "despawnAll");
        }
    }

    private boolean tryUpdate(Object hologram, Location location, List<String> lines, Player player, boolean personal) {
        if (hologram == null) return false;
        boolean locationUpdated = invokeHologramMethod(hologram, "setLocation", location)
                || invokeHologramMethod(hologram, "teleport", location)
                || invokeHologramMethod(hologram, "move", location);
        boolean linesUpdated = setLines(hologram, lines);
        boolean respawned;
        if (personal) {
            respawned = player != null && (invokeHologramMethod(hologram, "respawn", player)
                    || invokeHologramMethod(hologram, "spawn", player));
        } else {
            respawned = invokeHologramMethod(hologram, "respawnAll")
                    || invokeHologramMethod(hologram, "refresh")
                    || invokeHologramMethod(hologram, "update");
        }
        return locationUpdated && linesUpdated && respawned;
    }

    private boolean setLines(Object hologram, List<String> lines) {
        if (hologram == null || lines == null) return false;

        List<String> colored = new ArrayList<>(lines.size());
        for (String line : lines) {
            colored.add(CC.t(line));
        }

        List<Object> lineObjects = new ArrayList<>();
        if (createTextLineMethod != null) {
            for (String coloredLine : colored) {
                try {
                    lineObjects.add(createTextLineMethod.invoke(apiInstance, coloredLine));
                } catch (Throwable ignored) {
                }
            }
        }

        if (invokeLineSetter(hologram, "setLines", lineObjects, colored)) return true;
        if (invokeLineSetter(hologram, "setTextLines", lineObjects, colored)) return true;

        if (updateLinesViaApi(hologram, colored)) return true;

        invokeHologramMethod(hologram, "clearLines");
        invokeHologramMethod(hologram, "resetLines");
        Method appendLine = findMethod(hologram.getClass(), "appendLine", 1);
        if (appendLine != null) {
            return appendLines(appendLine, hologram, !lineObjects.isEmpty() ? lineObjects : new ArrayList<>(colored));
        }

        return false;
    }

    private boolean invokeLineSetter(Object hologram, String methodName, List<Object> lineObjects, List<String> colored) {
        Method method = findMethod(hologram.getClass(), methodName, 1);
        if (method == null) return false;

        if (!lineObjects.isEmpty()) {
            try {
                method.invoke(hologram, lineObjects);
                return true;
            } catch (Throwable ignored) {
            }
        }

        try {
            method.invoke(hologram, colored);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean updateLinesViaApi(Object hologram, List<String> colored) {
        if (updateTextMethod == null) return false;
        boolean success = true;
        for (int i = 0; i < colored.size(); i++) {
            try {
                updateTextMethod.invoke(apiInstance, hologram, i, colored.get(i));
            } catch (Throwable ignored) {
                success = false;
                break;
            }
        }
        return success;
    }

    private boolean appendLines(Method appendMethod, Object hologram, List<?> lines) {
        boolean appended = false;
        for (Object line : lines) {
            try {
                appendMethod.invoke(hologram, line);
                appended = true;
            } catch (Throwable ignored) {
            }
        }
        return appended;
    }

    private boolean invokeHologramMethod(Object hologram, String name, Object... params) {
        if (hologram == null) return false;
        Method method = findMatchingMethod(hologram.getClass(), name, params);
        if (method == null) return false;
        try {
            method.invoke(hologram, params);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private Method findMethod(Class<?> clazz, String name, int paramCount) {
        for (Method method : clazz.getMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == paramCount) {
                return method;
            }
        }
        return null;
    }

    private Method findMatchingMethod(Class<?> clazz, String name, Object... params) {
        outer:
        for (Method method : clazz.getMethods()) {
            if (!method.getName().equals(name)) continue;
            if (method.getParameterCount() != params.length) continue;
            Class<?>[] types = method.getParameterTypes();
            for (int i = 0; i < types.length; i++) {
                Object param = params[i];
                if (param == null) continue;
                if (!types[i].isInstance(param) && !types[i].isAssignableFrom(param.getClass())) {
                    continue outer;
                }
            }
            return method;
        }
        return null;
    }
}
