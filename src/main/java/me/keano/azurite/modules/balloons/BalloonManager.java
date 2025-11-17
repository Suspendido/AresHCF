package me.keano.azurite.modules.balloons;

import lombok.Getter;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import me.keano.azurite.HCF;
import me.keano.azurite.modules.balloons.handler.BalloonHandler;
import me.keano.azurite.modules.balloons.listener.BalloonListener;
import me.keano.azurite.modules.balloons.menu.admin.BalloonAdminMenu;
import me.keano.azurite.modules.balloons.menu.player.BalloonStorageMenu;
import me.keano.azurite.modules.balloons.spawner.BalloonSpawner;
import me.keano.azurite.modules.balloons.task.BalloonPulseTask;
import me.keano.azurite.modules.framework.Manager;
import me.keano.azurite.utils.CC;
import me.keano.azurite.utils.ItemUtils;
import me.keano.azurite.utils.Logger;
import me.keano.azurite.utils.Tasks;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.BiFunction;
import java.lang.reflect.Field;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 27/9/2025
 * Project: Ares
 */

@Getter
public class BalloonManager extends Manager {

    public static final String CONFIG_PATH = "BALLOONS";
    private static final String TYPES_PATH = CONFIG_PATH + ".TYPES";
    private static final String ID_PREFIX = "Balloon ID:";

    private final Map<String, Balloon> balloons;
    private final Map<UUID, BalloonContext> activeBalloons;
    private final Map<UUID, ItemStack> storedBalloonItems;
    private final Map<UUID, BalloonInputSession> pendingInputs;

    private final BalloonHandler handler;
    private final BalloonSpawner spawner;

    private BalloonPulseTask ticker;

    private String menuTitle;

    private String messageEquipped;
    private String messageRemoved;
    private String messageLost;
    private String messageBlocked;
    private String messageObtained;
    private String messageUnavailable;

    private String soundEquip;
    private String soundRemove;
    private String soundObtain;
    private String soundBlocked;
    public BalloonManager(HCF instance) {
        super(instance);
        this.balloons = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        this.activeBalloons = new HashMap<>();
        this.storedBalloonItems = new HashMap<>();
        this.pendingInputs = new HashMap<>();
        this.handler = new BalloonHandler();
        this.spawner = new BalloonSpawner(this);

        ensureDefaults();
        loadFromConfig();

        registerListener(new BalloonListener(this));
        startTicker();
    }

