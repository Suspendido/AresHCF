package me.keano.azurite.modules.signs.kitmap.menu;

import me.keano.azurite.modules.framework.menu.Menu;
import me.keano.azurite.modules.framework.menu.MenuManager;
import me.keano.azurite.modules.framework.menu.button.Button;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * Copyright (c) 2023. Keano
 * Use or redistribution of source or file is
 * only permitted if given explicit permission.
 */
public class RefillMenu extends Menu {

    private static final String REFILL_PATH = "SIGNS_CONFIG.REFILL_SIGN";

    public RefillMenu(MenuManager manager, Player player) {
        super(
                manager,
                player,
                manager.getConfig().getString(REFILL_PATH + ".MENU_TITLE", "&dRefill"),
                manager.getConfig().getInt(REFILL_PATH + ".MENU_SIZE", 27),
                false
        );
        setAllowInteract(true);
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        Map<Integer, Button> buttons = new HashMap<>();
        ConfigurationSection categories = getConfig().getConfigurationSection(REFILL_PATH + ".CATEGORIES");

        if (categories == null) {
            return buttons;
        }

        for (String key : categories.getKeys(false)) {
            ConfigurationSection categorySection = categories.getConfigurationSection(key);

            if (categorySection == null) {
                continue;
            }

            int slot = categorySection.getInt("SLOT", 1);
            ItemStack icon = RefillMenuUtils.buildItem(
                    getManager(),
                    categorySection.getConfigurationSection("ICON"),
                    new ItemStack(Material.CHEST)
            );

            String categoryId = key;
            buttons.put(slot, new Button() {
                @Override
                public void onClick(InventoryClickEvent e) {
                    e.setCancelled(true);
                    Player clicker = (Player) e.getWhoClicked();
                    new RefillCategoryMenu(getManager(), clicker, categoryId).open();
                }

                @Override
                public ItemStack getItemStack() {
                    return icon.clone();
                }
            });
        }

        return buttons;
    }
}
