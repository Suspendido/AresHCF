package me.keano.azurite.modules.staff;

import lombok.Getter;
import me.keano.azurite.HCF;
import me.keano.azurite.modules.framework.Manager;
import me.keano.azurite.modules.staff.extra.FreezeDecision;
import me.keano.azurite.modules.staff.extra.StaffItem;
import me.keano.azurite.modules.staff.extra.StaffItemAction;
import me.keano.azurite.modules.staff.extra.StaffLogEntry;
import me.keano.azurite.modules.staff.extra.StaffLogType;
import me.keano.azurite.modules.staff.extra.StaffReport;
import me.keano.azurite.modules.staff.extra.StaffRequest;
import me.keano.azurite.modules.staff.listener.StaffListener;
import me.keano.azurite.utils.CC;
import me.keano.azurite.utils.ItemBuilder;
import me.keano.azurite.utils.ItemUtils;
import me.keano.azurite.utils.Utils;
import me.keano.azurite.utils.extra.Pair;
import me.keano.azurite.modules.users.User;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Copyright (c) 2023. Keano
 * Use or redistribution of source or file is
 * only permitted if given explicit permission.
 */
@Getter
public class StaffManager extends Manager {

    private final Map<UUID, Staff> staffMembers;
    private final Map<UUID, Staff> headstaffMembers;
    private final Map<Pair<String, List<String>>, StaffItem> staffItems;

    private final Set<UUID> vanished;
    private final Set<UUID> hvanished;
    private final Set<UUID> frozen;
    private final Set<UUID> staffBuild;
    private final Set<UUID> headstaffbuild;
    private final Set<UUID> hideStaff;
    private final Set<UUID> staffLogAlertsDisabled;

    private final List<StaffReport> reports;
    private final List<StaffRequest> requests;
    private final Map<UUID, FreezeDecision> freezeDecisions;
    private final Map<UUID, Deque<StaffLogEntry>> staffLogs;
    private final Map<UUID, String> staffLogNames;
    private final int maxStaffLogs;

    public StaffManager(HCF instance) {
        super(instance);

        this.staffMembers = new ConcurrentHashMap<>();
        this.headstaffMembers = new ConcurrentHashMap<>();
        this.staffItems = new HashMap<>();

        this.vanished = new HashSet<>();
        this.hvanished = new HashSet<>();
        this.frozen = new HashSet<>();
        this.staffBuild = new HashSet<>();
        this.headstaffbuild = new HashSet<>();
        this.hideStaff = new HashSet<>();
        this.staffLogAlertsDisabled = new HashSet<>();

        this.reports = new ArrayList<>();
        this.requests = new ArrayList<>();
        this.freezeDecisions = new ConcurrentHashMap<>();
        this.staffLogs = new ConcurrentHashMap<>();
        this.staffLogNames = new ConcurrentHashMap<>();
        this.maxStaffLogs = Math.max(10, getConfig().getInt("STAFF_MODE.STAFF_LOGS_MENU.MAX_LOGS", 120));

        new StaffListener(this);

        this.load();
    }

    @Override
    public void reload() {
        staffItems.clear();
        this.load();
    }

    @Override
    public void disable() {
        for (Staff staff : staffMembers.values()) {
            Player player = Bukkit.getPlayer(staff.getPlayer().getUniqueId());
            PlayerInventory inventory = player.getInventory();

            for (PotionEffect effect : staff.getEffects()) {
                player.addPotionEffect(effect);
            }

            inventory.setContents(staff.getContents());
            inventory.setArmorContents(staff.getArmorContents());
            player.updateInventory();
            player.setGameMode(staff.getGameMode());
        }
        for (Staff staff : headstaffMembers.values()) {
            Player player = Bukkit.getPlayer(staff.getPlayer().getUniqueId());
            PlayerInventory inventory = player.getInventory();

            for (PotionEffect effect : staff.getEffects()) {
                player.addPotionEffect(effect);
            }

            inventory.setContents(staff.getContents());
            inventory.setArmorContents(staff.getArmorContents());
            player.updateInventory();
            player.setGameMode(staff.getGameMode());
        }
    }

