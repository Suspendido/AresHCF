package me.keano.azurite.modules.npc;

import lombok.Getter;
import me.keano.azurite.HCF;
import me.keano.azurite.modules.framework.Manager;
import me.keano.azurite.modules.npc.visual.NPCLeaderboard;
import me.keano.azurite.utils.Serializer;
import me.keano.azurite.utils.configs.ConfigYML;
import org.bukkit.Location;

import java.util.HashMap;
import java.util.Map;


/**
 * This Project is property of Codenix © 2025
 * Redistribution of this Project is not allowed
 *
 * @author ricodevvv
 * Created: 09/11/2025
 * Project: Ares
 */
@Getter
public class NPCLeaderboardManager extends Manager {

    private final Map<Integer, Location> locations = new HashMap<>();
    private final ConfigYML npcsConfig;
    private NPCLeaderboard leaderboard;

    public NPCLeaderboardManager(HCF instance) {
        super(instance);
        this.npcsConfig = new ConfigYML(instance, "npcs");
        this.loadLocations();
    }

    private void loadLocations() {
        if (!npcsConfig.contains("locations") || npcsConfig.getConfigurationSection("locations") == null) {
            return;
        }
        for (String key : npcsConfig.getConfigurationSection("locations").getKeys(false)) {
            if(key == null) continue;
            String locationString = npcsConfig.getString("locations." + key);
            if (locationString == null || locationString.isEmpty() || locationString.equals("null")) continue;
            Location location = Serializer.fetchLocation(locationString);
            if (location == null) {
                getInstance().getLogger().warning("Failed to load location " + key + " for NPC leaderboard (invalid format: " + locationString + ")");
                continue;
            }
            locations.put(Integer.parseInt(key), location);
            getInstance().getLogger().info("Loaded location " + key + " for NPC leaderboard");
        }
    }

    @Override
    public void enable() {
        this.leaderboard = new NPCLeaderboard(this);
        this.leaderboard.init();
    }

    @Override
    public void disable() {
        if (leaderboard != null) {
            leaderboard.shutdown();
        }
        this.saveLocations();
    }

    public void saveLocations() {
        for (Map.Entry<Integer, Location> entry : locations.entrySet()) {
            if (entry.getValue() == null) continue;
            npcsConfig.set("locations." + entry.getKey(), Serializer.serializeLoc(entry.getValue()));
        }
        npcsConfig.save();
    }

    public Location getLocation(int id) {
        return locations.get(id);
    }
}
