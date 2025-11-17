package me.keano.azurite.modules.events.raider;

import me.keano.azurite.HCF;
import me.keano.azurite.modules.framework.Manager;
import me.keano.azurite.modules.teams.type.PlayerTeam;
import me.keano.azurite.utils.Formatter;
import me.keano.azurite.utils.Tasks;
import me.keano.azurite.utils.CC;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class RaiderManager extends Manager {

    private boolean active;
    private long remaining;
    private int pointsPerRaid;

    public RaiderManager(HCF instance) {
        super(instance);
        this.active = false;
        this.remaining = 0L;
        this.pointsPerRaid = 0;
    }

    public void startRaider(long time) {
        startRaider(time, -1);
    }

    public void startRaider(long time, int rewardPerRaid) {
        long duration = time > 0 ? time : getDefaultDuration();
        if (duration <= 0) {
            duration = getDefaultDuration();
        }

        this.active = true;
        this.remaining = System.currentTimeMillis() + duration;
        this.pointsPerRaid = rewardPerRaid > 0 ? rewardPerRaid : getConfiguredPointsPerRaid();

        if (shouldResetPointsOnStart()) {
            getInstance().getTeamManager().getPlayerTeams().values().forEach(team -> {
                team.resetRaiderPoints();
                team.save();
            });
        }

        broadcastLang("RAIDER_COMMAND.STARTED");
        sendStartTitle();
    }

    public void endRaider() {
        if (!active) {
            return;
        }

        this.active = false;
        this.remaining = 0L;
        this.pointsPerRaid = 0;

        broadcastLang("RAIDER_COMMAND.ENDED");
    }

    public boolean isActive() {
        return active;
    }

    public long getRemaining() {
        return remaining;
    }

    public int getPointsPerRaid() {
        return pointsPerRaid > 0 ? pointsPerRaid : getConfiguredPointsPerRaid();
    }

    public void handleRaid(Player killer, PlayerTeam killerTeam, PlayerTeam victimTeam) {
        if (!active || killerTeam == null) {
            return;
        }

        int reward = getPointsPerRaid() + getClassBonus(killer);
        if (reward <= 0) {
            return;
        }

        killerTeam.addRaiderPoints(reward);
        killerTeam.save();

        List<String> messages = getLanguageConfig().getStringList("RAIDER_COMMAND.RAID_POINTS");
        if (!messages.isEmpty()) {
            String killerTeamName = killerTeam.getName();
            String victimName = victimTeam == null
                    ? getLanguageConfig().getString("RAIDER_COMMAND.UNKNOWN_TEAM", "Unknown")
                    : victimTeam.getName();
            String killerName = killer != null ? killer.getName() : killerTeamName;

            for (String message : messages) {
                String formatted = message
                        .replace("%player%", killerName)
                        .replace("%team%", killerTeamName)
                        .replace("%victim%", victimName)
                        .replace("%points%", String.valueOf(reward))
                        .replace("%total%", String.valueOf(killerTeam.getRaiderPoints()));

                Bukkit.broadcastMessage(formatted);
            }
        }
    }

    public List<PlayerTeam> getTopTeams(int limit) {
        return getInstance().getTeamManager().getTeams().values().stream()
                .filter(PlayerTeam.class::isInstance)
                .map(PlayerTeam.class::cast)
                .filter(team -> team.getRaiderPoints() > 0)
                .sorted(Comparator.comparingInt(PlayerTeam::getRaiderPoints).reversed())
                .limit(Math.max(limit, 0))
                .collect(Collectors.toList());
    }

    public int getTeamPoints(PlayerTeam team) {
        return team == null ? 0 : team.getRaiderPoints();
    }

    public double getDtrLossMultiplier() {
        double value = getConfig().getDouble("RAIDER_EVENT.DTR_MULTIPLIER", 2.0D);
        return value <= 0 ? 1.0D : value;
    }

    public long getDefaultDuration() {
        String duration = getConfig().getString("RAIDER_EVENT.DEFAULT_DURATION", "15m");
        long parsed = Formatter.parse(duration);
        return parsed > 0 ? parsed : 900_000L;
    }

    public int getConfiguredPointsPerRaid() {
        return Math.max(1, getConfig().getInt("RAIDER_EVENT.POINTS_PER_RAID", 5));
    }

    public boolean shouldResetPointsOnStart() {
        return getConfig().getBoolean("RAIDER_EVENT.RESET_POINTS_ON_START", true);
    }

    public String getRemainingString() {
        if (!active) {
            return "00:00";
        }

        long rem = remaining - System.currentTimeMillis();

        if (rem <= 0) {
            this.active = false;
            Tasks.execute(this, this::endRaider);
            return "00:00";
        }

        return getRemaining(rem);
    }

    private void broadcastLang(String path) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            for (String message : getLanguageConfig().getStringList(path)) {
                player.sendMessage(message);
            }
        }
    }

    private void sendStartTitle() {
        if (!getConfig().getBoolean("RAIDER_EVENT.TITLE.ENABLED", true)) {
            return;
        }

        String title = CC.t(getConfig().getString("RAIDER_EVENT.TITLE.TITLE", "&4&lRaider Event"));
        String subtitle = CC.t(getConfig().getString("RAIDER_EVENT.TITLE.SUBTITLE", "&7Deja facciones enemigas raidable"));
        String sound = getConfig().getString("RAIDER_EVENT.TITLE.SOUND", "ENDER_DRAGON_GROWL");

        for (Player player : Bukkit.getOnlinePlayers()) {
            try {
                player.sendTitle(title, subtitle);
            } catch (NoSuchMethodError ignored) {
                player.sendTitle(title, subtitle);
            }

            if (sound != null && !sound.isEmpty()) {
                try {
                    playSound(player, sound, false);
                } catch (IllegalArgumentException ignored) {
                    // invalid sound, skip
                }
            }
        }
    }

    private int getClassBonus(Player killer) {
        if (killer == null) {
            return 0;
        }

        ConfigurationSection section = getConfig().getConfigurationSection("RAIDER_EVENT.CLASS_BONUS");
        if (section == null) {
            return 0;
        }

        String key = "DIAMOND";
        if (getInstance().getClassManager() != null) {
            me.keano.azurite.modules.pvpclass.PvPClass active = getInstance().getClassManager().getActiveClass(killer);
            if (active != null) {
                key = active.getName().toUpperCase(Locale.ENGLISH);
            }
        }

        return section.getInt(key, 0);
    }

    private static String getRemaining(long millis) {
        if (millis < 0) {
            return "00:00";
        }

        long seconds = (millis / 1000) % 60;
        long minutes = (millis / (1000 * 60)) % 60;
        long hours = (millis / (1000 * 60 * 60)) % 24;
        long days = millis / (1000 * 60 * 60 * 24);

        if (days > 0) {
            return String.format("%d:%02d:%02d:%02d", days, hours, minutes, seconds);
        } else if (hours > 0) {
            return String.format("%02d:%02d:%02d", hours, minutes, seconds);
        } else {
            return String.format("%02d:%02d", minutes, seconds);
        }
    }
}