    private void load() {
        for (String key : getConfig().getConfigurationSection("STAFF_MODE.STAFF_ITEMS").getKeys(false)) {
            String path = "STAFF_MODE.STAFF_ITEMS." + key + ".";
            String action = getConfig().getString(path + "ACTION");
            String replace = getConfig().getString(path + "REPLACE");
            String name = getConfig().getString(path + "NAME");
            List<String> list = getConfig().getStringList(path + "LORE");
            String texture = getConfig().getString(path + "BASE64_TEXTURE", "");

            ItemBuilder builder;
            if (texture != null && !texture.isEmpty()) {
                builder = new ItemBuilder(ItemUtils.getCustomHead(texture));
            } else {
                builder = new ItemBuilder(ItemUtils.getMatItem(getConfig().getString(path + "MATERIAL")))
                        .data(this, getConfig().getInt(path + "DATA"));
            }

            ItemStack item = builder.setName(name).setLore(list).toItemStack();

            staffItems.put(new Pair<>(name, list), new StaffItem(
                    this, key,
                    action.isEmpty() ? null : StaffItemAction.valueOf(action),
                    replace.isEmpty() ? null : replace,
                    getConfig().getString(path + "COMMAND"), item,
                    getConfig().getInt(path + "SLOT"))
            );
        }
    }

    // Helper seguro para colocar ítems según slot de config (1..36, -1 casco)
    private void setItemInConfiguredSlot(Player player, ItemStack item, int cfgSlot) {
        if (player == null || item == null) return;
        PlayerInventory inv = player.getInventory();

        if (cfgSlot == -1) { // casco
            inv.setHelmet(item);
            return;
        }
        if (cfgSlot >= 1 && cfgSlot <= 36) { // 1..9 hotbar, 10..36 inventario
            inv.setItem(cfgSlot - 1, item);   // 0..35
            return;
        }
        // valores inválidos: no colocar
    }

    public void enableStaff(Player player) {
        PlayerInventory inventory = player.getInventory();
        Staff staff = new Staff(this, player, player.getGameMode());

        inventory.clear();
        inventory.setArmorContents(null);

        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
            staff.getEffects().add(effect);
        }

        for (StaffItem item : staffItems.values()) {
            if (item.getAction() == StaffItemAction.VANISH_ON
                    || item.getAction() == StaffItemAction.VANISH_ADMIN) {
                continue;
            }
            int slot = getItemSlot(player, item);
            setItemInConfiguredSlot(player, item.getItem(), slot);
        }

        // WorldEdit opcional
        User user = getInstance().getUserManager().getByUUID(player.getUniqueId());
        Integer weSlot = user.getModModeSlots().get("WORLDEDIT");
        if (weSlot != null) {
            setItemInConfiguredSlot(player,
                    new ItemBuilder(Material.WOOD_AXE).setName("&bWorldEdit").toItemStack(),
                    weSlot);
        }

        getInstance().getWaypointManager().enableStaffModules(player);
        getInstance().getUserManager().getByUUID(player.getUniqueId()).updatePlaytime();

        player.updateInventory();
        if (player.hasPermission("zeus.headstaff")) {
            player.setGameMode(GameMode.CREATIVE);
        } else {
            player.setGameMode(GameMode.ADVENTURE);
            player.setAllowFlight(true);
            player.setFlying(true);
        }

