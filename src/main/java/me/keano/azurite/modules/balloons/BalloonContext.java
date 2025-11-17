package me.keano.azurite.modules.balloons;

import lombok.Getter;
import lombok.Setter;
import net.minecraft.server.v1_8_R3.EntityArmorStand;

import java.util.UUID;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 27/9/2025
 * Project: Ares
 */

@Getter
public final class BalloonContext {

    private final UUID owner;
    @Setter
    private Balloon balloon;
    private EntityArmorStand anchor;
    private EntityArmorStand display;

    private double px;
    private double py;
    private double pz;

    private double vx;
    private double vy;
    private double vz;

    private int age;
    private long lastAttachTick;

    private double lastPlayerX;
    private double lastPlayerY;
    private double lastPlayerZ;

    private int stationaryTicks;
    private int afkAnimation = -1;
    private long lastAnimationSwitchTick;

    public BalloonContext(UUID owner, Balloon balloon, EntityArmorStand anchor, EntityArmorStand display) {
        this.owner = owner;
        this.balloon = balloon;
        this.anchor = anchor;
        this.display = display;
    }

    public void updateEntities(EntityArmorStand anchor, EntityArmorStand display) {
        this.anchor = anchor;
        this.display = display;
    }

    public void setPosition(double px, double py, double pz) {
        this.px = px;
        this.py = py;
        this.pz = pz;
    }

    public void setVelocity(double vx, double vy, double vz) {
        this.vx = vx;
        this.vy = vy;
        this.vz = vz;
    }

    public void addVelocity(double ax, double ay, double az) {
        this.vx += ax;
        this.vy += ay;
        this.vz += az;
    }

    public void addPosition(double dx, double dy, double dz) {
        this.px += dx;
        this.py += dy;
        this.pz += dz;
    }

    public void tickAge() {
        this.age++;
    }

    public void resetAge() {
        this.age = 0;
    }

    public void setLastAttachTick(long tick) {
        this.lastAttachTick = tick;
    }

    public void setLastPlayerPosition(double x, double y, double z) {
        this.lastPlayerX = x;
        this.lastPlayerY = y;
        this.lastPlayerZ = z;
    }

    public void incrementStationaryTicks() {
        this.stationaryTicks++;
    }

    public void resetAfkState() {
        this.stationaryTicks = 0;
        this.afkAnimation = -1;
        this.lastAnimationSwitchTick = 0L;
    }

    public void setAfkAnimation(int animation) {
        this.afkAnimation = animation;
    }

    public void markAnimationSwitch(long tick) {
        this.lastAnimationSwitchTick = tick;
    }
}
