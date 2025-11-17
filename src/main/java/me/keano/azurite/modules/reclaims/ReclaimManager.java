package me.keano.azurite.modules.reclaims;

import me.keano.azurite.HCF;
import me.keano.azurite.modules.framework.Manager;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Copyright (c) 2023. Keano
 * Use or redistribution of source or file is
 * only permitted if given explicit permission.
 */
public class ReclaimManager extends Manager {

    private final List<Reclaim> reclaims;
    private final List<Reclaim> daily;

    public ReclaimManager(HCF instance) {
        super(instance);
        this.reclaims = new ArrayList<>();
        this.daily = new ArrayList<>();
        this.load();
    }

    @Override
    public void reload() {
        reclaims.clear();
        daily.clear();
        this.load();
    }

    private void load() {
        for (String key : getReclaimsConfig().getConfigurationSection("RECLAIMS").getKeys(false)) {
            String base = "RECLAIMS." + key + ".";
            List<String> commands = getReclaimsConfig().contains(base + "COMMANDS") ?
                    getReclaimsConfig().getStringList(base + "COMMANDS") : null;

            List<ItemStack> items = null;
            if (getReclaimsConfig().contains(base + "ITEMS")) {
                List<?> raw = getReclaimsConfig().getList(base + "ITEMS");
                if (raw != null) {
                    items = new ArrayList<>();
                    for (Object o : raw) {
                        if (o instanceof ItemStack) {
                            ItemStack it = (ItemStack) o;
                            if (it != null && it.getType() != Material.AIR) items.add(it);
                        }
                    }
                    if (items.isEmpty()) items = null;
                }
            }

            Reclaim reclaim = new Reclaim(
                    key,
                    commands,
                    items,
                    getReclaimsConfig().getInt(base + "PRIORITY"),
                    false
            );

            reclaims.add(reclaim);
        }

        for (String key : getReclaimsConfig().getConfigurationSection("DAILY").getKeys(false)) {
            String base = "DAILY." + key + ".";
            List<String> commands = getReclaimsConfig().contains(base + "COMMANDS") ?
                    getReclaimsConfig().getStringList(base + "COMMANDS") : null;

            List<ItemStack> items = null;
            if (getReclaimsConfig().contains(base + "ITEMS")) {
                List<?> raw = getReclaimsConfig().getList(base + "ITEMS");
                if (raw != null) {
                    items = new ArrayList<>();
                    for (Object o : raw) {
                        if (o instanceof ItemStack) {
                            ItemStack it = (ItemStack) o;
                            if (it != null && it.getType() != Material.AIR) items.add(it);
                        }
                    }
                    if (items.isEmpty()) items = null;
                }
            }

            Reclaim reclaim = new Reclaim(
                    key,
                    commands,
                    items,
                    getReclaimsConfig().getInt(base + "PRIORITY"),
                    true
            );

            daily.add(reclaim);
        }
    }

    public Reclaim getReclaim(Player player) {
        Reclaim highestPriority = null;

        for (Reclaim reclaim : reclaims) {
            if (player.hasPermission(reclaim.getPermission())) {
                if (highestPriority == null || reclaim.getPriority() > highestPriority.getPriority()) {
                    highestPriority = reclaim;
                }
            }
        }

        return highestPriority;
    }

    public Reclaim getDaily(Player player) {
        Reclaim highestPriority = null;

        for (Reclaim reclaim : daily) {
            if (player.hasPermission(reclaim.getPermission())) {
                if (highestPriority == null || reclaim.getPriority() > highestPriority.getPriority()) {
                    highestPriority = reclaim;
                }
            }
        }

        return highestPriority;
    }
}
