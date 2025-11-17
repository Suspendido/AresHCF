package me.keano.azurite.modules.users.menu;

import me.keano.azurite.modules.framework.menu.Menu;
import me.keano.azurite.modules.framework.menu.MenuManager;
import me.keano.azurite.modules.framework.menu.button.Button;
import me.keano.azurite.modules.teams.type.PlayerTeam;
import me.keano.azurite.modules.users.User;
import me.keano.azurite.modules.users.extra.StoredInventory;
import me.keano.azurite.utils.Formatter;
import me.keano.azurite.utils.ItemBuilder;
import me.keano.azurite.utils.ItemUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 18/10/2025
 * Project: Ares
 */

public class LastDeathActionMenu extends Menu {

    private final User target;
    private final int deathIndex;
    private final int inventoryIndex;
    private final StoredInventory storedInventory;
    private final Location deathLocation;
    private final String killer;
    private final String deathMessage;
    private final String teamName;
    private final double dtrBefore;
    private final double dtrAfter;
    private final Runnable backAction;

    public LastDeathActionMenu(
            MenuManager manager,
            Player viewer,
            User target,
            int deathIndex,
            int inventoryIndex,
            StoredInventory storedInventory,
            Location deathLocation,
            String killer,
            String deathMessage,
            String teamName,
            double dtrBefore,
            double dtrAfter,
            Runnable backAction
    ) {
        super(
                manager,
                viewer,
                manager.getConfig().getString("LAST_DEATHS.ACTION_MENU.TITLE"),
                manager.getConfig().getInt("LAST_DEATHS.ACTION_MENU.SIZE"),
                false
        );
        this.target = target;
        this.deathIndex = deathIndex;
        this.inventoryIndex = inventoryIndex;
        this.storedInventory = storedInventory;
        this.deathLocation = deathLocation;
        this.killer = killer;
        this.deathMessage = deathMessage;
        this.teamName = teamName;
        this.dtrBefore = dtrBefore;
        this.dtrAfter = dtrAfter;
        this.backAction = backAction;
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        Map<Integer, Button> buttons = new HashMap<>();

        addFiller(buttons);
        addViewInventoryButton(buttons);
        addTeleportButton(buttons);
        addRestoreDtrButton(buttons);
        addAdjustStatsButton(buttons);
        addBackButton(buttons);

        return buttons;
    }

    private void addFiller(Map<Integer, Button> buttons) {
        ItemStack filler = new ItemBuilder(ItemUtils.getMat(getConfig().getString("LAST_DEATHS.ACTION_MENU.FILLER.MATERIAL")))
                .setName(getConfig().getString("LAST_DEATHS.ACTION_MENU.FILLER.NAME"))
                .setLore(getConfig().getStringList("LAST_DEATHS.ACTION_MENU.FILLER.LORE"))
                .data(getManager(), getConfig().getInt("LAST_DEATHS.ACTION_MENU.FILLER.DATA"))
                .toItemStack();

        List<Integer> slots = getConfig().getIntegerList("LAST_DEATHS.ACTION_MENU.FILLER.SLOTS");
        for (Integer slot : slots) {
            buttons.put(slot, new StaticButton(filler));
        }
    }

