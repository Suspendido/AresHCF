package me.keano.azurite.modules.enderchest;

import lombok.Getter;
import me.keano.azurite.HCF;
import me.keano.azurite.modules.framework.Manager;
import me.keano.azurite.modules.users.User;
import me.keano.azurite.utils.BukkitSerialization;
import me.keano.azurite.utils.Formatter;
import me.keano.azurite.utils.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.permissions.PermissionAttachmentInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Getter
public class EnderChestManager extends Manager {

    private static final int ROW_SIZE = 9;
    private static final int MAX_ROWS = 6;
    private static final int MAX_SLOTS = ROW_SIZE * MAX_ROWS;

    private final EnderChestService service;
    private final EnderChestAuditService audit;
    private final EnderChestListener listener;

    private String sizePermissionPrefix;
    private List<PlaytimeTier> playtimeTiers;
    private ItemStack lockedSlotItem;

    public EnderChestManager(HCF instance) {
        super(instance);
        this.service = new EnderChestService(this);
        this.audit = new EnderChestAuditService(this);
        this.listener = new EnderChestListener(this);
        this.playtimeTiers = Collections.emptyList();
        loadSettings();
        Bukkit.getPluginManager().registerEvents(listener, getInstance());
    }

    @Override
    public void disable() {
        HandlerList.unregisterAll(listener);
        service.close();
        audit.close();
    }

    @Override
    public void reload() {
        loadSettings();
    }

    public void openOwn(Player player) {
        int editableSlots = computeSize(player);
        EnderChestProfile profile = service.load(player.getUniqueId());
        if (profile == null) {
            profile = new EnderChestProfile(player.getUniqueId(), editableSlots);
            service.save(profile);
        } else if (profile.getSize() != editableSlots) {
            profile = profile.resized(editableSlots);
            service.save(profile);
        }

        Inventory inv = Bukkit.createInventory(new EnderChestHolder(profile.getOwner(), false, editableSlots), MAX_SLOTS, "Ender Chest");
        profile.applyTo(inv);
        fillLockedSlots(inv, editableSlots);
        player.openInventory(inv);
        audit.log(
                "open_own",
                player.getUniqueId(),
                player.getName(),
                profile.getOwner(),
                editableSlots,
                countNonNull(profile.getContents()),
                EnderChestAuditService.sha1(BukkitSerialization.itemStackArrayToBase64(profile.getContents()))
        );
    }

    public void viewOther(Player viewer, UUID target) {
        EnderChestProfile profile = service.load(target);
        Player targetPlayer = Bukkit.getPlayer(target);
        int editableSlots = (profile == null ? ROW_SIZE : profile.getSize());
        if (targetPlayer != null) {
            int computed = computeSize(targetPlayer);
            if (profile != null && profile.getSize() != computed) {
                profile = profile.resized(computed);
                service.save(profile);
            }
            editableSlots = computed;
        }
        editableSlots = Math.max(ROW_SIZE, Math.min(MAX_SLOTS, editableSlots));

        EnderChestProfile displayProfile = profile != null ? profile : new EnderChestProfile(target, editableSlots);

        Inventory inv = Bukkit.createInventory(new EnderChestHolder(target, true, editableSlots), MAX_SLOTS, "Ender Chest (View)");
        displayProfile.applyTo(inv);
        fillLockedSlots(inv, editableSlots);
        viewer.openInventory(inv);
        audit.log(
                "view_other",
                viewer.getUniqueId(),
                viewer.getName(),
                target,
                editableSlots,
                countNonNull(displayProfile.getContents()),
                EnderChestAuditService.sha1(BukkitSerialization.itemStackArrayToBase64(displayProfile.getContents()))
        );
    }

