package me.keano.azurite.modules.staff.listener;

import me.keano.azurite.modules.framework.Module;
import me.keano.azurite.modules.staff.StaffManager;
import me.keano.azurite.modules.staff.extra.StaffItem;
import me.keano.azurite.modules.staff.extra.StaffItemAction;
import me.keano.azurite.modules.staff.extra.StaffLogType;
import me.keano.azurite.modules.staff.menu.InspectionMenu;
import me.keano.azurite.modules.staff.menu.SilentViewMenu;
import me.keano.azurite.modules.timers.listeners.playertimers.CombatTimer;
import me.keano.azurite.utils.CC;
import me.keano.azurite.utils.Tasks;
import me.keano.azurite.utils.Utils;
import me.keano.azurite.utils.extra.Cooldown;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.Material;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import java.util.regex.Pattern;

public class StaffListener extends Module<StaffManager> {

    private static final Pattern COORD_PATTERN = Pattern.compile("^-?\\d+(\\.\\d+)?$");

    private final Cooldown interactCooldown;
    private final List<String> disabledFrozenCommands;

    public StaffListener(StaffManager manager) {
        super(manager);
        this.interactCooldown = new Cooldown(manager);
        this.disabledFrozenCommands = getConfig().getStringList("STAFF_MODE.DISABLED_COMMANDS_FROZEN");
    }

    // ========= Helpers =========
    private boolean isAnyStaffEnabled(Player p) {
        return getManager().isStaffEnabled(p) || getManager().isHeadStaffEnabled(p);
    }
    private boolean isAnyVanished(Player p) {
        return getManager().isVanished(p) || getManager().isHeadVanished(p);
    }
    private boolean hasStaffPowers(Player p) {
        return isAnyStaffEnabled(p) || isAnyVanished(p);
    }
    // Whitelist para dejar pasar herramientas que otros plugins usan (WE/compass).
    private boolean isWhitelistedTool(ItemStack it) {
        if (it == null) return false;
        Material m = it.getType();
        String n = m.name();
        if (n.equals("COMPASS")) return true;
        if (n.equals("WOOD_AXE")) return true;        // legacy pre-1.13
        if (n.endsWith("_AXE")) return true;          // WOOD_AXE, STONE_AXE, IRON_AXE, GOLD_AXE, DIAMOND_AXE
        return false;
    }

