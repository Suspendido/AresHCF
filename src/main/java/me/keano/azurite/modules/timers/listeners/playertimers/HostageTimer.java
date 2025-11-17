package me.keano.azurite.modules.timers.listeners.playertimers;

import lombok.Getter;
import me.keano.azurite.modules.ability.event.AbilityUseEvent;
import me.keano.azurite.modules.board.extra.ActionBarConfig;
import me.keano.azurite.modules.timers.TimerManager;
import me.keano.azurite.modules.timers.event.AsyncTimerExpireEvent;
import me.keano.azurite.modules.timers.type.PlayerTimer;
import me.keano.azurite.utils.ItemUtils;
import me.keano.azurite.utils.Tasks;
import me.keano.azurite.utils.Utils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/6/2025
 * Project: Ares
 */

@Getter
public class HostageTimer extends PlayerTimer {

    private static final int HEAL_SPLASH_DATA = 16421;

    private static final List<String> DEFAULT_SCOREBOARD_LINES = Arrays.asList(
            "- '&4• &c&lHits: &f%hits_left%&7/&f%hits_max%'",
                    "- '&4• &c&lPotions: &f%pots_left%&7/&f%pots_max%'",
                    "- '&4• &c&lAbilities: &f%abilities_left%&7/&f%abilities_max%'"
    );

    private final Map<UUID, HostageSession> sessions;
    private final ItemStack healSplashReference;
    private final int healSplashLegacyData;
    private int maxMoveBlocks;
    private int maxHits;
    private int maxHealPotions;
    private int maxAbilityUses;
    private boolean scoreboardDetailEnabled;
    private List<String> scoreboardDetailTemplate;

    public HostageTimer(TimerManager manager) {
        super(
                manager,
                ActionBarConfig.F_HOSTAGE,
                false,
                "Hostage",
                "PLAYER_TIMERS.HOSTAGE",
                "TIMERS_COOLDOWN.HOSTAGE"
        );
        this.sessions = new HashMap<>();
        this.healSplashReference = ItemUtils.tryGetPotion(manager, ItemUtils.getMat("SPLASH_POTION"), HEAL_SPLASH_DATA);
        this.healSplashLegacyData = manager.getData(healSplashReference);
        this.scoreboardDetailTemplate = new ArrayList<>(DEFAULT_SCOREBOARD_LINES);
        this.scoreboardDetailEnabled = true;
        reload();
    }

    @Override
    public void reload() {
        this.maxMoveBlocks = Math.max(0, getTeamConfig().getInt("TEAMS.F_HOSTAGE_MAX_MOVE"));
        this.maxHits = Math.max(0, getTeamConfig().getInt("TEAMS.F_HOSTAGE_MAX_HITS"));
        this.maxHealPotions = Math.max(0, getTeamConfig().getInt("TEAMS.F_HOSTAGE_MAX_HEAL_POTIONS"));
        this.maxAbilityUses = Math.max(0, getTeamConfig().getInt("TEAMS.F_HOSTAGE_MAX_ABILITY_ITEMS"));

        this.scoreboardDetailEnabled = getScoreboardConfig().getBoolean("HOSTAGE_TIMER.ENABLED", true);
        List<String> configured = getScoreboardConfig().getStringList("HOSTAGE_TIMER.LINES");
        if (configured == null || configured.isEmpty()) {
            this.scoreboardDetailTemplate = new ArrayList<>(DEFAULT_SCOREBOARD_LINES);
        } else {
            this.scoreboardDetailTemplate = new ArrayList<>(configured);
        }
    }

    @Override
    public void applyTimer(Player player) {
        sessions.put(player.getUniqueId(), new HostageSession(player.getLocation()));
        super.applyTimer(player);
    }

    @Override
    public void applyTimer(Player player, long time) {
        sessions.put(player.getUniqueId(), new HostageSession(player.getLocation()));
        super.applyTimer(player, time);
    }

    @Override
    public void removeTimer(Player player) {
        sessions.remove(player.getUniqueId());
        super.removeTimer(player);
    }