        enableVanish(player);
        staffMembers.put(player.getUniqueId(), staff);
    }

    public void enableHeadStaff(Player player) {
        PlayerInventory inventory = player.getInventory();
        Staff staff = new Staff(this, player, player.getGameMode());

        inventory.clear();
        inventory.setArmorContents(null);

        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
            staff.getEffects().add(effect);
        }

        for (StaffItem item : staffItems.values()) {
            if (item.getAction() == StaffItemAction.VANISH_ON
                    || item.getAction() == StaffItemAction.VANISH_ADMIN) {
                continue;
            }
            int slot = getItemSlot(player, item);
            setItemInConfiguredSlot(player, item.getItem(), slot);
        }

        // WorldEdit opcional
        User user = getInstance().getUserManager().getByUUID(player.getUniqueId());
        Integer weSlot = user.getModModeSlots().get("WORLDEDIT");
        if (weSlot != null) {
            setItemInConfiguredSlot(player,
                    new ItemBuilder(Material.WOOD_AXE).setName("&bWorldEdit").toItemStack(),
                    weSlot);
        }

        getInstance().getWaypointManager().enableStaffModules(player);
        getInstance().getUserManager().getByUUID(player.getUniqueId()).updatePlaytime();

        player.updateInventory();
        player.setGameMode(GameMode.CREATIVE);

        headstaffMembers.put(player.getUniqueId(), staff);
        enableVanish(player);
    }

    private int getItemSlot(Player player, StaffItem item) {
        User user = getInstance().getUserManager().getByUUID(player.getUniqueId());
        Map<String, Integer> slots = user.getModModeSlots();
        return slots.getOrDefault(item.getName(), item.getSlot());
    }

    public void disableStaff(Player player) {
        Staff staff = staffMembers.get(player.getUniqueId());

        if (staff != null) {
            PlayerInventory inventory = player.getInventory();

            inventory.setContents(staff.getContents());
            inventory.setArmorContents(staff.getArmorContents());

            for (PotionEffect effect : staff.getEffects()) {
                player.addPotionEffect(effect);
            }

            getInstance().getWaypointManager().disableStaffModules(player);
            if (staff.getActionBarTask() != null) staff.getActionBarTask().destroy();

            player.updateInventory();

            if (player.hasPermission("zeus.headstaff")) {
                player.setGameMode(GameMode.CREATIVE);
            } else {
                player.setGameMode(GameMode.SURVIVAL);
                player.setFlying(false);
            }

            staffMembers.remove(player.getUniqueId());
            staffBuild.remove(player.getUniqueId());
            if (isHeadVanished(player)) {
                disableHeadVanish(player);
            } else {
                disableVanish(player);
            }
        }
    }

    public void disableHeadStaff(Player player) {
        Staff staff = headstaffMembers.get(player.getUniqueId());

        if (staff != null) {
            PlayerInventory inventory = player.getInventory();

            inventory.setContents(staff.getContents());
            inventory.setArmorContents(staff.getArmorContents());

            for (PotionEffect effect : staff.getEffects()) {
                player.addPotionEffect(effect);
            }

            getInstance().getWaypointManager().disableStaffModules(player);
            if (staff.getActionBarTask() != null) staff.getActionBarTask().destroy();

            player.updateInventory();
            player.setGameMode(staff.getGameMode());

            headstaffMembers.remove(player.getUniqueId());
            headstaffbuild.remove(player.getUniqueId());
            if (isHeadVanished(player)) {
                disableHeadVanish(player);
            } else {
                disableVanish(player);
            }
        }
    }

    public void enableVanish(Player player) {
        hvanished.remove(player.getUniqueId());
        vanished.add(player.getUniqueId());
        Utils.setCollidesWithEntities(player, false);

        getInstance().getTeamManager().checkTeamSorting(player.getUniqueId());

        if (isStaffEnabled(player) || isHeadStaffEnabled(player)) {
            for (StaffItem item : staffItems.values()) {
                if (item.getAction() == StaffItemAction.VANISH_OFF) {
                    setItemInConfiguredSlot(player, item.getItem(), getItemSlot(player, item));
                }
            }
        }

        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            if (onlinePlayer.hasPermission("azurite.vanish") &&
                    !hideStaff.contains(onlinePlayer.getUniqueId())) continue;
            onlinePlayer.hidePlayer(player);
        }
    }

    public void disableVanish(Player player) {
        vanished.remove(player.getUniqueId());
        Utils.setCollidesWithEntities(player, true);

        getInstance().getTeamManager().checkTeamSorting(player.getUniqueId());

        if (isHeadStaffEnabled(player) || isStaffEnabled(player)) {
            for (StaffItem item : staffItems.values()) {
                if (item.getAction() == StaffItemAction.VANISH_ON) {
                    setItemInConfiguredSlot(player, item.getItem(), getItemSlot(player, item));
                }
            }
        }

        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            onlinePlayer.showPlayer(player);
        }
    }

    public void enableHeadVanish(Player player) {
        vanished.remove(player.getUniqueId());
        hvanished.add(player.getUniqueId());
        Utils.setCollidesWithEntities(player, false);

        getInstance().getTeamManager().checkTeamSorting(player.getUniqueId());

        // Update visibility: only other head-vanished can see this player
        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            if (onlinePlayer.getUniqueId().equals(player.getUniqueId())) continue;
            if (isHeadVanished(onlinePlayer)) {
                onlinePlayer.showPlayer(player);
                player.showPlayer(onlinePlayer);
            } else {
                onlinePlayer.hidePlayer(player);
            }
        }
    }

    public void disableHeadVanish(Player player) {
        hvanished.remove(player.getUniqueId());
        vanished.remove(player.getUniqueId());
        Utils.setCollidesWithEntities(player, true);

        getInstance().getTeamManager().checkTeamSorting(player.getUniqueId());

        if (isHeadStaffEnabled(player) || isStaffEnabled(player)) {
            for (StaffItem item : staffItems.values()) {
                if (item.getAction() == StaffItemAction.VANISH_ON) {
                    setItemInConfiguredSlot(player, item.getItem(), getItemSlot(player, item));
                }
            }
        }

        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            onlinePlayer.showPlayer(player);
        }
    }

    public void freezePlayer(Player player) {
        player.setWalkSpeed(0F);
        player.setFoodLevel(0);
        player.setSprinting(false);
        player.setAllowFlight(false);
        player.setFlying(false);
        player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP, Integer.MAX_VALUE, 128));
        frozen.add(player.getUniqueId());
        freezeDecisions.put(player.getUniqueId(), FreezeDecision.UNDECIDED);
    }

    public void unfreezePlayer(Player player) {
        player.setWalkSpeed(0.2F);
        player.setFoodLevel(20);
        player.setSprinting(false);
        player.setAllowFlight(false);
        player.setFlying(false);
        player.removePotionEffect(PotionEffectType.JUMP);
        frozen.remove(player.getUniqueId());
        freezeDecisions.remove(player.getUniqueId());
    }

    public FreezeDecision getFreezeDecision(UUID uuid) {
        return freezeDecisions.getOrDefault(uuid, FreezeDecision.UNDECIDED);
    }

    public void setFreezeDecision(UUID uuid, FreezeDecision decision) {
        if (decision == null) {
            freezeDecisions.remove(uuid);
            return;
        }
        freezeDecisions.put(uuid, decision);
    }

    public boolean isWaitingFreezeDecision(Player player) {
        return getFreezeDecision(player.getUniqueId()) == FreezeDecision.UNDECIDED;
    }

    public boolean isFreezeChat(Player player) {
        return getFreezeDecision(player.getUniqueId()) == FreezeDecision.SCREENSHARE && isFrozen(player);
    }

    public void broadcastFreezeDecision(Player target, FreezeDecision decision) {
        String path;

        switch (decision) {
            case ADMITTED:
                path = "FREEZE_COMMAND.STAFF_DECISIONS.ADMIT";
                break;
            case SCREENSHARE:
                path = "FREEZE_COMMAND.STAFF_DECISIONS.SCREENSHARE";
                break;
            default:
                return;
        }

        String rawMessage = getLanguageConfig().getString(path);
        String rawClickText = "";
        String rawCommand = "";

        if (decision == FreezeDecision.ADMITTED) {
            rawClickText = getLanguageConfig().getString("FREEZE_COMMAND.STAFF_DECISIONS.ADMIT_CLICK_TEXT", "");
            rawCommand = getLanguageConfig().getString("FREEZE_COMMAND.STAFF_DECISIONS.ADMIT_COMMAND", "");
        }

        for (Player staff : Bukkit.getOnlinePlayers()) {
            if (!staff.hasPermission("zeus.staff")) continue;

            String coloredMessage = "";
            if (rawMessage != null && !rawMessage.isEmpty()) {
                coloredMessage = CC.t(rawMessage
                        .replace("%player%", target.getName())
                        .replace("%staff%", staff.getName()));
            }

            boolean hasClickable = decision == FreezeDecision.ADMITTED
                    && rawClickText != null && !rawClickText.isEmpty()
                    && rawCommand != null && !rawCommand.isEmpty();

            if (hasClickable) {
                String staffClickText = CC.t(rawClickText
                        .replace("%player%", target.getName())
                        .replace("%staff%", staff.getName()));
                String runCommand = rawCommand
                        .replace("%player%", target.getName())
                        .replace("%staff%", staff.getName());

                BaseComponent[] baseComponents = coloredMessage.isEmpty()
                        ? new BaseComponent[0]
                        : TextComponent.fromLegacyText(coloredMessage);
                BaseComponent[] clickableComponents = TextComponent.fromLegacyText(staffClickText);

                for (BaseComponent component : clickableComponents) {
                    component.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, runCommand));
                }

                BaseComponent[] combined = new BaseComponent[baseComponents.length + clickableComponents.length];
                System.arraycopy(baseComponents, 0, combined, 0, baseComponents.length);
                System.arraycopy(clickableComponents, 0, combined, baseComponents.length, clickableComponents.length);
                staff.spigot().sendMessage(combined);
                continue;
            }

            if (!coloredMessage.isEmpty()) {
                staff.sendMessage(coloredMessage);
            }
        }

        String consoleMessage = "";

        if (rawMessage != null && !rawMessage.isEmpty()) {
            consoleMessage = CC.t(rawMessage.replace("%player%", target.getName()).replace("%staff%", "Console"));
        }

        if (decision == FreezeDecision.ADMITTED && rawClickText != null && !rawClickText.isEmpty()) {
            consoleMessage += CC.t(rawClickText.replace("%player%", target.getName()).replace("%staff%", "Console"));
        }

        if (!consoleMessage.isEmpty()) {
            Bukkit.getConsoleSender().sendMessage(consoleMessage);
        }
    }

    public boolean isStaff(Player player) {
        if (player == null) return false;
        return player.isOp()
                || player.hasPermission("azurite.staff")
                || player.hasPermission("azurite.head.staff")
                || player.hasPermission("zeus.staff")
                || player.hasPermission("zeus.headstaff");
    }

    public void recordStaffLog(Player staff, StaffLogType type) {
        recordStaffLog(staff, type, Collections.emptyMap());
    }

    public void recordStaffLog(Player staff, StaffLogType type, Map<String, String> extraPlaceholders) {
        if (staff == null || type == null) return;

        Map<String, String> placeholders = new HashMap<>(createBasePlaceholders(staff));
        if (extraPlaceholders != null && !extraPlaceholders.isEmpty()) {
            placeholders.putAll(extraPlaceholders);
        }

        String descriptionTemplate = getLanguageConfig().getString(type.getDescriptionPath());
        if (descriptionTemplate == null || descriptionTemplate.isEmpty()) {
            descriptionTemplate = "%staff% performed " + type.name().toLowerCase(Locale.ROOT).replace("_", " ");
        }

        String formattedMessage = applyPlaceholders(descriptionTemplate, placeholders);

        Deque<StaffLogEntry> logs = staffLogs.computeIfAbsent(staff.getUniqueId(), key -> new LinkedList<>());
        synchronized (logs) {
            logs.addFirst(new StaffLogEntry(type, formattedMessage, System.currentTimeMillis()));
            while (logs.size() > maxStaffLogs) {
                logs.removeLast();
            }
        }
        staffLogNames.put(staff.getUniqueId(), staff.getName());

        broadcastStaffAlert(type, placeholders);
    }

    private void broadcastStaffAlert(StaffLogType type, Map<String, String> placeholders) {
        List<String> alerts = getLanguageConfig().getStringList(type.getAlertPath());
        if (alerts == null || alerts.isEmpty()) return;

        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!online.isOp()) continue;
            if (!isStaffLogAlertsEnabled(online)) continue;
            for (String line : alerts) {
                if (line == null || line.isEmpty()) continue;
                online.sendMessage(applyPlaceholders(line, placeholders));
            }
        }

        for (String line : alerts) {
            if (line == null || line.isEmpty()) continue;
            Bukkit.getConsoleSender().sendMessage(applyPlaceholders(line, placeholders));
        }
    }

    private Map<String, String> createBasePlaceholders(Player staff) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%staff%", staff.getName());
        placeholders.put("%player%", staff.getName());
        placeholders.put("%rank-prefix%", CC.t(getInstance().getRankHook().getRankPrefix(staff)));
        placeholders.put("%rank-color%", CC.t(getInstance().getRankHook().getRankColor(staff)));
        placeholders.put("%world%", staff.getWorld().getName());
        placeholders.put("%x%", String.valueOf(staff.getLocation().getBlockX()));
        placeholders.put("%y%", String.valueOf(staff.getLocation().getBlockY()));
        placeholders.put("%z%", String.valueOf(staff.getLocation().getBlockZ()));
        placeholders.put("%location%", staff.getWorld().getName()
                + " " + staff.getLocation().getBlockX()
                + ", " + staff.getLocation().getBlockY()
                + ", " + staff.getLocation().getBlockZ());
        placeholders.put("%coords%", staff.getLocation().getBlockX()
                + ", " + staff.getLocation().getBlockY()
                + ", " + staff.getLocation().getBlockZ());
        return placeholders;
    }

    private String applyPlaceholders(String text, Map<String, String> placeholders) {
        if (text == null || text.isEmpty()) {
            return "";
        }

        String result = text;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            String value = entry.getValue() == null ? "" : entry.getValue();
            result = result.replace(entry.getKey(), value);
        }
        return CC.t(result);
    }

    public List<StaffLogEntry> getStaffLogs(UUID uuid) {
        Deque<StaffLogEntry> logs = staffLogs.get(uuid);
        if (logs == null || logs.isEmpty()) {
            return Collections.emptyList();
        }

        List<StaffLogEntry> entries;
        synchronized (logs) {
            entries = new ArrayList<>(logs);
        }
        return entries;
    }

    public boolean hasStaffLogs(UUID uuid) {
        Deque<StaffLogEntry> logs = staffLogs.get(uuid);
        return logs != null && !logs.isEmpty();
    }

    public UUID findLoggedStaffUuid(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }

        for (Map.Entry<UUID, String> entry : staffLogNames.entrySet()) {
            String stored = entry.getValue();
            if (stored != null && stored.equalsIgnoreCase(name)) {
                return entry.getKey();
            }
        }

        Player online = Bukkit.getPlayerExact(name);
        return online != null ? online.getUniqueId() : null;
    }

    public String getLoggedStaffName(UUID uuid) {
        if (uuid == null) {
            return null;
        }

        String name = staffLogNames.get(uuid);
        if (name != null) {
            return name;
        }

        Player player = Bukkit.getPlayer(uuid);
        return player != null ? player.getName() : null;
    }

    public StaffItem getItem(ItemStack item) {
        List<String> lore = Collections.emptyList();
        String name = "";

        if (item.hasItemMeta()) {
            ItemMeta meta = item.getItemMeta();

            if (meta.hasLore()) {
                lore = meta.getLore();
            }

            if (meta.hasDisplayName()) {
                name = meta.getDisplayName();
            }
        }

        return staffItems.get(new Pair<>(name, lore));
    }

    public StaffItem getItemByName(String name) {
        for (StaffItem item : staffItems.values()) {
            if (item.getName().equalsIgnoreCase(name)) {
                return item;
            }
        }
        return null;
    }

    public boolean isVanished(Player player) {
        return vanished.contains(player.getUniqueId()) || hvanished.contains(player.getUniqueId());
    }

    public boolean isHeadVanished(Player player) {
        return hvanished.contains(player.getUniqueId());
    }

    public boolean isStaffEnabled(Player player) {
        return staffMembers.containsKey(player.getUniqueId());
    }

    public boolean isHeadStaffEnabled(Player player) {
        return headstaffMembers.containsKey(player.getUniqueId());
    }

    public boolean isStaffBuild(Player player) {
        return staffBuild.contains(player.getUniqueId());
    }
    public boolean isHeadStaffBuild(Player player) {
        return headstaffbuild.contains(player.getUniqueId());
    }

    public boolean isHideStaff(Player player) {
        return hideStaff.contains(player.getUniqueId());
    }

    public boolean isFrozen(Player player) {
        return frozen.contains(player.getUniqueId());
    }

    public boolean isStaffLogAlertsEnabled(Player player) {
        return player != null && !staffLogAlertsDisabled.contains(player.getUniqueId());
    }

    public boolean toggleStaffLogAlerts(Player player) {
        if (player == null) return false;
        UUID uuid = player.getUniqueId();
        if (staffLogAlertsDisabled.remove(uuid)) {
            return true;
        }
        staffLogAlertsDisabled.add(uuid);
        return false;
    }
}