    // ========= Frozen =========
    @EventHandler(ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        Player player = e.getPlayer();
        if (getManager().isFrozen(player)) {
            for (String disabled : disabledFrozenCommands) {
                if (!e.getMessage().contains(disabled)) continue;
                e.setCancelled(true);
                player.sendMessage(getLanguageConfig().getString("STAFF_MODE.NOT_ALLOWED_COMMAND"));
                break;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onStaffCommandLog(PlayerCommandPreprocessEvent e) {
        Player player = e.getPlayer();
        if (!getManager().isStaff(player)) return;

        String message = e.getMessage();
        if (message.length() <= 1) return;

        String raw = message.substring(1).trim();
        if (raw.isEmpty()) return;

        String[] tokens = raw.split("\\s+");
        if (tokens.length == 0) return;

        String base = tokens[0].toLowerCase(Locale.ROOT);
        String[] args = new String[tokens.length - 1];
        if (tokens.length > 1) {
            System.arraycopy(tokens, 1, args, 0, tokens.length - 1);
        }

        switch (base) {
            case "tp":
            case "teleport":
            case "tpo":
                handleTeleportCommand(player, raw, args);
                break;
            case "tphere":
            case "tpahere":
            case "s":
            case "bring":
                handleTeleportHereCommand(player, raw, args);
                break;
            case "tppos":
                handleTeleportPosCommand(player, raw, args);
                break;
            case "randomtp":
            case "rtp":
                handleRandomTeleportCommand(player, raw, args);
                break;
            case "gamemode":
            case "gm":
            case "gmc":
            case "gms":
            case "gma":
            case "gmsp":
                handleGamemodeCommand(player, base, raw, args);
                break;
            case "invsee":
            case "openinv":
            case "inventory":
            case "inv":
                handleInventoryCommand(player, raw, args);
                break;
            default:
                break;
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamageFrozen(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player && getManager().isFrozen((Player) e.getEntity())) e.setCancelled(true);
    }

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        if (getManager().isFrozen(e.getPlayer())) e.setTo(e.getFrom());
    }

    @EventHandler(ignoreCancelled = true)
    public void onDropFrozen(PlayerDropItemEvent e) {
        if (getManager().isFrozen(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickupFrozen(PlayerPickupItemEvent e) {
        if (getManager().isFrozen(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onClickFrozen(PlayerInteractEvent e) {
        if (getManager().isFrozen(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onQuitFrozenMessage(PlayerQuitEvent e) {
        Player player = e.getPlayer();
        if (!getManager().isFrozen(player)) return;

        List<String> messages = getLanguageConfig().getStringList("STAFF_MODE.LOGOUT_FROZEN");
        if (messages == null || messages.isEmpty()) return;

        String rankPrefix = CC.t(getInstance().getRankHook().getRankPrefix(player));
        String rankColor = CC.t(getInstance().getRankHook().getRankColor(player));

        for (Player staff : Bukkit.getOnlinePlayers()) {
            if (!staff.hasPermission("zeus.staff")) continue;
            for (String msg : messages) {
                String out = msg.replace("%player%", player.getName())
                        .replace("%rank-prefix%", rankPrefix)
                        .replace("%rank-color%", rankColor);
                staff.sendMessage(out);
            }
            staff.playSound(staff.getLocation(), Sound.NOTE_BASS, 1.0F, 1.0F);
        }
    }

    // ========= Tab hide =========
    @EventHandler(ignoreCancelled = true)
    public void onTab(PlayerChatTabCompleteEvent e) {
        for (UUID uuid : getManager().getStaffMembers().keySet()) {
            Player staff = Bukkit.getPlayer(uuid);
            if (staff != null) e.getTabCompletions().remove(staff.getName());
        }
    }
    @EventHandler(ignoreCancelled = true)
    public void onHeadTab(PlayerChatTabCompleteEvent e) {
        for (UUID uuid : getManager().getHeadstaffMembers().keySet()) {
            Player staff = Bukkit.getPlayer(uuid);
            if (staff != null) e.getTabCompletions().remove(staff.getName());
        }
    }

    // ========= Interactions =========
    // MONITOR + ignoreCancelled=false: corre aunque otro plugin cancele y no interfieres.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onClick(PlayerInteractEvent e) {
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;

        Player player = e.getPlayer();
        if (!isAnyStaffEnabled(player)) return;

        // 1.8: usa primero el item del evento; si es null, usa la mano del manager
        ItemStack hand = e.getItem();
        if (hand == null) hand = getManager().getItemInHand(player);

        // Deja pasar brújula y hachas (herramientas de WorldEdit y similares).
        if (isWhitelistedTool(hand)) return;

        // Solo procesa si es uno de tus StaffItem. No cancelar el evento.
        StaffItem staffItem = hand == null ? null : getManager().getItem(hand);
        if (staffItem == null) return;

        if (interactCooldown.hasCooldown(player)) return;
        interactCooldown.applyCooldownTicks(player, 100);

        handleClick(player); // ejecuta acción de la herramienta de staff sin cancelar el click.
    }

    @EventHandler(ignoreCancelled = true)
    public void onInspect(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof Player)) return;

        Player player = e.getPlayer();
        Player clicked = (Player) e.getRightClicked();
        if (!isAnyStaffEnabled(player)) return;

        ItemStack hand = getManager().getItemInHand(player);
        StaffItem staffItem = hand == null ? null : getManager().getItem(hand);
        if (staffItem == null || staffItem.getAction() == null || interactCooldown.hasCooldown(player)) return;

        interactCooldown.applyCooldownTicks(player, 100);

        if (staffItem.getAction() == StaffItemAction.INSPECTION) {
            new InspectionMenu(getInstance().getMenuManager(), player, clicked).open();
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%target%", clicked.getName());
            placeholders.put("%command%", "Inventory Inspect");
            getManager().recordStaffLog(player, StaffLogType.INVENTORY_INSPECT, placeholders);
        } else if (staffItem.getAction() == StaffItemAction.FREEZE) {
            player.chat("/freeze " + clicked.getName());
        } else if (!staffItem.getCommand().isEmpty() && staffItem.getAction() == StaffItemAction.INTERACT_PLAYER) {
            player.chat(staffItem.getCommand().replace("%player%", clicked.getName()));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player)) return;
        if (hasStaffPowers((Player) e.getDamager())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamageStaff(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player && hasStaffPowers((Player) e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventory(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        Player p = (Player) e.getWhoClicked();
        boolean blockStaff = getManager().isStaffEnabled(p) && !getManager().isStaffBuild(p);
        boolean blockHead = getManager().isHeadStaffEnabled(p) && !getManager().isHeadStaffBuild(p);
        if (blockStaff || blockHead) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        boolean s = getManager().isStaffEnabled(p) && !getManager().isStaffBuild(p);
        boolean h = getManager().isHeadStaffEnabled(p) && !getManager().isHeadStaffBuild(p);
        if (s || h) {
            e.setCancelled(true);
            p.sendMessage(getLanguageConfig().getString("STAFF_MODE.DENY_BREAK"));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        boolean s = getManager().isStaffEnabled(p) && !getManager().isStaffBuild(p);
        boolean h = getManager().isHeadStaffEnabled(p) && !getManager().isHeadStaffBuild(p);
        if (s || h) {
            e.setCancelled(true);
            p.sendMessage(getLanguageConfig().getString("STAFF_MODE.DENY_PLACE"));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        Player p = e.getPlayer();
        boolean block = !getManager().isStaffBuild(p)
                && !getManager().isHeadStaffBuild(p)
                && (getManager().isStaffEnabled(p)
                || getManager().isHeadStaffEnabled(p)
                || getManager().isVanished(p)
                || getManager().isHeadVanished(p));
        if (block) {
            p.sendMessage(getLanguageConfig().getString("STAFF_MODE.DENY_DROP"));
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        Player p = (Player) e.getEntity();
        if (hasStaffPowers(p)) {
            e.setCancelled(true);
            e.setFoodLevel(20);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        if (hasStaffPowers(p)) {
            e.getDrops().clear();
            e.setDroppedExp(0);
            p.chat("/staff");
        }
    }

    // ========= Join / Quit / Kick =========
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if ((p.hasPermission("azurite.staff") || p.hasPermission("azurite.head.staff"))
                && getConfig().getBoolean("STAFF_MODE.STAFF_MODE_ON_JOIN")) {
            Tasks.execute(getManager(), () -> p.chat("/staff"));
        }
    }

    @EventHandler
    public void onKickStaff(PlayerKickEvent e) {
        Player p = e.getPlayer();
        if (isAnyStaffEnabled(p)) p.chat("/staff");
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        if (isAnyStaffEnabled(p)) p.chat("/staff");
    }

    // ========= Silent view =========
    @EventHandler
    public void onPick(PlayerPickupItemEvent e) {
        if (isAnyStaffEnabled(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onInspect(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getClickedBlock() == null) return;

        Player p = e.getPlayer();
        Block clicked = e.getClickedBlock();

        if (clicked.getState() instanceof InventoryHolder) {
            boolean staffSilent = getManager().isStaffEnabled(p) && isAnyVanished(p) && !getManager().isStaffBuild(p);
            boolean headSilent = (getManager().isHeadStaffEnabled(p) && isAnyVanished(p) && !getManager().isHeadStaffBuild(p))
                    || getManager().isHeadVanished(p);

            if (staffSilent || headSilent) {
                new SilentViewMenu(getInstance().getMenuManager(), p, ((InventoryHolder) clicked.getState()).getInventory()).open();
                e.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onPlate(PlayerInteractEvent e) {
        if (e.getAction() != Action.PHYSICAL) return;
        if (hasStaffPowers(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onKick(PlayerKickEvent e) {
        onKickStaff(e);
    }

    @EventHandler
    public void onJoinVanish(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (p.hasPermission("azurite.vanish")) return;

        for (UUID uuid : getManager().getVanished()) {
            Player v = Bukkit.getPlayer(uuid);
            if (v != null) p.hidePlayer(v);
        }
    }

    @EventHandler
    public void onJoinHeadVanish(PlayerJoinEvent e) {
        Player joiner = e.getPlayer();
        boolean joinerIsHeadVanished = getManager().isHeadVanished(joiner);

        for (UUID uuid : getManager().getHvanished()) {
            Player headHidden = Bukkit.getPlayer(uuid);
            if (headHidden == null) continue;
            if (joinerIsHeadVanished) joiner.showPlayer(headHidden);
            else joiner.hidePlayer(headHidden);
        }
    }

    // ========= Staff item actions =========
    private void handleClick(Player player) {
        ItemStack hand = getManager().getItemInHand(player);
        if (hand == null) return;

        StaffItem staffItem = getManager().getItem(hand);
        if (staffItem == null) return;

        StaffItemAction action = staffItem.getAction();

        if (action == StaffItemAction.VANISH_ON || action == StaffItemAction.VANISH_OFF) {
            handleVanishClick(player, action);
            return;
        }

        if (staffItem.getReplacement() != null) {
            StaffItem replacement = getManager().getItemByName(staffItem.getReplacement());
            if (replacement != null) getManager().setItemInHand(player, replacement.getItem());
        }

        if (!staffItem.getCommand().isEmpty()) player.chat(staffItem.getCommand());

        if (action != null) {
            switch (action) {
                case COMBAT_TP:
                    CombatTimer combatTimer = getInstance().getTimerManager().getCombatTimer();
                    List<Player> combatTagged = Bukkit.getOnlinePlayers().stream()
                            .filter(combatTimer::hasTimer)
                            .collect(Collectors.toList());
                    if (combatTagged.isEmpty()) {
                        player.sendMessage(getLanguageConfig().getString("STAFF_MODE.COMBAT_TP_EMPTY"));
                        return;
                    }
                    Player target = combatTagged.get(ThreadLocalRandom.current().nextInt(combatTagged.size()));
                    player.teleport(target);
                    Map<String, String> combatPlaceholders = new HashMap<>();
                    combatPlaceholders.put("%target%", target.getName());
                    combatPlaceholders.put("%target-world%", target.getWorld().getName());
                    combatPlaceholders.put("%target-coords%", target.getLocation().getBlockX()
                            + ", " + target.getLocation().getBlockY()
                            + ", " + target.getLocation().getBlockZ());
                    combatPlaceholders.put("%command%", "Combat TP");
                    getManager().recordStaffLog(player, StaffLogType.COMBAT_TELEPORT, combatPlaceholders);
                    break;
                case FREEZE:
                    player.chat(staffItem.getCommand());
                    break;
                case INSPECTION:
                case INTERACT_PLAYER:
                default:
                    break;
            }
        }
    }

    private void handleTeleportCommand(Player player, String rawCommand, String[] args) {
        if (args.length == 0) return;

        if (isCoordinateSet(args, 0)) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%coords%", String.join(" ", args));
            placeholders.put("%command%", "/" + rawCommand);
            getManager().recordStaffLog(player, StaffLogType.TELEPORT_COORDS, placeholders);
            return;
        }

        if (args.length >= 4 && !isCoordinateToken(args[0]) && isCoordinateSet(args, 1)) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%target%", args[0]);
            placeholders.put("%coords%", joinArgs(args, 1));
            placeholders.put("%command%", "/" + rawCommand);
            getManager().recordStaffLog(player, StaffLogType.TELEPORT_PLAYER_TO_COORDS, placeholders);
            return;
        }

        if (args.length == 1) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%target%", args[0]);
            placeholders.put("%command%", "/" + rawCommand);
            getManager().recordStaffLog(player, StaffLogType.TELEPORT_TO_PLAYER, placeholders);
            return;
        }

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%target%", args[0]);
        placeholders.put("%destination%", args[1]);
        placeholders.put("%command%", "/" + rawCommand);

        if (args[1].equalsIgnoreCase(player.getName())) {
            getManager().recordStaffLog(player, StaffLogType.TELEPORT_PLAYER_TO_SELF, placeholders);
            return;
        }

        getManager().recordStaffLog(player, StaffLogType.TELEPORT_PLAYER_TO_PLAYER, placeholders);
    }

    private void handleTeleportHereCommand(Player player, String rawCommand, String[] args) {
        if (args.length == 0) return;
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%target%", args[0]);
        placeholders.put("%command%", "/" + rawCommand);
        getManager().recordStaffLog(player, StaffLogType.TELEPORT_PLAYER_TO_SELF, placeholders);
    }

    private void handleTeleportPosCommand(Player player, String rawCommand, String[] args) {
        if (args.length == 0) return;
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%coords%", String.join(" ", args));
        placeholders.put("%command%", "/" + rawCommand);
        getManager().recordStaffLog(player, StaffLogType.TELEPORT_COORDS, placeholders);
    }

    private void handleRandomTeleportCommand(Player player, String rawCommand, String[] args) {
        Map<String, String> placeholders = new HashMap<>();
        if (args.length > 0) {
            placeholders.put("%target%", args[0]);
        }
        placeholders.put("%command%", "/" + rawCommand);
        getManager().recordStaffLog(player, StaffLogType.RANDOM_TELEPORT, placeholders);
    }

    private void handleGamemodeCommand(Player player, String baseCommand, String rawCommand, String[] args) {
        GameMode mode = parseGamemode(baseCommand, args);
        if (mode == null) return;

        int targetIndex = (baseCommand.equals("gamemode") || baseCommand.equals("gm")) ? 1 : 0;
        String target = player.getName();
        if (args.length > targetIndex) {
            target = args[targetIndex];
        }

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%gamemode%", mode.name());
        placeholders.put("%gamemode-display%", Utils.convertName(PotionEffectType.getByName(mode.name())));
        placeholders.put("%target%", target);
        placeholders.put("%command%", "/" + rawCommand);

        getManager().recordStaffLog(player, StaffLogType.GAMEMODE_CHANGE, placeholders);
    }

    private void handleInventoryCommand(Player player, String rawCommand, String[] args) {
        if (args.length == 0) return;
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%target%", args[0]);
        placeholders.put("%command%", "/" + rawCommand);
        getManager().recordStaffLog(player, StaffLogType.INVENTORY_INSPECT, placeholders);
    }

    private boolean isCoordinateSet(String[] args, int startIndex) {
        if (args.length <= startIndex + 2) {
            return false;
        }
        return isCoordinateToken(args[startIndex])
                && isCoordinateToken(args[startIndex + 1])
                && isCoordinateToken(args[startIndex + 2]);
    }

    private boolean isCoordinateToken(String token) {
        if (token == null || token.isEmpty()) return false;
        String trimmed = token.toLowerCase(Locale.ROOT);
        if (trimmed.startsWith("~") || trimmed.startsWith("^")) {
            trimmed = trimmed.substring(1);
        }
        if (trimmed.isEmpty()) {
            return true;
        }
        return COORD_PATTERN.matcher(trimmed).matches();
    }

    private String joinArgs(String[] args, int start) {
        StringBuilder builder = new StringBuilder();
        for (int i = start; i < args.length; i++) {
            if (builder.length() > 0) {
                builder.append(' ');
            }
            builder.append(args[i]);
        }
        return builder.toString();
    }

    private GameMode parseGamemode(String baseCommand, String[] args) {
        switch (baseCommand) {
            case "gmc":
                return GameMode.CREATIVE;
            case "gms":
                return GameMode.SURVIVAL;
            case "gma":
                return GameMode.ADVENTURE;
            case "gmsp":
                return GameMode.SPECTATOR;
            default:
                if (args.length == 0) {
                    return null;
                }
                String value = args[0].toLowerCase(Locale.ROOT);
                if (value.equals("0") || value.startsWith("s")) {
                    return GameMode.SURVIVAL;
                }
                if (value.equals("1") || value.startsWith("c")) {
                    return GameMode.CREATIVE;
                }
                if (value.equals("2") || value.startsWith("a")) {
                    return GameMode.ADVENTURE;
                }
                if (value.equals("3") || value.startsWith("sp") || value.startsWith("spec")) {
                    return GameMode.SPECTATOR;
                }
                return null;
        }
    }

    private void handleVanishClick(Player player, StaffItemAction action) {
        switch (action) {
            case VANISH_ON:
                getManager().enableVanish(player);
                StaffItem offItem = getManager().getItemByName("VANISH_OFF");
                if (offItem != null) getManager().setItemInHand(player, offItem.getItem());
                Map<String, String> enablePlaceholders = new HashMap<>();
                enablePlaceholders.put("%target%", player.getName());
                getManager().recordStaffLog(player, StaffLogType.VANISH_ON, enablePlaceholders);
                break;
            case VANISH_OFF:
                getManager().disableVanish(player);
                StaffItem nextItem = getManager().getItemByName("VANISH_ON");
                if (nextItem != null) getManager().setItemInHand(player, nextItem.getItem());
                Map<String, String> disablePlaceholders = new HashMap<>();
                disablePlaceholders.put("%target%", player.getName());
                getManager().recordStaffLog(player, StaffLogType.VANISH_OFF, disablePlaceholders);
                break;
        }
    }
}
