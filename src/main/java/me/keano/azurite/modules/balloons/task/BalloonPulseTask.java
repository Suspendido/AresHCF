package me.keano.azurite.modules.balloons.task;

import me.keano.azurite.modules.balloons.BalloonManager;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 27/9/2025
 * Project: Ares
 */

public class BalloonPulseTask extends BukkitRunnable {

    private final BalloonManager manager;

    public BalloonPulseTask(BalloonManager manager) {
        this.manager = manager;
    }

    @Override
    public void run() {
        manager.tickActiveBalloons();
    }
}