    public void editOther(Player viewer, UUID target) {
        EnderChestProfile profile = service.load(target);
        Player targetPlayer = Bukkit.getPlayer(target);
        int editableSlots;
        if (targetPlayer != null) {
            int computed = computeSize(targetPlayer);
            if (profile == null) {
                profile = new EnderChestProfile(target, computed);
            } else if (profile.getSize() != computed) {
                profile = profile.resized(computed);
            }
            editableSlots = computed;
            service.save(profile);
        } else {
            editableSlots = (profile == null ? ROW_SIZE : profile.getSize());
            if (profile == null) {
                profile = new EnderChestProfile(target, editableSlots);
            }
        }
        editableSlots = Math.max(ROW_SIZE, Math.min(MAX_SLOTS, editableSlots));

        Inventory inv = Bukkit.createInventory(new EnderChestHolder(target, false, editableSlots), MAX_SLOTS, "Ender Chest (Edit)");
        profile.applyTo(inv);
        fillLockedSlots(inv, editableSlots);
        viewer.openInventory(inv);
        audit.log(
                "edit_open",
                viewer.getUniqueId(),
                viewer.getName(),
                target,
                editableSlots,
                countNonNull(profile.getContents()),
                EnderChestAuditService.sha1(BukkitSerialization.itemStackArrayToBase64(profile.getContents()))
        );
    }

    public void clear(UUID owner) {
        EnderChestProfile existing = service.load(owner);
        Player player = Bukkit.getPlayer(owner);
        int editableSlots = ROW_SIZE;
        if (player != null) {
            editableSlots = computeSize(player);
        } else if (existing != null) {
            editableSlots = existing.getSize();
        }
        editableSlots = Math.max(ROW_SIZE, Math.min(MAX_SLOTS, editableSlots));
        EnderChestProfile profile = new EnderChestProfile(owner, editableSlots);
        service.save(profile);
        audit.log("clear", null, "Console/Plugin", owner, editableSlots, 0, "");
    }

    public void clearBy(Player actor, UUID owner) {
        EnderChestProfile existing = service.load(owner);
        Player player = Bukkit.getPlayer(owner);
        int editableSlots = ROW_SIZE;
        if (player != null) {
            editableSlots = computeSize(player);
        } else if (existing != null) {
            editableSlots = existing.getSize();
        }
        editableSlots = Math.max(ROW_SIZE, Math.min(MAX_SLOTS, editableSlots));
        EnderChestProfile profile = new EnderChestProfile(owner, editableSlots);
        service.save(profile);
        audit.log("clear", actor.getUniqueId(), actor.getName(), owner, editableSlots, 0, "");
    }

    public void saveFromInventory(EnderChestHolder holder, Inventory inventory) {
        int editableSlots = holder.getEditableSlots() > 0 ? Math.min(holder.getEditableSlots(), MAX_SLOTS) : inventory.getSize();
        EnderChestProfile profile = EnderChestProfile.fromInventory(holder.getOwner(), inventory, editableSlots);
        service.save(profile);
        audit.log(
                "save",
                null,
                "InventoryClose",
                holder.getOwner(),
                profile.getSize(),
                countNonNull(profile.getContents()),
                EnderChestAuditService.sha1(BukkitSerialization.itemStackArrayToBase64(profile.getContents()))
        );
    }

    public int computeSize(Player player) {
        int rows = computePermissionRows(player);
        if (rows <= 0) rows = resolveRowsFromPlaytime(player);
        rows = Math.max(1, Math.min(MAX_ROWS, rows));
        return rows * ROW_SIZE;
    }

    private int computePermissionRows(Player player) {
        int best = 0;
        String prefix = sizePermissionPrefix;
        if (prefix == null || prefix.isEmpty()) return best;
        for (PermissionAttachmentInfo info : player.getEffectivePermissions()) {
            if (!info.getValue()) continue;
            String permission = info.getPermission();
            if (permission == null) continue;
            String lower = permission.toLowerCase(Locale.ROOT);
            if (!lower.startsWith(prefix)) continue;
            String suffix = lower.substring(prefix.length());
            if (suffix.isEmpty()) continue;
            int dot = suffix.indexOf('.');
            if (dot >= 0) suffix = suffix.substring(0, dot);
            suffix = suffix.trim();
            if (suffix.isEmpty()) continue;
            int rows = parseRowsToken(suffix);
            if (rows > best) best = rows;
            if (best >= MAX_ROWS) return MAX_ROWS;
        }
        return best;
    }

    private int parseRowsToken(String token) {
        if (token.equals("*") || token.equals("max") || token.equals("all")) {
            return MAX_ROWS;
        }
        Integer parsed = Formatter.parseInt(token);
        if (parsed == null) return 0;
        int value = parsed;
        if (value <= 0) return 0;
        if (value <= MAX_ROWS) return value;
        if (value <= MAX_SLOTS) {
            return Math.min(MAX_ROWS, (int) Math.ceil(value / (double) ROW_SIZE));
        }
        return MAX_ROWS;
    }