    @Override
    public void disable() {
        if (ticker != null) {
            ticker.cancel();
            ticker = null;
        }

        Iterator<Map.Entry<UUID, BalloonContext>> iterator = activeBalloons.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, BalloonContext> entry = iterator.next();
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                handler.removeEffects(player, entry.getValue().getBalloon());
            }
            spawner.destroy(entry.getValue());
            iterator.remove();
        }
        pendingInputs.clear();

        if (!storedBalloonItems.isEmpty()) {
            for (Map.Entry<UUID, ItemStack> entry : new HashMap<>(storedBalloonItems).entrySet()) {
                Player player = Bukkit.getPlayer(entry.getKey());
                if (player != null && entry.getValue() != null) {
                    ItemUtils.giveItem(player, entry.getValue().clone(), player.getLocation());
                }
            }
            storedBalloonItems.clear();
        }
    }

    @Override
    public void reload() {
        loadFromConfig();
    }

    public void openPlayerMenu(Player player) {
        if (balloons.isEmpty()) {
            if (messageUnavailable != null && !messageUnavailable.isEmpty()) {
                player.sendMessage(CC.t(messageUnavailable));
            }
            return;
        }
        new BalloonStorageMenu(getInstance().getMenuManager(), player, this).open();
    }

    public void openAdminMenu(Player player) {
        new BalloonAdminMenu(getInstance().getMenuManager(), player, this).open();
    }

    public void giveBalloonItem(Player player, Balloon balloon) {
        ItemStack item = createBalloonItem(balloon);
        ItemUtils.giveItem(player, item, player.getLocation());
        if (messageObtained != null && !messageObtained.isEmpty()) {
            player.sendMessage(apply(balloon, player, messageObtained));
        }
        playSound(player, soundObtain, false);
    }

    public void toggleBalloon(Player player, Balloon balloon) {
        BalloonContext current = activeBalloons.get(player.getUniqueId());
        if (current != null) {
            if (current.getBalloon().getId().equalsIgnoreCase(balloon.getId())) {
                removeBalloon(player, true);
                return;
            }
            removeBalloon(player, false);
        }
        spawnBalloon(player, balloon, true);
    }

    public boolean hasBalloonItem(Player player, String id) {
        if (id == null) return false;
        ItemStack stored = storedBalloonItems.get(player.getUniqueId());
        if (stored != null) {
            Balloon storedBalloon = getBalloonFromItem(stored);
            if (storedBalloon != null && storedBalloon.getId().equalsIgnoreCase(id)) {
                return true;
            }
        }
        for (ItemStack item : player.getInventory().getContents()) {
            Balloon balloon = getBalloonFromItem(item);
            if (balloon != null && balloon.getId().equalsIgnoreCase(id)) {
                return true;
            }
        }
        return false;
    }

    public boolean isActive(Player player, String id) {
        BalloonContext ctx = activeBalloons.get(player.getUniqueId());
        if (ctx == null || id == null) return false;
        return ctx.getBalloon().getId().equalsIgnoreCase(id);
    }

    public ItemStack getStoredBalloonItem(UUID uuid) {
        ItemStack stored = storedBalloonItems.get(uuid);
        return stored == null ? null : stored.clone();
    }

    public ItemStack storeBalloonItem(Player player, ItemStack stack, boolean notify) {
        if (player == null || stack == null || stack.getType() == Material.AIR) {
            return null;
        }
        Balloon balloon = getBalloonFromItem(stack);
        if (balloon == null) {
            return null;
        }

        ItemStack copy = stack.clone();
        copy.setAmount(1);
        ItemStack previous = storedBalloonItems.put(player.getUniqueId(), copy);

        BalloonContext ctx = activeBalloons.get(player.getUniqueId());
        if (ctx == null || !ctx.getBalloon().getId().equalsIgnoreCase(balloon.getId())) {
            removeBalloon(player, false);
            spawnBalloon(player, balloon, notify);
        }

        return previous == null ? null : previous.clone();
    }

    public ItemStack removeStoredBalloonItem(Player player, boolean notify) {
        ItemStack removed = storedBalloonItems.remove(player.getUniqueId());
        if (removed == null) {
            return null;
        }
        removeBalloon(player, notify);
        return removed.clone();
    }

    public Balloon getBalloonById(String id) {
        return balloons.get(id);
    }

    public void handleBlockedStorage(Player player) {
        if (messageBlocked != null && !messageBlocked.isEmpty()) {
            player.sendMessage(CC.t(messageBlocked));
        }
        playSound(player, soundBlocked, false);
        Tasks.execute(this, player::updateInventory);
    }

    public void handleBalloonDrop(Player player, Balloon balloon) {
        BalloonContext ctx = activeBalloons.get(player.getUniqueId());
        if (ctx != null && ctx.getBalloon().getId().equalsIgnoreCase(balloon.getId())) {
            removeBalloon(player, false);
        }
    }

    public void handleBalloonDeath(Player player) {
        ItemStack stored = storedBalloonItems.remove(player.getUniqueId());
        removeBalloon(player, false);
        if (stored != null && stored.getType() != Material.AIR) {
            player.getWorld().dropItemNaturally(player.getLocation(), stored.clone());
        }
    }

    public void handleBalloonQuit(Player player) {
        removeBalloon(player, false);
    }

    public void handleTeleport(Player player) {
        BalloonContext ctx = activeBalloons.get(player.getUniqueId());
        if (ctx == null) return;
        Vector eye = player.getEyeLocation().toVector();
        ctx.setPosition(eye.getX(), eye.getY() + 1.05D, eye.getZ());
        ctx.setVelocity(0.0D, 0.0D, 0.0D);
        ctx.resetAge();
        ctx.setLastPlayerPosition(player.getLocation().getX(), player.getLocation().getY(), player.getLocation().getZ());
        ctx.resetAfkState();
    }

    public void handleJoin(Player viewer) {
        if (viewer == null || !viewer.isOnline() || activeBalloons.isEmpty()) return;
        for (BalloonContext ctx : activeBalloons.values()) {
            Player owner = Bukkit.getPlayer(ctx.getOwner());
            if (owner == null || !owner.isOnline() || owner.isDead()) continue;
            if (!owner.getWorld().equals(viewer.getWorld())) continue;
            spawner.showTo(viewer, ctx);
        }
    }

    public Balloon getBalloonFromItem(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) return null;
        ItemMeta meta = item.getItemMeta();
        if (meta == null || !meta.hasLore()) return null;

        for (String line : meta.getLore()) {
            if (line == null) continue;
            String stripped = ChatColor.stripColor(line);
            if (stripped == null) continue;
            if (!stripped.startsWith(ID_PREFIX)) continue;
            String id = stripped.substring(ID_PREFIX.length()).trim();
            if (id.isEmpty()) continue;
            return balloons.get(id);
        }
        return null;
    }

    public void tickActiveBalloons() {
        if (activeBalloons.isEmpty()) return;
        Iterator<Map.Entry<UUID, BalloonContext>> iterator = activeBalloons.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, BalloonContext> entry = iterator.next();
            UUID uuid = entry.getKey();
            BalloonContext ctx = entry.getValue();
            Player player = Bukkit.getPlayer(uuid);

            if (player == null || !player.isOnline() || player.isDead()) {
                spawner.destroy(ctx);
                iterator.remove();
                continue;
            }

            if (!hasBalloonItem(player, ctx.getBalloon().getId())) {
                handler.removeEffects(player, ctx.getBalloon());
                spawner.destroy(ctx);
                iterator.remove();
                if (messageLost != null && !messageLost.isEmpty()) {
                    player.sendMessage(apply(ctx.getBalloon(), player, messageLost));
                }
                playSound(player, soundRemove, false);
                continue;
            }

            spawner.update(player, ctx);
        }
    }
    public boolean hasPendingInput(UUID uuid) {
        return pendingInputs.containsKey(uuid);
    }

    public void handleChatInput(Player player, String message) {
        BalloonInputSession session = pendingInputs.remove(player.getUniqueId());
        if (session == null) return;

        Tasks.execute(this, () -> {
            if (message.equalsIgnoreCase("cancel")) {
                player.sendMessage(CC.t("&cEditing cancelled."));
                if (session.getOnCancel() != null) {
                    session.getOnCancel().run();
                }
                return;
            }

            boolean success = session.getHandler().apply(player, message);
            if (success) {
                if (session.getOnComplete() != null) {
                    session.getOnComplete().run();
                }
            } else {
                pendingInputs.put(player.getUniqueId(), session);
            }
        });
    }

    public void requestInput(Player player, String prompt, BiFunction<Player, String, Boolean> handler, Runnable onComplete, Runnable onCancel) {
        player.closeInventory();
        player.sendMessage(CC.t("&dBalloons &7>> &f" + prompt));
        player.sendMessage(CC.t("&8Type &ccancel &8to cancel."));
        pendingInputs.put(player.getUniqueId(), new BalloonInputSession(handler, onComplete, onCancel));
    }

    public boolean createBalloonDefinition(String id, String displayName) {
        if (balloons.containsKey(id)) return false;

        String path = TYPES_PATH + "." + id + ".";
        getConfig().set(path + "DISPLAY_NAME", displayName);
        getConfig().set(path + "BALLOON_TEXTURE", "");
        getConfig().set(path + "ITEM.MATERIAL", "LEASH");
        getConfig().set(path + "ITEM.DATA", 0);
        getConfig().set(path + "ITEM.GLOW", false);
        getConfig().set(path + "ITEM.LORE", Collections.singletonList("&7Obtain it from the menu."));
        getConfig().set(path + "MENU_ICON.MATERIAL", "LEASH");
        getConfig().set(path + "MENU_ICON.DATA", 0);
        getConfig().set(path + "MENU_ICON.LORE", Collections.singletonList("&7Click to select."));
        getConfig().set(path + "DESCRIPTION", Collections.singletonList("&7Customize this balloon."));
        getConfig().set(path + "EFFECTS", Collections.emptyList());
        getConfig().set(path + "PARTICLE.ENABLED", false);
        getConfig().set(path + "PARTICLE.TYPE", "REDSTONE");
        getConfig().set(path + "PARTICLE.COLOR", "255,105,180");
        getConfig().set(path + "PARTICLE.SIZE", 1.0D);
        getConfig().save();
        getConfig().reloadCache();
        reloadBalloon(id);
        return true;
    }

    public boolean deleteBalloon(String id) {
        Balloon removed = balloons.remove(id);
        if (removed == null) return false;

        List<UUID> toRespawn = new ArrayList<>();
        for (Map.Entry<UUID, BalloonContext> entry : new ArrayList<>(activeBalloons.entrySet())) {
            if (!entry.getValue().getBalloon().getId().equalsIgnoreCase(id)) continue;
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                handler.removeEffects(player, entry.getValue().getBalloon());
            }
            spawner.destroy(entry.getValue());
            activeBalloons.remove(entry.getKey());
            toRespawn.add(entry.getKey());
        }

        for (UUID uuid : toRespawn) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                player.sendMessage(CC.t("&cBalloon deleted."));
            }
        }

        getConfig().set(TYPES_PATH + "." + id, null);
        getConfig().save();
        getConfig().reloadCache();
        return true;
    }

    public void reloadBalloon(String id) {
        ConfigurationSection section = getConfig().getConfigurationSection(TYPES_PATH + "." + id);
        if (section == null) {
            balloons.remove(id);
            return;
        }

        Balloon balloon = parseBalloon(id, section);
        if (balloon == null) {
            balloons.remove(id);
            return;
        }
        balloons.put(id, balloon);

        List<UUID> toRespawn = new ArrayList<>();
        for (Map.Entry<UUID, BalloonContext> entry : activeBalloons.entrySet()) {
            if (!entry.getValue().getBalloon().getId().equalsIgnoreCase(id)) continue;
            toRespawn.add(entry.getKey());
        }

        for (UUID uuid : toRespawn) {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null) continue;
            BalloonContext ctx = activeBalloons.remove(uuid);
            if (ctx != null) {
                handler.removeEffects(player, ctx.getBalloon());
                spawner.destroy(ctx);
            }
            spawnBalloon(player, balloon, false);
        }
    }

    public void setMenuTitleRaw(String title) {
        this.menuTitle = CC.t(title);
        getConfig().set(CONFIG_PATH + ".SETTINGS.MENU_TITLE", title);
        saveConfig();
    }

    public void setMessage(String key, String value) {
        switch (key.toUpperCase(Locale.ROOT)) {
            case "EQUIPPED":
                messageEquipped = value;
                break;
            case "REMOVED":
                messageRemoved = value;
                break;
            case "LOST":
                messageLost = value;
                break;
            case "BLOCKED":
                messageBlocked = value;
                break;
            case "OBTAINED":
                messageObtained = value;
                break;
            case "UNAVAILABLE":
                messageUnavailable = value;
                break;
            default:
                return;
        }
        getConfig().set(CONFIG_PATH + ".SETTINGS.MESSAGES." + key.toUpperCase(Locale.ROOT), value);
        saveConfig();
    }

    public void setSound(String key, String value) {
        switch (key.toUpperCase(Locale.ROOT)) {
            case "EQUIP":
                soundEquip = value;
                break;
            case "REMOVE":
                soundRemove = value;
                break;
            case "OBTAIN":
                soundObtain = value;
                break;
            case "BLOCKED":
                soundBlocked = value;
                break;
            default:
                return;
        }
        getConfig().set(CONFIG_PATH + ".SETTINGS.SOUNDS." + key.toUpperCase(Locale.ROOT), value);
        saveConfig();
    }

    public boolean setDisplayName(String id, String name) {
        Balloon existing = balloons.get(id);
        if (existing == null) return false;
        getConfig().set(TYPES_PATH + "." + id + ".DISPLAY_NAME", name);
        saveConfig();
        reloadBalloon(id);
        return true;
    }

    public boolean setDescription(String id, List<String> description) {
        Balloon existing = balloons.get(id);
        if (existing == null) return false;
        getConfig().set(TYPES_PATH + "." + id + ".DESCRIPTION", description);
        saveConfig();
        reloadBalloon(id);
        return true;
    }

    public boolean setTexture(String id, String base64) {
        Balloon existing = balloons.get(id);
        if (existing == null) return false;
        getConfig().set(TYPES_PATH + "." + id + ".BALLOON_TEXTURE", base64);
        saveConfig();
        reloadBalloon(id);
        return true;
    }
    public boolean setBalloonItem(String id, ItemStack stack) {
        Balloon existing = balloons.get(id);
        if (existing == null) return false;
        ConfigurationSection section = getConfig().getConfigurationSection(TYPES_PATH + "." + id + ".ITEM");
        if (section == null) {
            section = getConfig().createSection(TYPES_PATH + "." + id + ".ITEM");
        }
        section.set("MATERIAL", stack.getType().name());
        section.set("DATA", getData(stack));
        section.set("GLOW", stack.containsEnchantment(Enchantment.DURABILITY));
        section.set("LORE", serializeLore(stack));
        saveConfig();
        reloadBalloon(id);
        return true;
    }

    public boolean setMenuIcon(String id, ItemStack stack) {
        Balloon existing = balloons.get(id);
        if (existing == null) return false;
        ConfigurationSection section = getConfig().getConfigurationSection(TYPES_PATH + "." + id + ".MENU_ICON");
        if (section == null) {
            section = getConfig().createSection(TYPES_PATH + "." + id + ".MENU_ICON");
        }
        section.set("MATERIAL", stack.getType().name());
        section.set("DATA", getData(stack));
        section.set("LORE", serializeLore(stack));
        if (stack.getType().name().equalsIgnoreCase("SKULL_ITEM")) {
            section.set("TEXTURE", getTextureFromSkull(stack));
        }
        saveConfig();
        reloadBalloon(id);
        return true;
    }

    public boolean toggleGlow(String id) {
        Balloon existing = balloons.get(id);
        if (existing == null) return false;
        ConfigurationSection section = getConfig().getConfigurationSection(TYPES_PATH + "." + id + ".ITEM");
        if (section == null) {
            section = getConfig().createSection(TYPES_PATH + "." + id + ".ITEM");
        }
        boolean glow = !section.getBoolean("GLOW", false);
        section.set("GLOW", glow);
        saveConfig();
        reloadBalloon(id);
        return glow;
    }

    public boolean addEffect(String id, PotionEffectType type, int level) {
        Balloon existing = balloons.get(id);
        if (existing == null || type == null) return false;
        List<String> effects = new ArrayList<>(getConfig().getStringList(TYPES_PATH + "." + id + ".EFFECTS"));
        String line = type.getName().toUpperCase(Locale.ROOT) + ":" + Math.max(1, level);
        effects.removeIf(s -> s.toUpperCase(Locale.ROOT).startsWith(type.getName().toUpperCase(Locale.ROOT) + ":"));
        effects.add(line);
        getConfig().set(TYPES_PATH + "." + id + ".EFFECTS", effects);
        saveConfig();
        reloadBalloon(id);
        return true;
    }

    public boolean removeEffect(String id, PotionEffectType type) {
        Balloon existing = balloons.get(id);
        if (existing == null || type == null) return false;
        List<String> effects = new ArrayList<>(getConfig().getStringList(TYPES_PATH + "." + id + ".EFFECTS"));
        boolean removed = effects.removeIf(s -> s.toUpperCase(Locale.ROOT).startsWith(type.getName().toUpperCase(Locale.ROOT) + ":"));
        if (!removed) return false;
        getConfig().set(TYPES_PATH + "." + id + ".EFFECTS", effects);
        saveConfig();
        reloadBalloon(id);
        return true;
    }

    public void clearEffects(String id) {
        getConfig().set(TYPES_PATH + "." + id + ".EFFECTS", Collections.emptyList());
        saveConfig();
        reloadBalloon(id);
    }

    public void setParticleEnabled(String id, boolean enabled) {
        getConfig().set(TYPES_PATH + "." + id + ".PARTICLE.ENABLED", enabled);
        saveConfig();
        reloadBalloon(id);
    }

    public void setParticleType(String id, net.minecraft.server.v1_8_R3.EnumParticle type) {
        getConfig().set(TYPES_PATH + "." + id + ".PARTICLE.TYPE", type.name());
        saveConfig();
        reloadBalloon(id);
    }

    public void setParticleColor(String id, float red, float green, float blue) {
        int r = Math.max(0, Math.min(255, Math.round(red * 255)));
        int g = Math.max(0, Math.min(255, Math.round(green * 255)));
        int b = Math.max(0, Math.min(255, Math.round(blue * 255)));
        String value = r + "," + g + "," + b;
        getConfig().set(TYPES_PATH + "." + id + ".PARTICLE.COLOR", value);
        saveConfig();
        reloadBalloon(id);
    }

    public void setParticleColorRaw(String id, int r, int g, int b) {
        r = Math.max(0, Math.min(255, r));
        g = Math.max(0, Math.min(255, g));
        b = Math.max(0, Math.min(255, b));
        String value = r + "," + g + "," + b;
        getConfig().set(TYPES_PATH + "." + id + ".PARTICLE.COLOR", value);
        saveConfig();
        reloadBalloon(id);
    }

    public void setParticleSize(String id, double size) {
        getConfig().set(TYPES_PATH + "." + id + ".PARTICLE.SIZE", Math.max(0.01D, size));
        saveConfig();
        reloadBalloon(id);
    }

    public List<String> getOrderedIds() {
        List<String> ids = new ArrayList<>(balloons.keySet());
        ids.sort(Comparator.naturalOrder());
        return ids;
    }

    private void spawnBalloon(Player player, Balloon balloon, boolean notify) {
        handler.applyEffects(player, balloon);
        BalloonContext ctx = spawner.spawn(player, balloon);
        activeBalloons.put(player.getUniqueId(), ctx);

        if (notify && messageEquipped != null && !messageEquipped.isEmpty()) {
            player.sendMessage(apply(balloon, player, messageEquipped));
        }
        if (notify) {
            playSound(player, soundEquip, false);
        }
    }

    private void removeBalloon(Player player, boolean notify) {
        BalloonContext ctx = activeBalloons.remove(player.getUniqueId());
        if (ctx == null) return;
        handler.removeEffects(player, ctx.getBalloon());
        spawner.destroy(ctx);
        if (notify && messageRemoved != null && !messageRemoved.isEmpty()) {
            player.sendMessage(apply(ctx.getBalloon(), player, messageRemoved));
        }
        if (notify) {
            playSound(player, soundRemove, false);
        }
    }

    private String apply(Balloon balloon, Player player, String message) {
        return CC.t(message
                .replace("%name%", balloon.getDisplayName())
                .replace("%player%", player.getName()));
    }

    public void playSound(Player player, String sound, boolean world) {
        if (sound == null || sound.trim().isEmpty() || sound.equalsIgnoreCase("none")) return;
        try {
            super.playSound(player, sound, world);
        } catch (IllegalArgumentException ex) {
            player.sendMessage(CC.t("&cInvalid sound: &f" + sound));
        }
    }

    private void startTicker() {
        if (ticker != null) {
            ticker.cancel();
        }
        ticker = new BalloonPulseTask(this);
        ticker.runTaskTimer(getInstance(), 1L, 1L);
    }
    private void ensureDefaults() {
        if (getConfig().contains(TYPES_PATH)) return;

        String baseTexture = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNDgxNGIzMzc3Njc1YmMxZGVhM2M0YzI2NmNkNTVlZGRjNzJlOGE0MTlhMmNiZGI4NWE2NmUzYWM0ZjNjYjI4NyJ9fX0=";

        getConfig().set(CONFIG_PATH + ".SETTINGS.MENU_TITLE", "&d&lBalloons");
        getConfig().set(CONFIG_PATH + ".SETTINGS.MESSAGES.EQUIPPED", "&aYou equipped the &f%name% &aballoon.");
        getConfig().set(CONFIG_PATH + ".SETTINGS.MESSAGES.REMOVED", "&cYou put away the &f%name% &cballoon.");
        getConfig().set(CONFIG_PATH + ".SETTINGS.MESSAGES.LOST", "&cYou lost the &f%name% &cbecause you no longer hold its item.");
        getConfig().set(CONFIG_PATH + ".SETTINGS.MESSAGES.BLOCKED", "&cYou cannot store balloons in your ender chest.");
        getConfig().set(CONFIG_PATH + ".SETTINGS.MESSAGES.OBTAINED", "&aYou received the &f%name% &aballoon.");
        getConfig().set(CONFIG_PATH + ".SETTINGS.MESSAGES.UNAVAILABLE", "&cNo balloons are currently available.");
        getConfig().set(CONFIG_PATH + ".SETTINGS.SOUNDS.EQUIP", "LEVEL_UP");
        getConfig().set(CONFIG_PATH + ".SETTINGS.SOUNDS.REMOVE", "ITEM_BREAK");
        getConfig().set(CONFIG_PATH + ".SETTINGS.SOUNDS.OBTAIN", "LEVEL_UP");
        getConfig().set(CONFIG_PATH + ".SETTINGS.SOUNDS.BLOCKED", "CLICK");

        String typePath = TYPES_PATH + ".DEFAULT";
        getConfig().set(typePath + ".DISPLAY_NAME", "&dPink Balloon");
        getConfig().set(typePath + ".BALLOON_TEXTURE", baseTexture);
        getConfig().set(typePath + ".ITEM.MATERIAL", "LEASH");
        getConfig().set(typePath + ".ITEM.DATA", 0);
        getConfig().set(typePath + ".ITEM.GLOW", true);
        getConfig().set(typePath + ".ITEM.LORE", java.util.Arrays.asList("&7A delicate and powerful balloon."));
        getConfig().set(typePath + ".MENU_ICON.MATERIAL", "SKULL_ITEM");
        getConfig().set(typePath + ".MENU_ICON.DATA", 3);
        getConfig().set(typePath + ".MENU_ICON.TEXTURE", baseTexture);
        getConfig().set(typePath + ".MENU_ICON.LORE", java.util.Arrays.asList("&7Permanent Strength II."));
        getConfig().set(typePath + ".DESCRIPTION", java.util.Arrays.asList("&dGrants Strength II while equipped."));
        getConfig().set(typePath + ".EFFECTS", java.util.Collections.singletonList("INCREASE_DAMAGE:2"));
        getConfig().set(typePath + ".PARTICLE.ENABLED", true);
        getConfig().set(typePath + ".PARTICLE.TYPE", "REDSTONE");
        getConfig().set(typePath + ".PARTICLE.COLOR", "255,105,180");
        getConfig().set(typePath + ".PARTICLE.SIZE", 1.0D);

        String typePath2 = TYPES_PATH + ".SPEEDSTER";
        getConfig().set(typePath2 + ".DISPLAY_NAME", "&bSpeedster Balloon");
        getConfig().set(typePath2 + ".BALLOON_TEXTURE", baseTexture);
        getConfig().set(typePath2 + ".ITEM.MATERIAL", "FEATHER");
        getConfig().set(typePath2 + ".ITEM.DATA", 0);
        getConfig().set(typePath2 + ".ITEM.GLOW", false);
        getConfig().set(typePath2 + ".ITEM.LORE", java.util.Arrays.asList("&7Makes you feel light as air."));
        getConfig().set(typePath2 + ".MENU_ICON.MATERIAL", "FEATHER");
        getConfig().set(typePath2 + ".MENU_ICON.LORE", java.util.Arrays.asList("&7Provides Speed II and Jump Boost II."));
        getConfig().set(typePath2 + ".DESCRIPTION", java.util.Arrays.asList("&bImproved speed and jump."));
        getConfig().set(typePath2 + ".EFFECTS", java.util.Arrays.asList("SPEED:2", "JUMP:2"));
        getConfig().set(typePath2 + ".PARTICLE.ENABLED", true);
        getConfig().set(typePath2 + ".PARTICLE.TYPE", "CLOUD");
        getConfig().set(typePath2 + ".PARTICLE.COLOR", "200,200,255");
        getConfig().set(typePath2 + ".PARTICLE.SIZE", 0.5D);

        getConfig().save();
        getConfig().reloadCache();
    }
    private void loadFromConfig() {
        getConfig().reloadCache();

        menuTitle = CC.t(getConfig().getString(CONFIG_PATH + ".SETTINGS.MENU_TITLE", "&d&lBalloons"));

        messageEquipped = getConfig().getString(CONFIG_PATH + ".SETTINGS.MESSAGES.EQUIPPED", "&aYou equipped the &f%name% &aballoon.");
        messageRemoved = getConfig().getString(CONFIG_PATH + ".SETTINGS.MESSAGES.REMOVED", "&cYou put away the &f%name% &cballoon.");
        messageLost = getConfig().getString(CONFIG_PATH + ".SETTINGS.MESSAGES.LOST", "&cYou lost the &f%name% &cbecause you no longer hold its item.");
        messageBlocked = getConfig().getString(CONFIG_PATH + ".SETTINGS.MESSAGES.BLOCKED", "&cYou cannot store balloons in your ender chest.");
        messageObtained = getConfig().getString(CONFIG_PATH + ".SETTINGS.MESSAGES.OBTAINED", "&aYou received the &f%name% &aballoon.");
        messageUnavailable = getConfig().getString(CONFIG_PATH + ".SETTINGS.MESSAGES.UNAVAILABLE", "&cNo balloons are currently available.");

        soundEquip = getConfig().getString(CONFIG_PATH + ".SETTINGS.SOUNDS.EQUIP", "LEVEL_UP");
        soundRemove = getConfig().getString(CONFIG_PATH + ".SETTINGS.SOUNDS.REMOVE", "ITEM_BREAK");
        soundObtain = getConfig().getString(CONFIG_PATH + ".SETTINGS.SOUNDS.OBTAIN", "LEVEL_UP");
        soundBlocked = getConfig().getString(CONFIG_PATH + ".SETTINGS.SOUNDS.BLOCKED", "CLICK");

        balloons.clear();
        ConfigurationSection section = getConfig().getConfigurationSection(TYPES_PATH);
        if (section == null) {
            Logger.print("&c[BalloonManager] No balloon definitions found in configuration.");
            return;
        }

        for (String id : section.getKeys(false)) {
            ConfigurationSection balloonSection = section.getConfigurationSection(id);
            if (balloonSection == null) continue;
            Balloon balloon = parseBalloon(id, balloonSection);
            if (balloon != null) {
                balloons.put(id, balloon);
            }
        }
    }
    private Balloon parseBalloon(String id, ConfigurationSection balloonSection) {
        String displayName = balloonSection.getString("DISPLAY_NAME", id);
        String texture = balloonSection.getString("BALLOON_TEXTURE", "");
        boolean glow = balloonSection.getBoolean("ITEM.GLOW", false);

        ItemStack template = buildItem(balloonSection.getConfigurationSection("ITEM"), displayName, glow, texture, false);
        ItemStack icon = buildItem(balloonSection.getConfigurationSection("MENU_ICON"), displayName, glow, texture, true);
        if (icon == null) icon = template.clone();

        List<String> description = balloonSection.getStringList("DESCRIPTION");
        if (description == null || description.isEmpty()) {
            description = balloonSection.getStringList("MENU_ICON.LORE");
        }

        Map<PotionEffectType, Integer> effects = parseEffects(balloonSection.getStringList("EFFECTS"));
        Balloon.Particles particles = parseParticles(balloonSection.getConfigurationSection("PARTICLE"));

        return new Balloon(
                id,
                CC.t(displayName),
                icon,
                template,
                texture,
                description,
                effects,
                particles,
                glow
        );
    }

    private ItemStack buildItem(ConfigurationSection section, String displayName, boolean glow, String texture, boolean allowTexture) {
        Material material = Material.LEASH;
        int data = 0;
        List<String> lore = Collections.emptyList();

        if (section != null) {
            String matName = section.getString("MATERIAL", "LEASH");
            try {
                material = ItemUtils.getMat(matName);
            } catch (Exception e) {
                Logger.print("&c[BalloonManager] Invalid balloon material: " + matName + ".");
                material = Material.LEASH;
            }
            data = section.getInt("DATA", 0);
            lore = section.getStringList("LORE");
            glow = section.getBoolean("GLOW", glow);
            if (allowTexture) {
                String iconTexture = section.getString("TEXTURE", "");
                if (iconTexture != null && !iconTexture.isEmpty()) {
                    texture = iconTexture;
                }
            }
        }

        ItemStack item;
        if (allowTexture && material.name().equalsIgnoreCase("SKULL_ITEM") && texture != null && !texture.isEmpty()) {
            item = ItemUtils.getCustomHead(texture);
        } else {
            item = new ItemStack(material);
            setData(item, data);
        }

        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(CC.t(displayName));
            if (!lore.isEmpty()) {
                meta.setLore(CC.t(lore));
            }
            if (glow) {
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);
            }
            item.setItemMeta(meta);
        }

        if (glow && !item.containsEnchantment(Enchantment.DURABILITY)) {
            item.addUnsafeEnchantment(Enchantment.DURABILITY, 1);
        }
        return item;
    }

    private Map<PotionEffectType, Integer> parseEffects(List<String> raw) {
        if (raw == null || raw.isEmpty()) return Collections.emptyMap();
        Map<PotionEffectType, Integer> map = new LinkedHashMap<>();
        for (String entry : raw) {
            if (entry == null || entry.trim().isEmpty()) continue;
            String[] split = entry.contains(":") ? entry.split(":") : new String[]{entry, "1"};
            PotionEffectType type = PotionEffectType.getByName(split[0].trim().toUpperCase(Locale.ROOT));
            if (type == null) continue;
            int level = 1;
            try {
                level = Integer.parseInt(split[1].trim());
            } catch (Exception ignored) {
            }
            map.put(type, Math.max(0, level - 1));
        }
        return map;
    }

    private Balloon.Particles parseParticles(ConfigurationSection section) {
        if (section == null) {
            return new Balloon.Particles(false, net.minecraft.server.v1_8_R3.EnumParticle.REDSTONE, 1.0F, 0.3F, 0.6F, 1.0F);
        }
        boolean enabled = section.getBoolean("ENABLED", false);
        String typeName = section.getString("TYPE", "REDSTONE").toUpperCase(Locale.ROOT);
        net.minecraft.server.v1_8_R3.EnumParticle type;
        try {
            type = net.minecraft.server.v1_8_R3.EnumParticle.valueOf(typeName);
        } catch (IllegalArgumentException ignored) {
            type = net.minecraft.server.v1_8_R3.EnumParticle.REDSTONE;
        }

        String color = section.getString("COLOR", "255,255,255");
        float red = 1.0F, green = 1.0F, blue = 1.0F;
        String[] rgb = color.split(",");
        if (rgb.length == 3) {
            try {
                red = Integer.parseInt(rgb[0].trim()) / 255.0F;
                green = Integer.parseInt(rgb[1].trim()) / 255.0F;
                blue = Integer.parseInt(rgb[2].trim()) / 255.0F;
            } catch (NumberFormatException ignored) {
            }
        }
        float size = (float) section.getDouble("SIZE", 1.0D);
        return new Balloon.Particles(enabled, type, red, green, blue, size);
    }

    private void saveConfig() {
        getConfig().save();
        getConfig().reloadCache();
    }

    public ItemStack createBalloonItem(Balloon balloon) {
        ItemStack item = balloon.createTemplateItem();
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
            lore.removeIf(line -> ChatColor.stripColor(line) != null && ChatColor.stripColor(line).startsWith(ID_PREFIX));
            lore.add(CC.t("&7" + ID_PREFIX + " &f" + balloon.getId()));
            lore.add(CC.t("&8Serial: &f" + UUID.randomUUID().toString().substring(0, 8)));
            meta.setLore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            if (balloon.isGlow()) {
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
            item.setItemMeta(meta);
        }
        if (balloon.isGlow() && !item.containsEnchantment(Enchantment.DURABILITY)) {
            item.addUnsafeEnchantment(Enchantment.DURABILITY, 1);
        }
        item.setAmount(1);
        return item;
    }

    public ItemStack createBalloonHelmet(Balloon balloon) {
        if (balloon.getTexture() != null && !balloon.getTexture().isEmpty()) {
            return ItemUtils.getCustomHead(balloon.getTexture());
        }
        ItemStack fallback = balloon.createTemplateItem().clone();
        fallback.setAmount(1);
        return fallback;
    }

    private List<String> serializeLore(ItemStack stack) {
        ItemMeta meta = stack.getItemMeta();
        if (meta == null || !meta.hasLore()) return Collections.emptyList();
        List<String> raw = new ArrayList<>();
        for (String line : meta.getLore()) {
            if (line == null) continue;
            raw.add(line.replace(ChatColor.COLOR_CHAR, '&'));
        }
        return raw;
    }

    private String getTextureFromSkull(ItemStack stack) {
        return "";
    }

    public String getMenuTitle() {
        return menuTitle;
    }

    private static final class BalloonInputSession {
        private final BiFunction<Player, String, Boolean> handler;
        private final Runnable onComplete;
        private final Runnable onCancel;

        private BalloonInputSession(BiFunction<Player, String, Boolean> handler, Runnable onComplete, Runnable onCancel) {
            this.handler = handler;
            this.onComplete = onComplete;
            this.onCancel = onCancel;
        }

        public BiFunction<Player, String, Boolean> getHandler() {
            return handler;
        }

        public Runnable getOnComplete() {
            return onComplete;
        }

        public Runnable getOnCancel() {
            return onCancel;
        }
    }
}












