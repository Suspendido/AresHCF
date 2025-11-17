package me.keano.azurite.modules.powerups;

import lombok.Getter;
import lombok.Setter;
import me.keano.azurite.HCF;
import me.keano.azurite.utils.CC;
import net.minecraft.server.v1_8_R3.ChatComponentText;
import net.minecraft.server.v1_8_R3.EnumParticle;
import net.minecraft.server.v1_8_R3.PacketPlayOutChat;
import net.minecraft.server.v1_8_R3.PacketPlayOutWorldParticles;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs Ac 2025
 * Date: 7/16/2025
 * Project: Ares
 */

@Getter
@Setter
public class PowerUpsManager {

    private final HCF plugin;
    private BukkitTask spawnTask;

    private final Map<Location, Integer> activePowerups = new HashMap<>();
    private final Map<Location, BukkitTask> auraTasks   = new HashMap<>();
    private final Map<Location, BukkitTask> pickupTasks = new HashMap<>();

    private String lastPicker;
    private int lastType;

    private List<World> spawnWorlds = new ArrayList<>();
    private int maxActive;

    public PowerUpsManager(HCF plugin) {
        this.plugin = plugin;
    }

    public boolean isRunning() {
        if (spawnTask == null) return false;
        int id = spawnTask.getTaskId();
        return Bukkit.getScheduler().isQueued(id) ||
                Bukkit.getScheduler().isCurrentlyRunning(id);
    }

    public void start(long minutes) {
        stop();

        ConfigurationSection spawnCfg = plugin.getConfig()
                .getConfigurationSection("POWERUPS.SPAWN");

        spawnWorlds = new ArrayList<>();
        if (spawnCfg != null) {
            for (String name : spawnCfg.getStringList("WORLDS")) {
                World world = Bukkit.getWorld(name);
                if (world != null) {
                    spawnWorlds.add(world);
                }
            }
            maxActive = spawnCfg.getInt("MAX_ACTIVE", 3);
        } else {
            maxActive = 0;
        }

        long ticks = Math.max(20L, minutes * 60L * 20L);
        spawnTask = Bukkit.getScheduler()
                .runTaskTimer(plugin, this::spawnPowerup, 0L, ticks);
    }

    public void stop() {
        if (spawnTask != null) {
            spawnTask.cancel();
            spawnTask = null;
        }
        auraTasks.values().forEach(BukkitTask::cancel);
        pickupTasks.values().forEach(BukkitTask::cancel);
        activePowerups.clear();
        auraTasks.clear();
        pickupTasks.clear();
    }

    public boolean spawn(int typeId, Location loc) {
        ConfigurationSection spawnCfg = plugin.getConfig()
                .getConfigurationSection("POWERUPS.SPAWN");
        if (spawnCfg == null || loc == null || loc.getWorld() == null) {
            return false;
        }

        Location safe = resolveSpawnLocation(loc, spawnCfg);
        if (safe == null) {
            return false;
        }

        schedulePowerupAt(safe, typeId);
        return true;
    }

    private void spawnPowerup() {
        if (spawnWorlds.isEmpty()) {
            return;
        }
        if (activePowerups.size() >= maxActive) {
            String warn = CC.t(plugin.getConfig()
                    .getString("POWERUPS.MESSAGES.LIMIT_REACHED", "&cThe limit of %limit% active power-ups has been reached.")
                    .replace("%limit%", String.valueOf(maxActive)));
            Bukkit.broadcastMessage(warn);
            return;
        }

        ConfigurationSection spawnCfg = plugin.getConfig()
                .getConfigurationSection("POWERUPS.SPAWN");
        ConfigurationSection typesCfg = plugin.getConfig()
                .getConfigurationSection("POWERUPS.TYPES");
        if (spawnCfg == null || typesCfg == null || typesCfg.getKeys(false).isEmpty()) {
            return;
        }

        for (World world : spawnWorlds) {
            if (activePowerups.size() >= maxActive) {
                break;
            }

            Location target = findSpawnLocation(world, spawnCfg);
            if (target == null) {
                continue;
            }

            int typeId = pickRandomType(typesCfg);
            schedulePowerupAt(target, typeId);
        }
    }

