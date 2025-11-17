package me.keano.azurite.modules.events.hellcage;

import lombok.Getter;
import me.keano.azurite.HCF;
import me.keano.azurite.modules.framework.Manager;
import me.keano.azurite.modules.teams.TeamManager;
import me.keano.azurite.modules.teams.type.PlayerTeam;
import me.keano.azurite.utils.Tasks;
import me.keano.azurite.utils.CC;
import me.keano.azurite.utils.configs.ConfigYML;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.stream.Collectors;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/8/2025
 * Project: Ares
 */

@Getter
public class HellcageManager extends Manager {

    private final Map<UUID, HellcageParticipant> participants;
    private final Map<UUID, Integer> wins;
    private final Map<UUID, HellcagePlayerState> storedStates;
    private final Set<UUID> protectedPlayers;
    private final LinkedList<UUID> rotation;

    private HellcageMatch currentMatch;
    private HellcageKit kit;
    private Location teamOneSpawn;
    private Location teamTwoSpawn;
    private int requiredOnline;
    private int maxPlayersPerTeam;
    private long matchIntervalTicks;
    private BukkitTask autoTask;
    private boolean active;

    public HellcageManager(HCF instance) {
        super(instance);
        this.participants = new LinkedHashMap<>();
        this.wins = new HashMap<>();
        this.storedStates = new HashMap<>();
        this.protectedPlayers = new HashSet<>();
        this.rotation = new LinkedList<>();
        this.active = false;
        this.loadSettings();
        new HellcageListener(this);
    }

    public void reload() {
        loadSettings();
        if (active) {
            startAutoScheduler();
        }
    }

    private void loadSettings() {
        ConfigYML config = getHellcageConfig();
        this.requiredOnline = Math.max(1, config.getInt("SETTINGS.REQUIRED_ONLINE", 3));
        this.maxPlayersPerTeam = Math.max(0, config.getInt("SETTINGS.MAX_PLAYERS_PER_TEAM", 10));
        long intervalSeconds = Math.max(0, config.getLong("SETTINGS.AUTO_MATCH_INTERVAL_SECONDS", 600));
        this.matchIntervalTicks = intervalSeconds <= 0 ? 0 : intervalSeconds * 20L;
        this.teamOneSpawn = loadLocation(config, "SPAWNS.TEAM_ONE");
        this.teamTwoSpawn = loadLocation(config, "SPAWNS.TEAM_TWO");
        this.kit = HellcageKit.load(config);
    }

    private Location loadLocation(ConfigYML config, String path) {
        if (!config.contains(path + ".WORLD")) {
            return null;
        }

        String world = config.getString(path + ".WORLD");
        double x = config.getDouble(path + ".X");
        double y = config.getDouble(path + ".Y");
        double z = config.getDouble(path + ".Z");
        float yaw = (float) config.getDouble(path + ".YAW");
        float pitch = (float) config.getDouble(path + ".PITCH");

        if (world == null || Bukkit.getWorld(world) == null) {
            return null;
        }

        return new Location(Bukkit.getWorld(world), x, y, z, yaw, pitch);
    }

    private void saveLocation(Location location, String path) {
        ConfigYML config = getHellcageConfig();
        config.set(path + ".WORLD", location.getWorld().getName());
        config.set(path + ".X", location.getX());
        config.set(path + ".Y", location.getY());
        config.set(path + ".Z", location.getZ());
        config.set(path + ".YAW", location.getYaw());
        config.set(path + ".PITCH", location.getPitch());
        config.save();
    }

    public boolean isQueued(PlayerTeam team) {
        return participants.containsKey(team.getUniqueID());
    }

    public boolean isInMatch(Player player) {
        return currentMatch != null && currentMatch.isParticipant(player.getUniqueId());
    }

    public boolean shouldIgnoreDeath(Player player) {
        return protectedPlayers.contains(player.getUniqueId());
    }

    public void startEvent(CommandSender sender) {
        if (active) {
            sendMessage(sender, getLanguage("HELLCAGE_COMMAND.ALREADY_ACTIVE"));
            return;
        }

        this.active = true;
        this.wins.clear();
        startAutoScheduler();
        broadcast(getLanguage("HELLCAGE_COMMAND.STARTED_BROADCAST"));
    }

