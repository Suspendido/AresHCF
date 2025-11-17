package me.keano.azurite.modules.afkpool;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/10/2025
 * Project: Ares
 */

public class AfkPoolRegion {

    private final String worldName;
    private final double minX;
    private final double minY;
    private final double minZ;
    private final double maxX;
    private final double maxY;
    private final double maxZ;

    public AfkPoolRegion(String worldName, Location pos1, Location pos2) {
        this.worldName = worldName;
        this.minX = Math.min(pos1.getX(), pos2.getX());
        this.minY = Math.min(pos1.getY(), pos2.getY());
        this.minZ = Math.min(pos1.getZ(), pos2.getZ());
        this.maxX = Math.max(pos1.getX(), pos2.getX());
        this.maxY = Math.max(pos1.getY(), pos2.getY());
        this.maxZ = Math.max(pos1.getZ(), pos2.getZ());
    }

    public AfkPoolRegion(String worldName, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        this.worldName = worldName;
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
    }

    public boolean contains(Location location) {
        if (location == null || location.getWorld() == null) return false;
        if (!location.getWorld().getName().equalsIgnoreCase(worldName)) return false;
        double x = location.getX();
        double y = location.getY();
        double z = location.getZ();
        return x >= minX && x <= maxX
                && y >= minY && y <= maxY
                && z >= minZ && z <= maxZ;
    }

    public void save(ConfigurationSection section) {
        section.set("world", worldName);
        section.set("pos1.x", minX);
        section.set("pos1.y", minY);
        section.set("pos1.z", minZ);
        section.set("pos2.x", maxX);
        section.set("pos2.y", maxY);
        section.set("pos2.z", maxZ);
    }

    public static AfkPoolRegion fromConfig(ConfigurationSection section) {
        if (section == null) return null;
        String world = section.getString("world");
        if (world == null || world.isEmpty()) return null;
        double x1 = section.getDouble("pos1.x");
        double y1 = section.getDouble("pos1.y");
        double z1 = section.getDouble("pos1.z");
        double x2 = section.getDouble("pos2.x");
        double y2 = section.getDouble("pos2.y");
        double z2 = section.getDouble("pos2.z");
        return new AfkPoolRegion(world, x1, y1, z1, x2, y2, z2);
    }

    public World getWorld() {
        return worldName == null ? null : Bukkit.getWorld(worldName);
    }
}