    private int pickRandomType(ConfigurationSection typesCfg) {
        List<String> keys = new ArrayList<>(typesCfg.getKeys(false));
        String chosen = keys.get(ThreadLocalRandom.current().nextInt(keys.size()));
        try {
            return Integer.parseInt(chosen);
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }

    private void schedulePowerupAt(Location loc, int typeId) {
        ensureChunkLoaded(loc);

        cancelTasks(loc);
        activePowerups.put(loc, typeId);

        String typeName = getTypeName(typeId);
        String typeIdStr = String.valueOf(typeId);
        String spawnTemplate = plugin.getConfig()
                .getString("POWERUPS.MESSAGES.SPAWN", "&eA power-up %type% spawned at (%x%, %y%, %z%)!");
        String msg = CC.t(spawnTemplate
                .replace("%type_name%", typeName)
                .replace("%type_id%", typeIdStr)
                .replace("%type%", typeName)
                .replace("%x%", String.valueOf(loc.getBlockX()))
                .replace("%y%", String.valueOf(loc.getBlockY()))
                .replace("%z%", String.valueOf(loc.getBlockZ())));
        Bukkit.broadcastMessage(msg);

        double baseRadius = plugin.getConfig().getDouble("POWERUPS.RADIUS.OUTER", 2.0);

        BukkitTask aura = Bukkit.getScheduler().runTaskTimer(
                plugin, () -> drawAura(loc, baseRadius), 0L, 5L
        );
        auraTasks.put(loc, aura);

        BukkitTask pickup = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            Integer id = activePowerups.get(loc);
            if (id == null) {
                return;
            }
            for (Player p : loc.getWorld().getPlayers()) {
                if (p.getLocation().distanceSquared(loc) <= (baseRadius * 1.5) * (baseRadius * 1.5)) {
                    applyPowerup(p, loc, id);
                    break;
                }
            }
        }, 0L, 5L);
        pickupTasks.put(loc, pickup);
    }

    private void drawAura(Location loc, double baseRadius) {
        Integer typeId = activePowerups.get(loc);
        if (typeId == null) {
            return;
        }

        ConfigurationSection cfg = plugin.getConfig()
                .getConfigurationSection("POWERUPS.TYPES." + typeId);
        if (cfg == null) {
            return;
        }

        String color = cfg.getString("COLOR", "255,255,255");
        String[] rgb = color.split(",");
        if (rgb.length < 3) {
            return;
        }

        float r;
        float g;
        float b;
        try {
            r = Integer.parseInt(rgb[0].trim()) / 255F;
            g = Integer.parseInt(rgb[1].trim()) / 255F;
            b = Integer.parseInt(rgb[2].trim()) / 255F;
        } catch (NumberFormatException ex) {
            return;
        }

        double auraRadius = baseRadius * 1.5;
        double yCenter    = loc.getY();

        for (double angle = 0; angle < Math.PI * 2; angle += Math.PI / 48) {
            double px = loc.getX() + Math.cos(angle) * auraRadius;
            double py = yCenter      + Math.sin(angle) * auraRadius;
            double pz = loc.getZ();
            sendRedstonePacket(new Location(loc.getWorld(), px, py, pz), r, g, b);
        }
    }

    /** Send NMS Packet (Minecraft 1.8). */
    private void sendRedstonePacket(Location loc, float r, float g, float b) {
        PacketPlayOutWorldParticles packet = new PacketPlayOutWorldParticles(
                EnumParticle.REDSTONE, false,
                (float) loc.getX(), (float) loc.getY(), (float) loc.getZ(),
                r, g, b, 1.0F, 0
        );
        for (Player p : Bukkit.getOnlinePlayers()) {
            ((CraftPlayer) p).getHandle().playerConnection.sendPacket(packet);
        }
    }

    public void sendActionBar(Player player, String message) {
        String colored = CC.t(message);
        PacketPlayOutChat packet = new PacketPlayOutChat(new ChatComponentText(colored), (byte) 2);
        ((CraftPlayer) player).getHandle().playerConnection.sendPacket(packet);
    }

    private void applyPowerup(Player player, Location loc, int typeId) {
        this.lastPicker = player.getName();
        this.lastType   = typeId;

        ConfigurationSection cfg = plugin.getConfig()
                .getConfigurationSection("POWERUPS.TYPES." + typeId);
        if (cfg == null) {
            cleanup(loc);
            return;
        }

        PotionEffectType effectType = PotionEffectType.getByName(cfg.getString("EFFECT", "SPEED"));
        if (effectType == null) {
            cleanup(loc);
            return;
        }

        int durationTicks = Math.max(20, cfg.getInt("DURATION", 15) * 20);
        int level = Math.max(1, cfg.getInt("LEVEL", 1));
        PotionEffect effect = new PotionEffect(effectType, durationTicks, level - 1, true, true);
        player.addPotionEffect(effect, true);

        String typeName = getTypeName(typeId);
        String actionbarTemplate = plugin.getConfig()
                .getString("POWERUPS.MESSAGES.ACTIONBAR_PICKUP", "&aYou picked up power-up %type%!");
        String actionbarMsg = actionbarTemplate
                .replace("%type_name%", typeName)
                .replace("%type_id%", String.valueOf(typeId))
                .replace("%type%", typeName);
        sendActionBar(player, actionbarMsg);

        String pickupTemplate = plugin.getConfig()
                .getString("POWERUPS.MESSAGES.PICKUP", "&a%player% picked up power-up %type% at (%x%, %y%, %z%)!");
        String msg = CC.t(pickupTemplate
                .replace("%player%", player.getName())
                .replace("%type_name%", typeName)
                .replace("%type_id%", String.valueOf(typeId))
                .replace("%type%", typeName)
                .replace("%x%", String.valueOf(loc.getBlockX()))
                .replace("%y%", String.valueOf(loc.getBlockY()))
                .replace("%z%", String.valueOf(loc.getBlockZ())));
        Bukkit.broadcastMessage(msg);

        cleanup(loc);
    }

    private void cleanup(Location loc) {
        BukkitTask aura = auraTasks.remove(loc);
        if (aura != null) {
            aura.cancel();
        }
        BukkitTask pickup = pickupTasks.remove(loc);
        if (pickup != null) {
            pickup.cancel();
        }
        activePowerups.remove(loc);
    }

    private String getTypeName(int typeId) {
        ConfigurationSection cfg = plugin.getConfig()
                .getConfigurationSection("POWERUPS.TYPES." + typeId);
        if (cfg == null) {
            return String.valueOf(typeId);
        }
        return cfg.getString("NAME", String.valueOf(typeId));
    }

    private void ensureChunkLoaded(Location loc) {
        if (loc == null || loc.getWorld() == null) {
            return;
        }
        int chunkX = loc.getBlockX() >> 4;
        int chunkZ = loc.getBlockZ() >> 4;
        if (!loc.getWorld().isChunkLoaded(chunkX, chunkZ)) {
            loc.getWorld().loadChunk(chunkX, chunkZ);
        }
    }

    private void cancelTasks(Location loc) {
        BukkitTask aura = auraTasks.remove(loc);
        if (aura != null) {
            aura.cancel();
        }
        BukkitTask pickup = pickupTasks.remove(loc);
        if (pickup != null) {
            pickup.cancel();
        }
    }

    private Location resolveSpawnLocation(Location origin, ConfigurationSection spawnCfg) {
        World world = origin.getWorld();
        int minY = spawnCfg.getInt("MIN_Y", 5);
        int maxY = spawnCfg.getInt("MAX_Y", world.getMaxHeight() - 2);
        Location ground = searchGround(world, origin.getBlockX(), origin.getBlockZ(), minY, maxY);
        if (ground != null) {
            Location candidate = toSpawnLocation(ground);
            if (!hasActiveAt(candidate)) {
                return candidate;
            }
        }
        return findSpawnLocation(world, spawnCfg);
    }

    private Location findSpawnLocation(World world, ConfigurationSection spawnCfg) {
        int attempts = spawnCfg.getInt("SPAWN_ATTEMPTS", 10);
        int minX = spawnCfg.getInt("MIN_X", -500);
        int maxX = spawnCfg.getInt("MAX_X", 500);
        int minZ = spawnCfg.getInt("MIN_Z", -500);
        int maxZ = spawnCfg.getInt("MAX_Z", 500);
        int minY = spawnCfg.getInt("MIN_Y", 5);
        int maxY = spawnCfg.getInt("MAX_Y", world.getMaxHeight() - 2);

        for (int i = 0; i < attempts; i++) {
            int x = ThreadLocalRandom.current().nextInt(minX, maxX + 1);
            int z = ThreadLocalRandom.current().nextInt(minZ, maxZ + 1);

            Location ground = searchGround(world, x, z, minY, maxY);
            if (ground == null) {
                continue;
            }

            Location spawnLoc = toSpawnLocation(ground);
            if (hasActiveAt(spawnLoc)) {
                continue;
            }
            return spawnLoc;
        }
        return null;
    }

    private Location searchGround(World world, int x, int z, int minY, int maxY) {
        if (world == null) {
            return null;
        }

        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        if (!world.isChunkLoaded(chunkX, chunkZ)) {
            world.loadChunk(chunkX, chunkZ);
        }

        int highest = world.getHighestBlockYAt(x, z);
        int startY = Math.min(Math.max(highest, minY), maxY);
        if (world.getEnvironment() == World.Environment.THE_END && startY <= minY) {
            startY = maxY;
        }

        for (int y = startY; y >= minY; y--) {
            Block block = world.getBlockAt(x, y, z);
            if (!block.getType().isSolid() || isUnsafeSurface(block.getType())) {
                continue;
            }

            Block above = block.getRelative(BlockFace.UP);
            Block above2 = above.getRelative(BlockFace.UP);
            if (!isPassable(above.getType()) || !isPassable(above2.getType())) {
                continue;
            }

            return block.getLocation();
        }
        return null;
    }

    private Location toSpawnLocation(Location ground) {
        return new Location(ground.getWorld(),
                ground.getBlockX() + 0.5,
                ground.getBlockY() + 1,
                ground.getBlockZ() + 0.5);
    }

    private boolean hasActiveAt(Location loc) {
        for (Location active : activePowerups.keySet()) {
            if (sameBlock(active, loc)) {
                return true;
            }
        }
        return false;
    }

    private boolean sameBlock(Location a, Location b) {
        return a.getWorld().equals(b.getWorld()) &&
                a.getBlockX() == b.getBlockX() &&
                a.getBlockY() == b.getBlockY() &&
                a.getBlockZ() == b.getBlockZ();
    }

    private boolean isUnsafeSurface(Material type) {
        if (type == null) {
            return true;
        }
        switch (type) {
            case CACTUS:
            case LAVA:
            case STATIONARY_LAVA:
            case WATER:
            case STATIONARY_WATER:
            case FIRE:
            case COBBLE_WALL:
            case NETHER_FENCE:
            case FENCE:
            case FENCE_GATE:
            case IRON_FENCE:
            case ENDER_PORTAL:
            case ENDER_PORTAL_FRAME:
            case PORTAL:
                return true;
            default:
                return false;
        }
    }

    private boolean isPassable(Material type) {
        if (type == null) {
            return true;
        }
        if (type == Material.AIR) {
            return true;
        }
        if (!type.isSolid()) {
            switch (type) {
                case WATER:
                case STATIONARY_WATER:
                case LAVA:
                case STATIONARY_LAVA:
                case FIRE:
                    return false;
                default:
                    return true;
            }
        }
        return false;
    }

    public String getLastPicker() {
        return lastPicker;
    }

    public int getLastType() {
        return lastType;
    }
}