    @EventHandler
    public void onExpire(AsyncTimerExpireEvent e) {
        if (e.getTimer() != this) return;

        Player player = Bukkit.getPlayer(e.getPlayer());

        if (player == null) return; // they logged out
        sessions.remove(e.getPlayer());

        Tasks.execute(getManager(), () -> getInstance().getTeamManager().getClaimManager().teleportSafe(player));
        player.sendMessage(getLanguageConfig().getString("HOSTAGE_TIMER.TELEPORTED"));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        removeTimer(e.getPlayer());
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player)) return;

        Player player = (Player) e.getEntity();

        if (!hasTimer(player) || maxHits <= 0) return;

        HostageSession session = sessions.get(player.getUniqueId());
        if (session == null) return;

        Player damager = Utils.getDamager(e.getDamager());
        if (damager == null || damager.equals(player)) return;

        int hits = session.incrementHits();
        if (hits >= maxHits) {
            cancelForLimit(player, "HOSTAGE_TIMER.HIT_LIMIT", hits, maxHits);
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onPotionSplash(PotionSplashEvent e) {
        Player player = Utils.getDamager(e.getPotion());
        if (player == null) return;

        if (!hasTimer(player) || maxHealPotions <= 0) return;

        HostageSession session = sessions.get(player.getUniqueId());
        if (session == null) return;

        ItemStack item = e.getPotion().getItem();
        if (!isHealSplash(item)) return;

        int potions = session.incrementHealPotions();
        if (potions >= maxHealPotions) {
            cancelForLimit(player, "HOSTAGE_TIMER.POTION_LIMIT", potions, maxHealPotions);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAbilityUse(AbilityUseEvent e) {
        Player player = e.getPlayer();

        if (!hasTimer(player) || maxAbilityUses <= 0) return;

        HostageSession session = sessions.get(player.getUniqueId());
        if (session == null) return;

        int uses = session.incrementAbilityUses();
        if (uses >= maxAbilityUses) {
            cancelForLimit(player, "HOSTAGE_TIMER.ABILITY_LIMIT", uses, maxAbilityUses);
        }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        Player player = e.getPlayer();

        if (e.getFrom().getBlockX() == e.getTo().getBlockX() &&
                e.getFrom().getBlockZ() == e.getTo().getBlockZ()) return;

        if (hasTimer(player)) {
            check(player, e.getTo());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        Player player = e.getPlayer();

        if (hasTimer(player)) {
            check(player, e.getTo());
        }
    }

    private void check(Player player, Location to) {
        if (!hasTimer(player)) return;

        HostageSession session = sessions.get(player.getUniqueId());
        if (session == null) return;

        Location start = session.getOrigin();

        int x = Math.abs(start.getBlockX() - to.getBlockX());
        int y = Math.abs(start.getBlockY() - to.getBlockY());
        int z = Math.abs(start.getBlockZ() - to.getBlockZ());

        if (x > maxMoveBlocks || y > maxMoveBlocks || z > maxMoveBlocks) {
            removeTimer(player);
            player.sendMessage(getLanguageConfig().getString("HOSTAGE_TIMER.MOVED")
                    .replace("%amount%", String.valueOf(maxMoveBlocks))
            );
        }
    }

    private void cancelForLimit(Player player, String path, int used, int limit) {
        removeTimer(player);

        String message = getLanguageConfig().getString(path);
        if (message == null || message.isEmpty()) return;

        player.sendMessage(message
                .replace("%used%", String.valueOf(used))
                .replace("%limit%", String.valueOf(limit))
        );
    }

    private boolean isHealSplash(ItemStack item) {
        if (item == null) return false;

        if (item.isSimilar(healSplashReference)) return true;

        if (Utils.isModernVer()) return false;

        if (item.getType() != healSplashReference.getType()) return false;
        return getManager().getData(item) == healSplashLegacyData;
    }

    @Override
    public String getRemainingStringBoard(Player player) {
        return super.getRemainingStringBoard(player);
    }

    public List<String> getScoreboardDetailLines(Player player) {
        List<String> lines = new ArrayList<>();

        if (!scoreboardDetailEnabled || scoreboardDetailTemplate.isEmpty()) return lines;
        if (!hasTimer(player)) return lines;

        HostageSession session = sessions.get(player.getUniqueId());
        if (session == null) return lines;

        int hitsUsed = session.getHits();
        int hitsLeft = Math.max(0, maxHits - hitsUsed);
        int potsUsed = session.getHealPotions();
        int potsLeft = Math.max(0, maxHealPotions - potsUsed);
        int abilitiesUsed = session.getAbilityUses();
        int abilitiesLeft = Math.max(0, maxAbilityUses - abilitiesUsed);

        for (String template : scoreboardDetailTemplate) {
            if (template == null || template.isEmpty()) continue;

            String line = template;
            boolean include = true;

            if ((line.contains("%hits_left%") || line.contains("%hits_used%") || line.contains("%hits_max%")) && maxHits <= 0) {
                include = false;
            }

            if ((line.contains("%pots_left%") || line.contains("%pots_used%") || line.contains("%pots_max%")) && maxHealPotions <= 0) {
                include = false;
            }

            if ((line.contains("%abilities_left%") || line.contains("%abilities_used%") || line.contains("%abilities_max%")) && maxAbilityUses <= 0) {
                include = false;
            }

            if (!include) continue;

            line = line
                    .replace("%hits_left%", String.valueOf(hitsLeft))
                    .replace("%hits_used%", String.valueOf(hitsUsed))
                    .replace("%hits_max%", String.valueOf(maxHits))
                    .replace("%pots_left%", String.valueOf(potsLeft))
                    .replace("%pots_used%", String.valueOf(potsUsed))
                    .replace("%pots_max%", String.valueOf(maxHealPotions))
                    .replace("%abilities_left%", String.valueOf(abilitiesLeft))
                    .replace("%abilities_used%", String.valueOf(abilitiesUsed))
                    .replace("%abilities_max%", String.valueOf(maxAbilityUses));

            lines.add(line);
        }

        return lines;
    }

    private static class HostageSession {
        private final Location origin;
        private int hits;
        private int healPotions;
        private int abilityUses;

        private HostageSession(Location origin) {
            this.origin = origin.clone();
        }

        public Location getOrigin() {
            return origin;
        }

        public int incrementHits() {
            return ++hits;
        }

        public int incrementHealPotions() {
            return ++healPotions;
        }

        public int incrementAbilityUses() {
            return ++abilityUses;
        }

        public int getHits() {
            return hits;
        }

        public int getHealPotions() {
            return healPotions;
        }

        public int getAbilityUses() {
            return abilityUses;
        }
    }
}