    private int resolveRowsFromPlaytime(Player player) {
        long playtime = getPlaytime(player);
        int rows = 1;
        for (PlaytimeTier tier : playtimeTiers) {
            if (playtime >= tier.requiredPlaytime) {
                rows = Math.max(rows, tier.rows);
            }
        }
        return rows;
    }

    private long getPlaytime(Player player) {
        User user = getInstance().getUserManager().getByUUID(player.getUniqueId());
        return (user != null ? user.getUpdatedPlaytime() : 0L);
    }

    private void fillLockedSlots(Inventory inventory, int editableSlots) {
        if (lockedSlotItem == null) return;
        int start = Math.max(0, Math.min(editableSlots, inventory.getSize()));
        for (int slot = start; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, lockedSlotItem.clone());
        }
    }

    private void loadSettings() {
        String configuredPrefix = getConfig().getString("ENDER_CHEST.SIZE_PERMISSION_PREFIX", "ares.enderchest.size.");
        if (configuredPrefix == null) configuredPrefix = "ares.enderchest.size.";
        configuredPrefix = configuredPrefix.trim();
        if (!configuredPrefix.isEmpty() && !configuredPrefix.endsWith(".")) {
            configuredPrefix = configuredPrefix + ".";
        }
        this.sizePermissionPrefix = configuredPrefix.toLowerCase(Locale.ROOT);

        List<String> rawTiers = getConfig().getStringList("ENDER_CHEST.PLAYTIME_ROWS");
        List<PlaytimeTier> parsedTiers = new ArrayList<>();
        if (rawTiers != null) {
            for (String entry : rawTiers) {
                if (entry == null || entry.trim().isEmpty()) continue;
                String[] split = entry.split(":");
                if (split.length < 2) continue;
                Long duration = Formatter.parse(split[0].trim());
                Integer rows = Formatter.parseInt(split[1].trim());
                if (rows == null) continue;
                int clampedRows = Math.max(1, Math.min(MAX_ROWS, rows));
                parsedTiers.add(new PlaytimeTier(duration == null ? 0L : duration, clampedRows));
            }
        }
        if (parsedTiers.isEmpty()) {
            parsedTiers.add(new PlaytimeTier(0L, 1));
            parsedTiers.add(new PlaytimeTier(TimeUnit.HOURS.toMillis(1), 2));
            parsedTiers.add(new PlaytimeTier(TimeUnit.HOURS.toMillis(3), 3));
        }
        parsedTiers.sort(Comparator.comparingLong(PlaytimeTier::requiredPlaytime));
        this.playtimeTiers = Collections.unmodifiableList(parsedTiers);

        this.lockedSlotItem = new ItemBuilder(Material.STAINED_GLASS_PANE)
                .data(this, 14)
                .setName("&c&lLocked")
                .setLore(Collections.singletonList("&7store.covapvp.com"))
                .toItemStack();
    }

    private int countNonNull(ItemStack[] items) {
        if (items == null) return 0;
        int count = 0;
        for (ItemStack item : items) {
            if (item != null) count++;
        }
        return count;
    }

    public void resizeBy(Player actor, UUID owner, int rows) {
        int clampedRows = Math.max(1, Math.min(MAX_ROWS, rows));
        int size = clampedRows * ROW_SIZE;
        EnderChestProfile existing = service.load(owner);
        EnderChestProfile resized = (existing == null) ? new EnderChestProfile(owner, size) : existing.resized(size);
        service.save(resized);
        audit.log(
                "resize",
                actor.getUniqueId(),
                actor.getName(),
                owner,
                size,
                countNonNull(resized.getContents()),
                EnderChestAuditService.sha1(BukkitSerialization.itemStackArrayToBase64(resized.getContents()))
        );
    }

    private static final class PlaytimeTier {
        private final long requiredPlaytime;
        private final int rows;

        private PlaytimeTier(long requiredPlaytime, int rows) {
            this.requiredPlaytime = Math.max(0L, requiredPlaytime);
            this.rows = rows;
        }

        public long requiredPlaytime() {
            return requiredPlaytime;
        }

        public int rows() {
            return rows;
        }
    }
}
