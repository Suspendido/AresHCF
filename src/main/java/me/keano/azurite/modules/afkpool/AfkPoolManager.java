package me.keano.azurite.modules.afkpool;

import com.gmail.filoghost.holographicdisplays.api.Hologram;
import com.gmail.filoghost.holographicdisplays.api.HologramsAPI;
import me.keano.azurite.HCF;
import me.keano.azurite.modules.afkpool.listener.AfkPoolListener;
import me.keano.azurite.modules.afkpool.menu.AfkPoolPrizesMenu;
import me.keano.azurite.modules.framework.Manager;
import me.keano.azurite.utils.BukkitSerialization;
import me.keano.azurite.utils.CC;
import me.keano.azurite.utils.Formatter;
import me.keano.azurite.utils.ItemUtils;
import me.keano.azurite.utils.configs.ConfigYML;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.security.SecureRandom;
import java.util.*;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/10/2025
 * Project: Ares
 */

public class AfkPoolManager extends Manager {

    private final List<ItemStack> prizes = new ArrayList<>();
    private final Map<UUID, AfkPoolSelection> selections = new HashMap<>();
    private final Map<UUID, Long> progress = new HashMap<>();
    private final Map<UUID, Hologram> playerHolograms = new HashMap<>();
    private final Map<UUID, Long> displayRemaining = new HashMap<>();
    private final Map<UUID, List<String>> playerLineCache = new HashMap<>();
    private final List<String> hologramLines = new ArrayList<>();

    private AfkPoolRegion region;
    private Location hologramLocation;
    private long rewardIntervalMillis;
    private String rewardTitle;
    private String rewardSubtitle;
    private String rewardMessage;
    private String statusInsideText;
    private String statusOutsideText;

    private final SecureRandom random = new SecureRandom();
    private BukkitTask task;
    private long lastTickTime;
    private long lastHologramUpdate;
    private static final double HOLOGRAM_OFFSET = 2.15D;
    private static final double MAX_VIEW_DISTANCE_SQ = 48 * 48;

    public AfkPoolManager(HCF instance) {
        super(instance);
        new AfkPoolListener(this);
        load();
        this.lastHologramUpdate = System.currentTimeMillis();
        startTask();
    }

    public void reload() {
        cancelTask();
        load();
        startTask();
    }

    private void load() {
        ConfigYML config = getAfkPoolConfig();
        this.region = AfkPoolRegion.fromConfig(config.getConfigurationSection("region"));
        this.rewardIntervalMillis = Math.max(5, config.getLong("settings.reward_interval_seconds", 600)) * 1000L;
        this.rewardTitle = config.getString("settings.reward_title", "&bAFK Pool");
        this.rewardSubtitle = config.getString("settings.reward_subtitle", "&7Enjoy your reward!");
        this.rewardMessage = config.getString("settings.reward_message");
        this.statusInsideText = config.getString("settings.status_inside",
                "&bYou will receive a random reward in &f%minutes% minute(s).");
        this.statusOutsideText = config.getString("settings.status_outside",
                "&cStand inside the AFK Pool!");
        this.hologramLocation = loadLocation(config, "settings.hologram_location");

        List<String> lines = config.getStringList("settings.hologram_lines");
        if (lines == null || lines.isEmpty()) {
            lines = Arrays.asList("&bAFK Pool", "%azurite_afkpool_status%");
            config.set("settings.hologram_lines", lines);
            config.save();
        }
        hologramLines.clear();
        hologramLines.addAll(lines);

        prizes.clear();
        List<String> stored = config.getStringList("prizes");
        if (stored != null) {
            for (String data : stored) {
                try {
                    ItemStack item = BukkitSerialization.itemStackFromBase64(data);
                    if (item != null && item.getType() != Material.AIR) {
                        prizes.add(item);
                    }
                } catch (Exception ignored) {
                }
            }
        }

        clearPlayerHolograms();
        this.lastTickTime = System.currentTimeMillis();
    }

    private void startTask() {
        task = Bukkit.getScheduler().runTaskTimer(getInstance(), this::tick, 2L, 2L);
    }