    public void stopEvent(CommandSender sender) {
        if (!active) {
            sendMessage(sender, getLanguage("HELLCAGE_COMMAND.NOT_ACTIVE"));
            return;
        }

        this.active = false;
        stopAutoScheduler();
        if (currentMatch != null) {
            endMatch(null, getLanguage("HELLCAGE_COMMAND.MATCH_CANCELLED"));
        }
        participants.clear();
        rotation.clear();
        broadcast(getLanguage("HELLCAGE_COMMAND.STOPPED_BROADCAST"));
    }

    private void startAutoScheduler() {
        stopAutoScheduler();
        if (matchIntervalTicks <= 0) return;
        autoTask = Bukkit.getScheduler().runTaskTimer(getInstance(), this::attemptAutoMatch, matchIntervalTicks, matchIntervalTicks);
    }

    private void stopAutoScheduler() {
        if (autoTask != null) {
            autoTask.cancel();
            autoTask = null;
        }
    }

    private void attemptAutoMatch() {
        if (!active || currentMatch != null || rotation.size() < 2) return;
        PlayerTeam teamOne = getReadyTeam(rotation.get(0));
        PlayerTeam teamTwo = getReadyTeam(rotation.get(1));
        if (teamOne == null || teamTwo == null) return;
        startMatch(teamOne, teamTwo, null, false);
    }

    public void forceMatch(PlayerTeam teamOne, PlayerTeam teamTwo, CommandSender sender) {
        if (!active) {
            sendMessage(sender, getLanguage("HELLCAGE_COMMAND.NOT_ACTIVE"));
            return;
        }
        startMatch(teamOne, teamTwo, sender, true);
    }

    private PlayerTeam getReadyTeam(UUID teamId) {
        HellcageParticipant participant = participants.get(teamId);
        if (participant == null) return null;
        PlayerTeam team = getTeamById(participant.getTeamId());
        if (team == null) return null;
        if (team.getOnlinePlayersSize(false) < requiredOnline) return null;
        return team;
    }

    private PlayerTeam getTeamById(UUID uuid) {
        if (uuid == null) return null;
        if (getTeamManager().getTeam(uuid) instanceof PlayerTeam) {
            return (PlayerTeam) getTeamManager().getTeam(uuid);
        }
        return null;
    }

    public boolean join(Player player) {
        if (!active) {
            sendMessage(player, getLanguage("HELLCAGE_COMMAND.NOT_ACTIVE"));
            return false;
        }

        PlayerTeam team = getTeamManager().getByPlayer(player.getUniqueId());
        if (team == null) {
            sendMessage(player, getLanguage("HELLCAGE_COMMAND.NEED_TEAM"));
            return false;
        }

        if (team.getOnlinePlayersSize(false) < requiredOnline) {
            sendMessage(player, getLanguage("HELLCAGE_COMMAND.NEED_ONLINE").replace("%amount%", String.valueOf(requiredOnline)));
            return false;
        }

        if (isQueued(team)) {
            sendMessage(player, getLanguage("HELLCAGE_COMMAND.ALREADY_JOINED"));
            return false;
        }

        HellcageParticipant participant = new HellcageParticipant(team.getUniqueID(), team.getName());
        participants.put(team.getUniqueID(), participant);
        rotation.add(team.getUniqueID());
        sendMessage(player, getLanguage("HELLCAGE_COMMAND.JOINED"));
        return true;
    }

    public void leave(Player player) {
        PlayerTeam team = getTeamManager().getByPlayer(player.getUniqueId());
        if (team == null) {
            sendMessage(player, getLanguage("HELLCAGE_COMMAND.NEED_TEAM"));
            return;
        }

        if (!isQueued(team)) {
            sendMessage(player, getLanguage("HELLCAGE_COMMAND.NOT_JOINED"));
            return;
        }

        if (currentMatch != null && (currentMatch.getTeamOne().getUniqueID().equals(team.getUniqueID()) || currentMatch.getTeamTwo().getUniqueID().equals(team.getUniqueID()))) {
            sendMessage(player, getLanguage("HELLCAGE_COMMAND.IN_MATCH"));
            return;
        }

        participants.remove(team.getUniqueID());
        rotation.remove(team.getUniqueID());
        sendMessage(player, getLanguage("HELLCAGE_COMMAND.LEFT"));
    }

