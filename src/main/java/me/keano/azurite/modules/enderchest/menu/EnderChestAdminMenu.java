package me.keano.azurite.modules.enderchest.menu;

import me.keano.azurite.modules.framework.menu.MenuManager;
import me.keano.azurite.modules.framework.menu.button.Button;
import me.keano.azurite.modules.framework.menu.paginated.PaginatedMenu;
import me.keano.azurite.modules.hooks.ranks.RankHook;
import me.keano.azurite.utils.ItemBuilder;
import me.keano.azurite.utils.ItemUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class EnderChestAdminMenu extends PaginatedMenu {

    public EnderChestAdminMenu(MenuManager manager, Player player) {
        super(manager, player, "Enderchest Admin", 54, true);
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        Map<Integer, Button> map = new HashMap<>();
        List<Player> online = Bukkit.getOnlinePlayers().stream().collect(Collectors.toList());
        int i = 0;
        for (Player target : online) {
            map.put(i++, new Button() {
                @Override
                public void onClick(InventoryClickEvent e) {
                    e.setCancelled(true);
                    if (e.getClick() == ClickType.RIGHT) {
                        if (player.hasPermission("azurite.enderchest.edit")) {
                            getInstance().getEnderchestManager().editOther(player, target.getUniqueId());
                        } else {
                            player.sendMessage("§cNo permission to edit.");
                        }
                    } else if (e.getClick() == ClickType.MIDDLE) {
                        if (player.hasPermission("azurite.enderchest.clear")) {
                            getInstance().getEnderchestManager().clear(target.getUniqueId());
                            player.sendMessage("§aCleared EC of §f" + target.getName());
                        } else {
                            player.sendMessage("§cNo permission to clear.");
                        }
                    } else {
                        if (player.hasPermission("azurite.echest.other")) {
                            getInstance().getEnderchestManager().viewOther(player, target.getUniqueId());
                        } else {
                            player.sendMessage("§cNo permission to view others.");
                        }
                    }
                }

                @Override
                public ItemStack getItemStack() {
                    RankHook rank = getInstance().getRankHook();
                    return new ItemBuilder(ItemUtils.getMatItem("SKULL_ITEM"))
                            .data(getManager(), 3)
                            .setSkullOwner(target.getName())
                            .setName("§d" + target.getName())
                            .setLore(java.util.Arrays.asList(
                                    "§7Rank: §f" + rank.getRankName(target),
                                    "§7Click: §fView EC",
                                    "§7Right-Click: §fEdit EC",
                                    "§7Middle-Click: §fClear EC"
                            ))
                            .toItemStack();
                }
            });
        }
        return map;
    }
}

