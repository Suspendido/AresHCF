package me.keano.azurite.modules.balloons.menu.player;

import me.keano.azurite.modules.balloons.Balloon;
import me.keano.azurite.modules.balloons.BalloonManager;
import me.keano.azurite.modules.framework.menu.Menu;
import me.keano.azurite.modules.framework.menu.MenuManager;
import me.keano.azurite.modules.framework.menu.button.Button;
import me.keano.azurite.utils.CC;
import me.keano.azurite.utils.ItemBuilder;
import me.keano.azurite.utils.ItemUtils;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class BalloonStorageMenu extends Menu {

    private static final int STORAGE_SLOT = 5;

    private final BalloonManager balloonManager;

    public BalloonStorageMenu(MenuManager manager, Player player, BalloonManager balloonManager) {
        super(manager, player, balloonManager.getMenuTitle(), 9, false);
        this.balloonManager = balloonManager;
        setAllowInteract(false);
        setFillEnabled(true);
        setFiller(createFiller());
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        Map<Integer, Button> map = new HashMap<>();
        map.put(STORAGE_SLOT, storageButton(player));
        map.put(3, infoButton());
        map.put(7, dropInfoButton());
        return map;
    }

    @Override
    public void onClickOwn(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        if (!event.isShiftClick()) return;

        ItemStack current = event.getCurrentItem();
        if (current == null || current.getType() == Material.AIR) return;

        Player clicker = (Player) event.getWhoClicked();
        Balloon balloon = balloonManager.getBalloonFromItem(current);
        if (balloon == null) return;

        if (current.getAmount() != 1) {
            event.setCancelled(true);
            clicker.sendMessage(CC.t("&cSplit the stack before storing your balloon."));
            return;
        }

        event.setCancelled(true);
        ItemStack previous = balloonManager.storeBalloonItem(clicker, current, true);
        event.setCurrentItem(null);
        if (previous != null) {
            ItemUtils.giveItem(clicker, previous, clicker.getLocation());
        }
        update();
    }

    private Button storageButton(Player viewer) {
        UUID uuid = viewer.getUniqueId();
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent event) {
                event.setCancelled(true);
                if (!(event.getWhoClicked() instanceof Player)) return;

                Player clicker = (Player) event.getWhoClicked();
                ItemStack cursor = event.getCursor();

                if (cursor != null && cursor.getType() != Material.AIR) {
                    if (cursor.getAmount() != 1) {
                        clicker.sendMessage(CC.t("&cPlace a single balloon item."));
                        return;
                    }

                    Balloon balloon = balloonManager.getBalloonFromItem(cursor);
                    if (balloon == null) {
                        clicker.sendMessage(CC.t("&cOnly balloon items can be stored here."));
                        return;
                    }

                    ItemStack previous = balloonManager.storeBalloonItem(clicker, cursor, true);
                    clicker.setItemOnCursor(null);
                    if (previous != null) {
                        ItemUtils.giveItem(clicker, previous, clicker.getLocation());
                    }
                    update();
                    return;
                }

                ItemStack stored = balloonManager.getStoredBalloonItem(uuid);
                if (stored == null) {
                    clicker.sendMessage(CC.t("&cYou do not have a stored balloon."));
                    return;
                }

                ItemStack returned = balloonManager.removeStoredBalloonItem(clicker, true);
                if (returned != null) {
                    ItemUtils.giveItem(clicker, returned, clicker.getLocation());
                }
                update();
            }

            @Override
            public ItemStack getItemStack() {
                ItemStack stored = balloonManager.getStoredBalloonItem(uuid);
                if (stored != null) {
                    return stored;
                }
                return new ItemBuilder(Material.ENDER_CHEST)
                        .setName("&dBalloon Slot")
                        .setLore(
                                "&7Place a balloon item here to",
                                "&7activate it.",
                                " ",
                                "&7Click with an empty cursor to",
                                "&7retrieve the stored balloon."
                        )
                        .toItemStack();
            }
        };
    }

    private Button infoButton() {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent event) {
                event.setCancelled(true);
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.BOOK_AND_QUILL)
                        .setName("&bHow to use")
                        .setLore(
                                "&7Drag a balloon item from your",
                                "&7inventory into the center slot",
                                "&7to equip it instantly."
                        )
                        .toItemStack();
            }
        };
    }

    private Button dropInfoButton() {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent event) {
                event.setCancelled(true);
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.PAPER)
                        .setName("&bStorage rules")
                        .setLore(
                                "&7Stored balloons drop on death",
                                "&7and can be retrieved by",
                                "&7clicking the center slot."
                        )
                        .toItemStack();
            }
        };
    }

    private ItemStack createFiller() {
        Material material;
        try {
            material = ItemUtils.getMat("STAINED_GLASS_PANE");
        } catch (Exception e) {
            material = Material.THIN_GLASS;
        }

        ItemStack filler = new ItemBuilder(material).setName("&7").toItemStack();
        if (material.name().equals("STAINED_GLASS_PANE")) {
            balloonManager.setData(filler, 7);
        }
        return filler;
    }
}