    private void startMatch(PlayerTeam teamOne, PlayerTeam teamTwo, CommandSender initiator, boolean forced) {
        if (currentMatch != null) {
            if (initiator != null) {
                sendMessage(initiator, getLanguage("HELLCAGE_COMMAND.MATCH_RUNNING"));
            }
            return;
        }

        if (teamOne == null || teamTwo == null || teamOne.getUniqueID().equals(teamTwo.getUniqueID())) {
            if (initiator != null) {
                sendMessage(initiator, getLanguage("HELLCAGE_COMMAND.INVALID_TEAMS"));
            }
            return;
        }

        if (kit == null || !kit.isConfigured()) {
            if (initiator != null) {
                sendMessage(initiator, getLanguage("HELLCAGE_COMMAND.KIT_MISSING"));
            }
            return;
        }

        if (teamOneSpawn == null || teamTwoSpawn == null) {
            if (initiator != null) {
                sendMessage(initiator, getLanguage("HELLCAGE_COMMAND.SPAWN_MISSING"));
            }
            return;
        }

        List<Player> teamOnePlayers = pickPlayers(teamOne);
        List<Player> teamTwoPlayers = pickPlayers(teamTwo);

        if (teamOnePlayers.size() < requiredOnline || teamTwoPlayers.size() < requiredOnline) {
            if (initiator != null) {
                sendMessage(initiator, getLanguage("HELLCAGE_COMMAND.NEED_ONLINE").replace("%amount%", String.valueOf(requiredOnline)));
            }
            return;
        }

        HellcageMatch match = new HellcageMatch(teamOne, teamTwo);
        for (Player player : teamOnePlayers) {
            preparePlayer(match, player, teamOneSpawn, true);
        }
        for (Player player : teamTwoPlayers) {
            preparePlayer(match, player, teamTwoSpawn, false);
        }

        this.currentMatch = match;
        rotation.remove(teamOne.getUniqueID());
        rotation.remove(teamTwo.getUniqueID());
        rotation.add(teamOne.getUniqueID());
        rotation.add(teamTwo.getUniqueID());

        String broadcast = getLanguage("HELLCAGE_COMMAND.MATCH_START")
                .replace("%team_one%", teamOne.getName())
                .replace("%team_two%", teamTwo.getName());
        broadcast(broadcast);
    }

    private void preparePlayer(HellcageMatch match, Player player, Location spawn, boolean teamOne) {
        HellcagePlayerState state = new HellcagePlayerState(player);
        match.getStates().put(player.getUniqueId(), state);
        if (teamOne) {
            match.getTeamOnePlayers().add(player.getUniqueId());
        } else {
            match.getTeamTwoPlayers().add(player.getUniqueId());
        }
        protectedPlayers.add(player.getUniqueId());
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        for (PotionEffect effect : new ArrayList<>(player.getActivePotionEffects())) {
            player.removePotionEffect(effect.getType());
        }
        kit.apply(player);
        player.teleport(spawn);
    }

    private List<Player> pickPlayers(PlayerTeam team) {
        List<Player> online = team.getOnlinePlayers(true);
        if (maxPlayersPerTeam > 0 && online.size() > maxPlayersPerTeam) {
            return online.subList(0, maxPlayersPerTeam);
        }
        return online;
    }

    public void handleParticipantDeath(Player player) {
        if (currentMatch == null || !currentMatch.isParticipant(player.getUniqueId())) {
            return;
        }

        protectedPlayers.remove(player.getUniqueId());

        PlayerTeam team = currentMatch.getTeam(player.getUniqueId());
        if (team == null) return;

        Set<UUID> alive = currentMatch.getAliveFor(team);
        alive.remove(player.getUniqueId());

        if (alive.isEmpty()) {
            PlayerTeam winner = currentMatch.getOpponent(team);
            endMatch(winner, getLanguage("HELLCAGE_COMMAND.MATCH_END").replace("%winner%", winner.getName()));
        }
    }

    public void handleQuit(Player player) {
        if (currentMatch == null || !currentMatch.isParticipant(player.getUniqueId())) {
            return;
        }

        handleParticipantDeath(player);
    }

