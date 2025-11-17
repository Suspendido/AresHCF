package me.keano.azurite.modules.afkpool;

import org.bukkit.Location;

public class AfkPoolSelection {

    private Location pos1;
    private Location pos2;

    public void setPos1(Location location) {
        this.pos1 = location == null ? null : location.clone();
    }

    public void setPos2(Location location) {
        this.pos2 = location == null ? null : location.clone();
    }

    public Location getPos1() {
        return pos1;
    }

    public Location getPos2() {
        return pos2;
    }

    public boolean isComplete() {
        return pos1 != null && pos2 != null && pos1.getWorld() != null && pos1.getWorld().equals(pos2.getWorld());
    }
}