    private void addViewInventoryButton(Map<Integer, Button> buttons) {
        ItemBuilder builder = new ItemBuilder(ItemUtils.getMat(getConfig().getString("LAST_DEATHS.ACTION_MENU.VIEW_INVENTORY.MATERIAL")))
                .setName(getConfig().getString("LAST_DEATHS.ACTION_MENU.VIEW_INVENTORY.NAME"))
                .setLore(replaceBasicPlaceholders(getConfig().getStringList("LAST_DEATHS.ACTION_MENU.VIEW_INVENTORY.LORE")))
                .data(getManager(), getConfig().getInt("LAST_DEATHS.ACTION_MENU.VIEW_INVENTORY.DATA"));

        ItemStack itemStack = (storedInventory != null ? builder.toItemStack()
                : builder.addLoreLine(getLanguageConfig().getString("LAST_DEATHS_MENU.NO_INVENTORY")).toItemStack());

        buttons.put(getConfig().getInt("LAST_DEATHS.ACTION_MENU.VIEW_INVENTORY.SLOT"), new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                if (storedInventory == null) {
                    player.sendMessage(getLanguageConfig().getString("LAST_DEATHS_MENU.NO_INVENTORY"));
                    return;
                }

                Player targetPlayer = Bukkit.getPlayer(target.getUniqueID());
                if (targetPlayer != null) {
                    new InventoryMenu(getManager(), player, targetPlayer, storedInventory, actionMenuReopen()).open();
                } else {
                    new InventoryMenu(getManager(), player, target.getName(), storedInventory, actionMenuReopen()).open();
                }
            }

            @Override
            public ItemStack getItemStack() {
                return itemStack;
            }
        });
    }

    private void addTeleportButton(Map<Integer, Button> buttons) {
        ItemStack itemStack = new ItemBuilder(ItemUtils.getMat(getConfig().getString("LAST_DEATHS.ACTION_MENU.TELEPORT.MATERIAL")))
                .setName(getConfig().getString("LAST_DEATHS.ACTION_MENU.TELEPORT.NAME"))
                .setLore(replaceBasicPlaceholders(getConfig().getStringList("LAST_DEATHS.ACTION_MENU.TELEPORT.LORE")))
                .data(getManager(), getConfig().getInt("LAST_DEATHS.ACTION_MENU.TELEPORT.DATA"))
                .toItemStack();

        buttons.put(getConfig().getInt("LAST_DEATHS.ACTION_MENU.TELEPORT.SLOT"), new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                player.closeInventory();
                if (deathLocation == null || deathLocation.getWorld() == null) {
                    player.sendMessage(getLanguageConfig().getString("LAST_DEATHS_MENU.INVALID_LOCATION"));
                    return;
                }
                player.teleport(deathLocation);
                player.sendMessage(getLanguageConfig().getString("LAST_DEATHS_MENU.TELEPORTED"));
            }

            @Override
            public ItemStack getItemStack() {
                return itemStack;
            }
        });
    }

    private void addRestoreDtrButton(Map<Integer, Button> buttons) {
        ItemStack itemStack = new ItemBuilder(ItemUtils.getMat(getConfig().getString("LAST_DEATHS.ACTION_MENU.RESTORE_DTR.MATERIAL")))
                .setName(getConfig().getString("LAST_DEATHS.ACTION_MENU.RESTORE_DTR.NAME"))
                .setLore(replaceBasicPlaceholders(getConfig().getStringList("LAST_DEATHS.ACTION_MENU.RESTORE_DTR.LORE")))
                .data(getManager(), getConfig().getInt("LAST_DEATHS.ACTION_MENU.RESTORE_DTR.DATA"))
                .toItemStack();

        buttons.put(getConfig().getInt("LAST_DEATHS.ACTION_MENU.RESTORE_DTR.SLOT"), new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                player.closeInventory();

                PlayerTeam team = getTeamForDeath();
                if (team == null) {
                    player.sendMessage(getLanguageConfig().getString("LAST_DEATHS_MENU.NO_TEAM"));
                    reopen();
                    return;
                }

                team.setDtr(dtrBefore);
                team.setMinuteRegen(false);
                getInstance().getTimerManager().getTeamRegenTimer().removeTimer(team);
                team.save();

                player.sendMessage(getLanguageConfig().getString("LAST_DEATHS_MENU.RESTORED_DTR")
                        .replace("%team%", team.getName())
                        .replace("%dtr%", team.getDtrString()));
                reopen();
            }

            @Override
            public ItemStack getItemStack() {
                return itemStack;
            }
        });
    }

    private void addAdjustStatsButton(Map<Integer, Button> buttons) {
        ItemStack itemStack = new ItemBuilder(ItemUtils.getMat(getConfig().getString("LAST_DEATHS.ACTION_MENU.ADJUST_STATS.MATERIAL")))
                .setName(getConfig().getString("LAST_DEATHS.ACTION_MENU.ADJUST_STATS.NAME"))
                .setLore(replaceBasicPlaceholders(getConfig().getStringList("LAST_DEATHS.ACTION_MENU.ADJUST_STATS.LORE")))
                .data(getManager(), getConfig().getInt("LAST_DEATHS.ACTION_MENU.ADJUST_STATS.DATA"))
                .toItemStack();

        buttons.put(getConfig().getInt("LAST_DEATHS.ACTION_MENU.ADJUST_STATS.SLOT"), new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                player.closeInventory();

                removeDeathEntry();
                adjustTeamStats();
                player.sendMessage(getLanguageConfig().getString("LAST_DEATHS_MENU.ADJUSTED_STATS")
                        .replace("%player%", target.getName()));
                reopen();
            }

            @Override
            public ItemStack getItemStack() {
                return itemStack;
            }
        });
    }

    private void addBackButton(Map<Integer, Button> buttons) {
        ItemStack itemStack = new ItemBuilder(ItemUtils.getMat(getConfig().getString("LAST_DEATHS.ACTION_MENU.BACK_BUTTON.MATERIAL")))
                .setName(getConfig().getString("LAST_DEATHS.ACTION_MENU.BACK_BUTTON.NAME"))
                .setLore(getConfig().getStringList("LAST_DEATHS.ACTION_MENU.BACK_BUTTON.LORE"))
                .data(getManager(), getConfig().getInt("LAST_DEATHS.ACTION_MENU.BACK_BUTTON.DATA"))
                .toItemStack();

        buttons.put(getConfig().getInt("LAST_DEATHS.ACTION_MENU.BACK_BUTTON.SLOT"), new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                player.closeInventory();
                reopen();
            }

            @Override
            public ItemStack getItemStack() {
                return itemStack;
            }
        });
    }

    private void reopen() {
        if (backAction != null) {
            backAction.run();
        }
    }

    private Runnable actionMenuReopen() {
        return () -> new LastDeathActionMenu(
                getManager(),
                player,
                target,
                deathIndex,
                inventoryIndex,
                storedInventory,
                deathLocation,
                killer,
                deathMessage,
                teamName,
                dtrBefore,
                dtrAfter,
                backAction
        ).open();
    }

    private void removeDeathEntry() {
        if (deathIndex >= 0 && deathIndex < target.getLastDeaths().size()) {
            target.getLastDeaths().remove(deathIndex);
        }

        if (inventoryIndex >= 0 && inventoryIndex < target.getInventories().size()) {
            target.getInventories().remove(inventoryIndex);
        }

        if (target.getDeaths() > 0) {
            target.setDeaths(target.getDeaths() - 1);
        }

        target.save();
    }

    private void adjustTeamStats() {
        PlayerTeam team = getTeamForDeath();
        if (team == null) {
            return;
        }

        if (team.getDeaths() > 0) {
            team.setDeaths(team.getDeaths() - 1);
        }

        int deathPoints = getInstance().getTeamManager().getTeamConfig().getInt("TEAM_POINTS.DEATH");
        if (deathPoints > 0) {
            team.setPoints(team.getPoints() + deathPoints);
        }

        team.save();
    }

    private PlayerTeam getTeamForDeath() {
        if (teamName == null || teamName.equalsIgnoreCase("None")) {
            return null;
        }
        return getInstance().getTeamManager().getPlayerTeam(teamName);
    }

    private List<String> replaceBasicPlaceholders(List<String> lore) {
        lore.replaceAll(line -> line
                .replace("%player%", target.getName())
                .replace("%killer%", killer)
                .replace("%deathmessage%", deathMessage)
                .replace("%team%", teamName)
                .replace("%dtr_before%", Formatter.formatDtr(dtrBefore))
                .replace("%dtr_after%", Formatter.formatDtr(dtrAfter))
        );
        return lore;
    }

    private static class StaticButton extends Button {
        private final ItemStack stack;

        private StaticButton(ItemStack stack) {
            this.stack = stack;
        }

        @Override
        public void onClick(InventoryClickEvent e) {
            e.setCancelled(true);
        }

        @Override
        public ItemStack getItemStack() {
            return stack;
        }
    }
}