    public void handleRespawn(Player player) {
        HellcagePlayerState state = storedStates.get(player.getUniqueId());
        if (state != null) {
            Tasks.execute(this, () -> state.restore(player));
            storedStates.remove(player.getUniqueId());
        }
    }

    public void handleJoin(Player player) {
        HellcagePlayerState state = storedStates.get(player.getUniqueId());
        if (state != null) {
            Tasks.executeLater(this, 1L, () -> {
                state.restore(player);
                storedStates.remove(player.getUniqueId());
            });
        }
    }

    private void endMatch(PlayerTeam winner, String broadcastMessage) {
        if (currentMatch == null) return;

        for (Map.Entry<UUID, HellcagePlayerState> entry : currentMatch.getStates().entrySet()) {
            UUID uuid = entry.getKey();
            HellcagePlayerState state = entry.getValue();
            Player participant = Bukkit.getPlayer(uuid);
            if (participant != null) {
                Tasks.executeLater(this, 1L, () -> state.restore(participant));
            } else {
                storedStates.put(uuid, state);
            }
            protectedPlayers.remove(uuid);
        }

        if (winner != null) {
            wins.put(winner.getUniqueID(), wins.getOrDefault(winner.getUniqueID(), 0) + 1);
        }

        if (broadcastMessage != null && !broadcastMessage.isEmpty()) {
            broadcast(broadcastMessage);
        }

        currentMatch = null;
    }

    public void setSpawn(String point, Location location, CommandSender sender) {
        if (point.equalsIgnoreCase("team1")) {
            teamOneSpawn = location;
            saveLocation(location, "SPAWNS.TEAM_ONE");
        } else if (point.equalsIgnoreCase("team2")) {
            teamTwoSpawn = location;
            saveLocation(location, "SPAWNS.TEAM_TWO");
        } else {
            sendMessage(sender, getLanguage("HELLCAGE_COMMAND.SPAWN_USAGE"));
            return;
        }
        sendMessage(sender, getLanguage("HELLCAGE_COMMAND.SPAWN_SET").replace("%point%", point.toUpperCase(Locale.ENGLISH)));
    }

    public void setKit(Player player) {
        ItemStack[] contents = player.getInventory().getContents();
        ItemStack[] armor = player.getInventory().getArmorContents();
        this.kit = new HellcageKit(armor, contents);
        kit.save(getHellcageConfig());
        sendMessage(player, getLanguage("HELLCAGE_COMMAND.KIT_SET"));
    }

    public void sendInfo(CommandSender sender) {
        List<String> lines = getLanguageConfig().getStringList("HELLCAGE_COMMAND.INFO");
        if (lines.isEmpty()) {
            lines = Arrays.asList(
                    "&4&lHellCage",
                    "&7Status: %status%",
                    "&7Participants: %count%",
                    "&7Fighting: %fight%"
            );
        }
        String fight = getCurrentMatchLabel();
        if (fight == null) {
            fight = getLanguage("HELLCAGE_COMMAND.NO_MATCH");
        }
        for (String line : lines) {
            sender.sendMessage(line
                    .replace("%status%", active ? getLanguage("HELLCAGE_COMMAND.STATUS_ACTIVE") : getLanguage("HELLCAGE_COMMAND.STATUS_INACTIVE"))
                    .replace("%count%", String.valueOf(participants.size()))
                    .replace("%fight%", fight));
        }
    }

    public void sendStats(CommandSender sender, PlayerTeam team) {
        int winsCount = wins.getOrDefault(team.getUniqueID(), 0);
        sender.sendMessage(getLanguage("HELLCAGE_COMMAND.STATS_LINE")
                .replace("%team%", team.getName())
                .replace("%wins%", String.valueOf(winsCount)));
    }

    public int getQueuedCount() {
        return participants.size();
    }

    public String getCurrentMatchLabel() {
        if (currentMatch == null) {
            return null;
        }
        return formatMatch(currentMatch.getTeamOne().getName(), currentMatch.getTeamTwo().getName());
    }

    public String getNextMatchLabel() {
        List<String> nextTeams = collectQueueNames(2);
        if (nextTeams.size() < 2) {
            return null;
        }
        return formatMatch(nextTeams.get(0), nextTeams.get(1));
    }

