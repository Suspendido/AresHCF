package me.keano.azurite.modules.signs.kitmap.menu;

import me.keano.azurite.modules.framework.menu.Menu;
import me.keano.azurite.modules.framework.menu.MenuManager;
import me.keano.azurite.modules.framework.menu.button.Button;
import me.keano.azurite.utils.CC;
import me.keano.azurite.utils.ItemUtils;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.HashMap;
import java.util.Map;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 10/6/2025
 * Project: Ares
 */

public class RefillCategoryMenu extends Menu {

    private static final String REFILL_PATH = "SIGNS_CONFIG.REFILL_SIGN";
    private final String categoryPath;

    public RefillCategoryMenu(MenuManager manager, Player player, String categoryId) {
        super(
                manager,
                player,
                resolveTitle(manager, categoryId),
                resolveSize(manager, categoryId),
                false
        );
        this.categoryPath = REFILL_PATH + ".CATEGORIES." + categoryId;
        setAllowInteract(true);
    }

    private static String resolveTitle(MenuManager manager, String categoryId) {
        String path = REFILL_PATH + ".CATEGORIES." + categoryId + ".MENU_TITLE";
        return manager.getConfig().getString(path,
                manager.getConfig().getString(REFILL_PATH + ".MENU_TITLE", "&dRefill"));
    }

    private static int resolveSize(MenuManager manager, String categoryId) {
        String path = REFILL_PATH + ".CATEGORIES." + categoryId + ".MENU_SIZE";
        return manager.getConfig().getInt(path,
                manager.getConfig().getInt(REFILL_PATH + ".MENU_SIZE", 27));
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        Map<Integer, Button> buttons = new HashMap<>();
        ConfigurationSection itemsSection = getConfig().getConfigurationSection(categoryPath + ".ITEMS");

        if (itemsSection == null) {
            return buttons;
        }

        for (String key : itemsSection.getKeys(false)) {
            ConfigurationSection itemSection = itemsSection.getConfigurationSection(key);

            if (itemSection == null) {
                continue;
            }

            int slot = itemSection.getInt("SLOT", 1);
            ItemStack display = RefillMenuUtils.buildItem(
                    getManager(),
                    itemSection.getConfigurationSection("ICON"),
                    new ItemStack(Material.CHEST)
            );
            ItemStack give = RefillMenuUtils.buildItem(
                    getManager(),
                    itemSection.getConfigurationSection("GIVE"),
                    display
            );

            boolean fillInventory = itemSection.getBoolean("FILL_INVENTORY", false);
            boolean closeOnClick = itemSection.getBoolean("CLOSE_ON_CLICK", false);
            String message = itemSection.getString("MESSAGE");
            String noSpaceMessage = itemSection.getString("MESSAGE_NO_SPACE");
            String fillSuccessMessage = itemSection.getString("MESSAGE_FILL_SUCCESS");
            String sound = itemSection.getString("SOUND");
            String soundFill = itemSection.getString("SOUND_FILL");
            String soundNoSpace = itemSection.getString("SOUND_NO_SPACE");

            buttons.put(slot, new Button() {
                @Override
                public void onClick(InventoryClickEvent e) {
                    e.setCancelled(true);
                    Player clicker = (Player) e.getWhoClicked();

                    if (fillInventory) {
                        boolean success = fillEmptySlots(clicker, give);

                        if (success) {
                            sendMessage(clicker, fillSuccessMessage,
                                    getLanguageConfig().getString("CUSTOM_SIGNS.REFILL_SIGN.FILL_SUCCESS"), give);
                            playOptionalSound(clicker, soundFill != null ? soundFill : sound);
                        } else {
                            sendMessage(clicker, noSpaceMessage,
                                    resolveNoSpaceFallback(), give);
                            playOptionalSound(clicker, soundNoSpace != null ? soundNoSpace : sound);
                        }
                    } else {
                        if (!hasEmptySlot(clicker)) {
                            sendMessage(clicker, noSpaceMessage, resolveNoSpaceFallback(), give);
                            playOptionalSound(clicker, soundNoSpace != null ? soundNoSpace : sound);

                            clicker.updateInventory();

                            if (closeOnClick) {
                                clicker.closeInventory();
                            }
                            return;
                        }

                        ItemUtils.giveItem(clicker, give.clone(), clicker.getLocation());
                        sendMessage(clicker, message,
                                getLanguageConfig().getString("CUSTOM_SIGNS.REFILL_SIGN.ITEM_SUCCESS"), give);
                        playOptionalSound(clicker, sound);
                    }

                    clicker.updateInventory();

                    if (closeOnClick) {
                        clicker.closeInventory();
                    }
                }

                @Override
                public ItemStack getItemStack() {
                    return display.clone();
                }
            });
        }

        return buttons;
    }

    private boolean fillEmptySlots(Player player, ItemStack stack) {
        PlayerInventory inventory = player.getInventory();
        boolean filledAny = false;
        ItemStack toPlace = stack.clone();

        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack current = inventory.getItem(slot);

            if (current == null || current.getType() == Material.AIR) {
                inventory.setItem(slot, toPlace.clone());
                filledAny = true;
            }
        }

        return filledAny;
    }

    private boolean hasEmptySlot(Player player) {
        return player.getInventory().firstEmpty() != -1;
    }

    private String resolveNoSpaceFallback() {
        String fallback = getLanguageConfig().getString("CUSTOM_SIGNS.REFILL_SIGN.ITEM_NO_SPACE");

        if (fallback == null || fallback.isEmpty()) {
            fallback = getLanguageConfig().getString("CUSTOM_SIGNS.REFILL_SIGN.FILL_NO_SPACE");
        }

        return fallback;
    }

    private void sendMessage(Player player, String override, String fallback, ItemStack item) {
        String message = (override != null && !override.isEmpty()) ? override : fallback;

        if (message == null || message.isEmpty()) {
            return;
        }

        player.sendMessage(CC.t(message.replace("%item%", ItemUtils.getItemName(item))));
    }

    private void playOptionalSound(Player player, String soundName) {
        if (soundName == null || soundName.isEmpty()) {
            return;
        }

        try {
            getManager().playSound(player, soundName, false);
        } catch (IllegalArgumentException ignored) {
        }
    }
}
