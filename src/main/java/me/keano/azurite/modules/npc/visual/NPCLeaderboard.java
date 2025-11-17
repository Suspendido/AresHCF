package me.keano.azurite.modules.npc.visual;


import com.gmail.filoghost.holographicdisplays.api.Hologram;
import com.gmail.filoghost.holographicdisplays.api.HologramsAPI;
import dev.dani.waternpc.WaterNPC;
import dev.dani.waternpc.hologram.hologram.line.impl.HologramTextLine;
import dev.dani.waternpc.npc.NPC;
import dev.dani.waternpc.npc.model.NPCCooldown;
import dev.dani.waternpc.npc.model.NPCProperties;
import dev.dani.waternpc.npc.model.NPCRotation;
import dev.dani.waternpc.npc.model.effect.NPCEffectType;
import dev.dani.waternpc.npc.model.hologram.NPCHologram;
import dev.dani.waternpc.npc.model.hologram.NPCHologramLine;
import dev.dani.waternpc.npc.model.skin.NPCSkin;
import dev.dani.waternpc.util.TextureUtil;
import dev.dani.waternpc.util.particles.ParticleType;
import me.keano.azurite.modules.framework.Module;
import me.keano.azurite.modules.npc.NPCLeaderboardManager;
import me.keano.azurite.modules.users.User;
import me.keano.azurite.modules.users.UserManager;
import me.keano.azurite.utils.CC;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public class NPCLeaderboard extends Module<NPCLeaderboardManager> {

    private final Map<Integer, NPC> npcs = new HashMap<>();
    private LeaderboardType currentType = LeaderboardType.KILLS;
    private BukkitTask rotationTask;
    private Hologram hologram;
    private Map<dev.dani.waternpc.util.particles.ParticleType, NPCEffectType> effectTypeMap;

    public NPCLeaderboard(NPCLeaderboardManager manager) {
        super(manager);
        effectTypeMap = new HashMap<>();
        effectTypeMap.put(ParticleType.of("REDSTONE"), NPCEffectType.CIRCLE);
    }

    public void init() {
        Bukkit.getScheduler().runTaskLater(getInstance(), () -> {
            updateLeaderboard(currentType);
            startRotationTask();
        }, 20L * 5);
    }

    private void startRotationTask() {
        rotationTask = new BukkitRunnable() {
            @Override
            public void run() {
                rotateToNextType();
            }
        }.runTaskTimer(getInstance(), 20L * 90, 20L * 90);
    }

    private void rotateToNextType() {
        LeaderboardType nextType = currentType.getNext();
        getInstance().getLogger().info("[NPCLeaderboard] Rotating from " + currentType.name() + " to " + nextType.name());
        updateLeaderboard(nextType);
        currentType = nextType;
    }

    private void updateLeaderboard(LeaderboardType type) {
        Location top1 = getManager().getLocation(1);
        Location top2 = getManager().getLocation(2);
        Location top3 = getManager().getLocation(3);

        UserManager userManager = getInstance().getUserManager();
        List<User> topUsers = type.getTopUsers(userManager);

        if (top1 != null) updateOrCreateNpc(topUsers.size() >= 1 ? topUsers.get(0) : null, top1, 1, type);
        if (top2 != null) updateOrCreateNpc(topUsers.size() >= 2 ? topUsers.get(1) : null, top2, 2, type);
        if (top3 != null) updateOrCreateNpc(topUsers.size() >= 3 ? topUsers.get(2) : null, top3, 3, type);

        updateTypeHologram(type);
    }

    private void updateOrCreateNpc(User user, Location location, int position, LeaderboardType type) {
        NPC npc = npcs.get(position);
        String name = (user != null) ? user.getName() : "No Data";
        String value = (user != null) ? String.valueOf(getValue(type, user)) : "0";
        NPCSkin skin = (user != null) ? TextureUtil.fetchSkin(user.getName()) : NPCSkin.defaultSkin();
        if (skin == null) skin = NPCSkin.defaultSkin();

        if (npc != null) {
            npc.destroyAll();

            NPCSkin skin = TextureUtil.fetchSkin(user.getName());
            npc.setSkin(skin == null ? NPCSkin.defaultSkin() : skin);
            npc.setProperties(
                    NPCProperties.builder()
                            .hologram(NPCHologram.builder()
                                    .lines(Arrays.asList(
                                            new NPCHologramLine(new HologramTextLine(CC.t(
                                                    getInstance().getConfigsObject()
                                                            .getLanguageConfig().getString("NPC-LEADERBOARD.NAME", "&7#" + position)
                                                            .replace("<position>", String.valueOf(position))
                                                            .replace("<color>", getColor(position))
                                            ))),
                                            new NPCHologramLine(new HologramTextLine(CC.t(getColor(position) + name))),
                                            new NPCHologramLine(new HologramTextLine(CC.t(
                                                    getInstance().getConfigsObject()
                                                            .getLanguageConfig().getString("NPC-LEADERBOARD.FORMAT", "&f%value% &7%type%")
                                                            .replace("<value>", value)
                                                            .replace("<type>", type.name())
                                                            .replace("<color>", getColor(position))
                                            )))
                                    ))
                                    .build())
                            .cooldown(NPCCooldown.defaultCooldown())
                            .effects(effectTypeMap)
                            .swingOnUnFocus(false)
                            .showName(false)
                            .look(false)
                            .build()
            );
            npc.getHologram().setEnabled(true);
            npc.spawnHologram();
            npc.spawnAll();
            return;
        }

        createNpc(user, location, position, type);
    }

    private void createNpc(User user, Location location, int position, LeaderboardType type) {
        try {
            String name = (user != null) ? user.getName() : "No Data";
            String value = (user != null) ? String.valueOf(getValue(type, user)) : "0";
            NPCSkin skin = (user != null) ? TextureUtil.fetchSkin(user.getName()) : NPCSkin.defaultSkin();
            if (skin == null) skin = NPCSkin.defaultSkin();

            String npcName = "leaderboard_top_" + position;
            NPC npc = new NPC(WaterNPC.get(), npcName);
            npc.setDisplayName(name);
            npc.setLocation(location);
            npc.setRotation(
                    NPCRotation.builder()
                            .yaw(location.getYaw())
                            .headYaw(location.getYaw())
                            .pitch(location.getPitch())
                            .build()
            );

            npc.setSkin(skin);
            npc.setProperties(
                    NPCProperties.builder()
                            .hologram(NPCHologram.builder()
                                    .lines(Arrays.asList(
                                            new NPCHologramLine(new HologramTextLine(CC.t(
                                                    getInstance().getConfigsObject()
                                                            .getLanguageConfig().getString("NPC-LEADERBOARD.NAME", "&7#" + position)
                                                            .replace("<position>", String.valueOf(position))
                                                            .replace("<color>", getColor(position))
                                            ))),
                                            new NPCHologramLine(new HologramTextLine(CC.t(getColor(position) + name))),
                                            new NPCHologramLine(new HologramTextLine(CC.t(
                                                    getInstance().getConfigsObject()
                                                            .getLanguageConfig().getString("NPC-LEADERBOARD.FORMAT", "&f%value% &7%type%")
                                                            .replace("<value>", value)
                                                            .replace("<type>", type.name())
                                                            .replace("<color>", getColor(position))
                                            )))
                                    ))
                                    .build())
                            .cooldown(NPCCooldown.defaultCooldown())
                            .effects(effectTypeMap)
                            .swingOnUnFocus(false)
                            .showName(false)
                            .look(false)
                            .build()
            );
            npc.getHologram().setEnabled(true);
            npc.spawnHologram();
            npc.spawnAll();
            npcs.put(position, npc);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }


    private void updateTypeHologram(LeaderboardType type) {
        if (hologram != null) {
            hologram.delete();
            hologram = null;
        }

        Location top1 = getManager().getLocation(1);
        if (top1 == null) return;

        final HologramAPI api = HologramAPI.get(getInstance());
        hologram = api.builder(top1.clone().add(0, 3, 0))
                .addTextLine(CC.t("&cLeaderboard " + type.name()))
                .build();

        Bukkit.getOnlinePlayers().forEach(p -> hologram.spawn(p));
    }

    public void shutdown() {
        if (rotationTask != null) rotationTask.cancel();

        npcs.values().forEach(NPC::destroyAll);
        npcs.clear();

        if (hologram != null) {
            hologram.delete();
            hologram = null;
        }
    }

    private int getValue(LeaderboardType type, User user) {
        switch (type) {
            case KILLS: return user.getKills();
            case DEATHS: return user.getDeaths();
            case KDR: return (int) user.getKDR();
            case BALANCE: return user.getBalance();
            case KILLSTREAKS: return user.getKillstreak();
            default: return 0;
        }
    }

    private String getColor(int position) {
        switch (position) {
            case 1: return getInstance().getConfigsObject()
                    .getLanguageConfig().getString("NPC-LEADERBOARD.TOP-1-COLOR");
            case 2: return getInstance().getConfigsObject()
                    .getLanguageConfig().getString("NPC-LEADERBOARD.TOP-2-COLOR");
            case 3: return getInstance().getConfigsObject()
                    .getLanguageConfig().getString("NPC-LEADERBOARD.TOP-3-COLOR");
            default: return "&f";
        }
    }

    private enum LeaderboardType {
        KILLS { List<User> getTopUsers(UserManager um) { return um.getTopKills(); } },
        DEATHS { List<User> getTopUsers(UserManager um) { return um.getTopDeaths(); } },
        KDR { List<User> getTopUsers(UserManager um) { return um.getTopKDR(); } },
        KILLSTREAKS { List<User> getTopUsers(UserManager um) { return um.getTopKillStreaks(); } },
        BALANCE { List<User> getTopUsers(UserManager um) { return um.getTopbalance(); } };

        abstract List<User> getTopUsers(UserManager userManager);

        LeaderboardType getNext() {
            LeaderboardType[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }
}