    public String getQueuePreview(int limit) {
        List<String> preview = collectQueueNames(limit);
        return preview.isEmpty() ? null : String.join(", ", preview);
    }

    public List<String> getQueuedTeamNames() {
        return Collections.unmodifiableList(collectQueueNames(rotation.size()));
    }

    public List<HellcageTopEntry> getTopWins(int limit) {
        if (limit <= 0 || wins.isEmpty()) {
            return Collections.emptyList();
        }
        return wins.entrySet().stream()
                .sorted((a, b) -> {
                    int compare = Integer.compare(b.getValue(), a.getValue());
                    if (compare != 0) return compare;
                    String nameA = getTeamName(a.getKey());
                    String nameB = getTeamName(b.getKey());
                    if (nameA == null && nameB == null) return 0;
                    if (nameA == null) return 1;
                    if (nameB == null) return -1;
                    return nameA.compareToIgnoreCase(nameB);
                })
                .limit(limit)
                .map(entry -> {
                    String name = getTeamName(entry.getKey());
                    return name == null ? null : new HellcageTopEntry(name, entry.getValue());
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    private void broadcast(String message) {
        if (message == null || message.isEmpty()) return;
        Bukkit.getOnlinePlayers().forEach(player -> player.sendMessage(CC.t(message)));
    }

    private void sendMessage(CommandSender sender, String message) {
        if (message == null || message.isEmpty()) return;
        sender.sendMessage(CC.t(message));
    }

    private TeamManager getTeamManager() {
        return getInstance().getTeamManager();
    }

    private String getLanguage(String path) {
        return getLanguageConfig().getString(path);
    }

    private HellcageParticipant getParticipant(PlayerTeam team) {
        return participants.get(team.getUniqueID());
    }

    private List<String> collectQueueNames(int limit) {
        if (limit <= 0) {
            limit = rotation.size();
        }
        List<String> names = new ArrayList<>();
        for (UUID teamId : rotation) {
            HellcageParticipant participant = participants.get(teamId);
            if (participant == null) continue;
            String name = refreshParticipantName(participant);
            if (name == null || name.isEmpty()) {
                continue;
            }
            names.add(name);
            if (names.size() >= limit) {
                break;
            }
        }
        return names;
    }

    private String getTeamName(UUID teamId) {
        PlayerTeam team = getTeamById(teamId);
        if (team != null) {
            return team.getName();
        }

        HellcageParticipant participant = participants.get(teamId);
        return participant != null ? participant.getName() : null;
    }

    private String refreshParticipantName(HellcageParticipant participant) {
        PlayerTeam team = getTeamById(participant.getTeamId());
        if (team != null) {
            String latestName = team.getName();
            if (!latestName.equals(participant.getName())) {
                participant.updateName(latestName);
            }
            return latestName;
        }
        return participant.getName();
    }

    private String formatMatch(String teamOne, String teamTwo) {
        return teamOne + " vs " + teamTwo;
    }

    public Map<UUID, Integer> getWins() {
        return Collections.unmodifiableMap(wins);
    }

    public Collection<HellcageParticipant> getParticipantList() {
        return Collections.unmodifiableCollection(participants.values());
    }

    public void handleDeathProcessed(Player player) {
        HellcagePlayerState state = currentMatch != null ? currentMatch.getStates().get(player.getUniqueId()) : null;
        if (state != null) {
            storedStates.put(player.getUniqueId(), state);
        }
    }

    @Override
    public void disable() {
        stopAutoScheduler();
        if (currentMatch != null) {
            endMatch(null, null);
        }
        participants.clear();
        rotation.clear();
        protectedPlayers.clear();
    }

    private static final class HellcageParticipant {
        private final UUID teamId;
        private String name;

        HellcageParticipant(UUID teamId, String name) {
            this.teamId = teamId;
            this.name = name;
        }

        public UUID getTeamId() {
            return teamId;
        }

        public String getName() {
            return name;
        }

        public void updateName(String name) {
            this.name = name;
        }
    }

    public static final class HellcageTopEntry {
        private final String name;
        private final int wins;

        public HellcageTopEntry(String name, int wins) {
            this.name = name;
            this.wins = wins;
        }

        public String getName() {
            return name;
        }

        public int getWins() {
            return wins;
        }
    }
}