    private void cancelTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        clearPlayerHolograms();
    }

    private void tick() {
        if (region == null) {
            progress.clear();
            clearPlayerHolograms();
            return;
        }

        long now = System.currentTimeMillis();
        if (lastTickTime == 0L) {
            lastTickTime = now;
        }
        long delta = now - lastTickTime;
        if (delta <= 0 || delta > 2000) {
            delta = 100L;
        }
        lastTickTime = now;

        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID uuid = player.getUniqueId();
            if (!isPlayerInPool(player)) {
                progress.remove(uuid);
                displayRemaining.remove(uuid);
                continue;
            }

            long current = progress.getOrDefault(uuid, 0L) + delta;
            while (current >= rewardIntervalMillis) {
                current -= rewardIntervalMillis;
                giveReward(player);
            }
            progress.put(uuid, current);
            displayRemaining.put(uuid, Math.max(rewardIntervalMillis - current, 0L));
        }

        updatePlayerHolograms(now);
    }

    private boolean isInWater(Player player) {
        Material type = player.getLocation().getBlock().getType();
        Material below = player.getLocation().clone().add(0, -0.1, 0).getBlock().getType();
        return type == Material.WATER || type == Material.STATIONARY_WATER
                || below == Material.WATER || below == Material.STATIONARY_WATER;
    }

    private void updatePlayerHolograms(long now) {
        if (!isHologramApiReady() || hologramLocation == null) {
            clearPlayerHolograms();
            return;
        }

        boolean refreshLines = now - lastHologramUpdate >= 1000L;
        if (refreshLines) {
            lastHologramUpdate = now;
        }

        Set<UUID> activeViewers = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.getWorld().equals(hologramLocation.getWorld())
                    || player.getLocation().distanceSquared(hologramLocation) > MAX_VIEW_DISTANCE_SQ) {
                continue;
            }
            activeViewers.add(player.getUniqueId());
            updatePlayerHologram(player, refreshLines);
        }

        Iterator<Map.Entry<UUID, Hologram>> iterator = playerHolograms.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Hologram> entry = iterator.next();
            if (!activeViewers.contains(entry.getKey())) {
                Hologram hologram = entry.getValue();
                if (hologram != null && !hologram.isDeleted()) {
                    hologram.delete();
                }
                iterator.remove();
                playerLineCache.remove(entry.getKey());
            }
        }
    }

    private void updatePlayerHologram(Player player, boolean refreshLines) {
        UUID uuid = player.getUniqueId();
        Hologram hologram = playerHolograms.get(uuid);

        if (hologram == null || hologram.isDeleted()) {
            hologram = createPlayerHologram(player);
            if (hologram == null) return;
            playerHolograms.put(uuid, hologram);
        }

        if (!refreshLines && playerLineCache.containsKey(uuid)) {
            return;
        }

        List<String> resolved = resolveLines(player);
        if (resolved.equals(playerLineCache.get(uuid))) {
            return;
        }

        hologram.clearLines();
        for (String line : resolved) {
            hologram.appendTextLine(line);
        }
        playerLineCache.put(uuid, resolved);
    }

    private Hologram createPlayerHologram(Player player) {
        if (hologramLocation == null) return null;
        Hologram hologram = HologramsAPI.createHologram(getInstance(), hologramLocation.clone());
        hologram.setAllowPlaceholders(false);
        hologram.getVisibilityManager().setVisibleByDefault(false);
        hologram.getVisibilityManager().showTo(player);
        return hologram;
    }

    private List<String> resolveLines(Player player) {
        List<String> output = new ArrayList<>(hologramLines.size());
        for (String raw : hologramLines) {
            String text = raw
                    .replace("%azurite_afkpool_status%", getStatusPlaceholder(player))
                    .replace("%azurite_afkpool_time%", getTimePlaceholder(player));
            text = getInstance().getPlaceholderHook().replace(player, text);
            output.add(CC.t(text));
        }
        return output;
    }

    public void removePlayerHologram(UUID uuid) {
        Hologram hologram = playerHolograms.remove(uuid);
        if (hologram != null && !hologram.isDeleted()) {
            hologram.delete();
        }
        playerLineCache.remove(uuid);
        displayRemaining.remove(uuid);
    }

    private void clearPlayerHolograms() {
        for (Hologram hologram : playerHolograms.values()) {
            if (hologram != null && !hologram.isDeleted()) {
                hologram.delete();
            }
        }
        playerHolograms.clear();
        playerLineCache.clear();
        displayRemaining.clear();
    }

    public List<ItemStack> getPrizes() {
        return Collections.unmodifiableList(prizes);
    }

    public void savePrizes(List<ItemStack> items) {
        prizes.clear();
        for (ItemStack item : items) {
            if (item == null || item.getType() == Material.AIR) continue;
            prizes.add(item.clone());
        }

        ConfigYML config = getAfkPoolConfig();
        List<String> serialized = new ArrayList<>();
        for (ItemStack item : prizes) {
            try {
                serialized.add(BukkitSerialization.itemStackToBase64(item));
            } catch (Exception ignored) {
            }
        }
        config.set("prizes", serialized);
        config.save();
    }

    public void openPrizesMenu(Player player) {
        new AfkPoolPrizesMenu(getInstance().getMenuManager(), player, this).open();
    }

    public AfkPoolSelection getSelection(UUID uuid) {
        return selections.computeIfAbsent(uuid, id -> new AfkPoolSelection());
    }

    public AfkPoolRegion getRegion() {
        return region;
    }

    public void saveRegion(Location pos1, Location pos2) {
        if (pos1 == null || pos2 == null) return;
        this.region = new AfkPoolRegion(pos1.getWorld().getName(), pos1, pos2);
        ConfigYML config = getAfkPoolConfig();
        config.set("region.world", pos1.getWorld().getName());
        config.set("region.pos1.x", Math.min(pos1.getX(), pos2.getX()));
        config.set("region.pos1.y", Math.min(pos1.getY(), pos2.getY()));
        config.set("region.pos1.z", Math.min(pos1.getZ(), pos2.getZ()));
        config.set("region.pos2.x", Math.max(pos1.getX(), pos2.getX()));
        config.set("region.pos2.y", Math.max(pos1.getY(), pos2.getY()));
        config.set("region.pos2.z", Math.max(pos1.getZ(), pos2.getZ()));
        config.save();
    }

    public void setRewardIntervalSeconds(long seconds) {
        long newMillis = Math.max(5, seconds) * 1000L;
        this.rewardIntervalMillis = newMillis;

        if (!progress.isEmpty()) {
            progress.replaceAll((uuid, value) -> Math.min(value, rewardIntervalMillis));
        }
        if (!displayRemaining.isEmpty()) {
            displayRemaining.replaceAll((uuid, value) -> rewardIntervalMillis);
        }
        playerLineCache.clear();
        lastHologramUpdate = 0L;

        ConfigYML config = getAfkPoolConfig();
        config.set("settings.reward_interval_seconds", seconds);
        config.save();
    }

    public long getRewardIntervalMillis() {
        return rewardIntervalMillis;
    }

    public HoloToggleResult toggleHologram(Player player) {
        if (!isHologramApiReady()) {
            return HoloToggleResult.UNAVAILABLE;
        }

        if (hologramLocation != null) {
            storeHologramLocation(null);
            hologramLocation = null;
            clearPlayerHolograms();
            return HoloToggleResult.DISABLED;
        }

        hologramLocation = player.getLocation().clone().add(0, HOLOGRAM_OFFSET, 0);
        storeHologramLocation(hologramLocation);
        clearPlayerHolograms();
        return HoloToggleResult.ENABLED;
    }

    private void giveReward(Player player) {
        if (prizes.isEmpty()) return;
        ItemStack base = prizes.get(random.nextInt(prizes.size()));
        if (base == null || base.getType() == Material.AIR) return;

        ItemStack reward = base.clone();
        ItemUtils.giveItem(player, reward, player.getLocation());
        String display = ItemUtils.getItemName(reward);

        if (rewardMessage != null && !rewardMessage.isEmpty()) {
            player.sendMessage(CC.t(rewardMessage.replace("%reward%", display)));
        }

        String title = rewardTitle == null ? "" : CC.t(rewardTitle.replace("%reward%", display));
        String subtitle = rewardSubtitle == null ? "" : CC.t(rewardSubtitle.replace("%reward%", display));
        sendTitleSafely(player, title, subtitle);
        displayRemaining.put(player.getUniqueId(), rewardIntervalMillis);
    }

    private boolean isHologramApiReady() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("HolographicDisplays");
        return plugin != null && plugin.isEnabled();
    }

    private Location loadLocation(ConfigYML config, String path) {
        String worldName = config.getString(path + ".world");
        if (worldName == null || worldName.isEmpty()) return null;
        World world = Bukkit.getWorld(worldName);
        if (world == null) return null;
        double x = config.getDouble(path + ".x");
        double y = config.getDouble(path + ".y");
        double z = config.getDouble(path + ".z");
        return new Location(world, x, y, z);
    }

    private void storeHologramLocation(Location location) {
        ConfigYML config = getAfkPoolConfig();
        if (location == null) {
            config.set("settings.hologram_location", null);
        } else {
            config.set("settings.hologram_location.world", location.getWorld().getName());
            config.set("settings.hologram_location.x", location.getX());
            config.set("settings.hologram_location.y", location.getY());
            config.set("settings.hologram_location.z", location.getZ());
        }
        config.save();
    }

    public String getStatusPlaceholder(Player player) {
        if (player == null) {
            return CC.t("&cStand inside the AFK Pool!");
        }
        boolean inside = isPlayerInPool(player);
        long remaining = displayRemaining.getOrDefault(player.getUniqueId(), rewardIntervalMillis);
        long minutes = Math.max(1L, (long) Math.ceil(Math.max(remaining, 0L) / 60000.0D));
        String base = inside ? statusInsideText : statusOutsideText;
        return CC.t(base.replace("%minutes%", String.valueOf(minutes)));
    }

    public String getTimePlaceholder(Player player) {
        long remaining = (player == null)
                ? rewardIntervalMillis
                : displayRemaining.getOrDefault(player.getUniqueId(), rewardIntervalMillis);
        return formatRemainingString(remaining);
    }

    private boolean isPlayerInPool(Player player) {
        return region != null && region.contains(player.getLocation()) && isInWater(player);
    }

    private String formatRemainingString(long millis) {
        if (millis <= 0) return Formatter.getRemaining(0, true);
        long seconds = (long) Math.ceil(millis / 1000.0D);
        return Formatter.getRemaining(Math.max(seconds, 0L), true);
    }

    private void sendTitleSafely(Player player, String title, String subtitle) {
        try {
            player.sendTitle(title, subtitle);
        } catch (NoSuchMethodError error) {
            player.sendMessage(title);
            if (subtitle != null && !subtitle.isEmpty()) {
                player.sendMessage(subtitle);
            }
        }
    }

    public enum HoloToggleResult {
        ENABLED,
        DISABLED,
        UNAVAILABLE
    }
}
