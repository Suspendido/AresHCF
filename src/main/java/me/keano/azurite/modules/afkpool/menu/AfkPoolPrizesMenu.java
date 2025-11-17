package me.keano.azurite.modules.afkpool.menu;

import me.keano.azurite.modules.afkpool.AfkPoolManager;
import me.keano.azurite.modules.framework.menu.Menu;
import me.keano.azurite.modules.framework.menu.MenuManager;
import me.keano.azurite.modules.framework.menu.button.Button;
import me.keano.azurite.utils.CC;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/10/2025
 * Project: Ares
 */

public class AfkPoolPrizesMenu extends Menu {

    private final AfkPoolManager afkPoolManager;

    public AfkPoolPrizesMenu(MenuManager manager, Player player, AfkPoolManager afkPoolManager) {
        super(manager, player, CC.t("&bAFK Pool Prizes"), 54, false);
        this.afkPoolManager = afkPoolManager;
        this.setAllowInteract(true);
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        Map<Integer, Button> buttons = new HashMap<>();

        List<ItemStack> prizes = afkPoolManager.getPrizes();
        for (int i = 0; i < prizes.size() && i < inventory.getSize(); i++) {
            ItemStack prize = prizes.get(i);
            if (prize == null || prize.getType() == Material.AIR) continue;
            int slot = i + 1;
            buttons.put(slot, new Button() {
                @Override
                public void onClick(InventoryClickEvent e) {
                }

                @Override
                public ItemStack getItemStack() {
                    return prize;
                }
            });
        }

        return buttons;
    }

    @Override
    public void onClose() {
        List<ItemStack> collected = new ArrayList<>();
        for (ItemStack item : inventory.getContents()) {
            if (item == null || item.getType() == Material.AIR) continue;
            collected.add(item.clone());
        }
        afkPoolManager.savePrizes(collected);
        getPlayer().sendMessage(CC.t(getLanguageConfig().getString("AFK_POOL_COMMAND.PRIZES_SAVED")));
    }
}
