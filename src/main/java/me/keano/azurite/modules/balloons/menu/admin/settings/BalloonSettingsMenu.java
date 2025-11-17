package me.keano.azurite.modules.balloons.menu.admin.settings;

import me.keano.azurite.modules.balloons.BalloonManager;
import me.keano.azurite.modules.balloons.menu.admin.BalloonAdminMenu;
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

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class BalloonSettingsMenu extends Menu {

    private static final String[][] MESSAGE_KEYS = {
            {"EQUIPPED", "On Equip Message"},
            {"REMOVED", "On Unequip Message"},
            {"LOST", "On Loss Message"},
            {"BLOCKED", "Storage Blocked Message"},
            {"OBTAINED", "On Receive Message"},
            {"UNAVAILABLE", "No Balloons Message"}
    };

    private static final String[][] SOUND_KEYS = {
            {"EQUIP", "On Equip Sound"},
            {"REMOVE", "On Unequip Sound"},
            {"OBTAIN", "On Receive Sound"},
            {"BLOCKED", "Storage Blocked Sound"}
    };

    private final BalloonManager balloonManager;

    public BalloonSettingsMenu(MenuManager manager, Player player, BalloonManager balloonManager) {
        super(manager, player, CC.t("&dMessages & Sounds"), 36, false);
        this.balloonManager = balloonManager;
        setAllowInteract(false);
        setFillEnabled(true);
        ItemStack filler;
        try {
            filler = new ItemBuilder(ItemUtils.getMat("STAINED_GLASS_PANE")).setName("&7").toItemStack();
            balloonManager.setData(filler, 1);
        } catch (Exception ignored) {
            filler = new ItemBuilder(Material.THIN_GLASS).setName("&7").toItemStack();
        }
        setFiller(filler);
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        Map<Integer, Button> map = new HashMap<>();

        map.put(10, new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                balloonManager.requestInput(player,
                        "New menu title",
                        (p, text) -> {
                            if (text.trim().isEmpty()) {
                                p.sendMessage(CC.t("&cMenu title cannot be empty."));
                                return false;
                            }
                            balloonManager.setMenuTitleRaw(text);
                            p.sendMessage(CC.t("&aMenu title updated."));
                            return true;
                        },
                        () -> new BalloonSettingsMenu(getManager(), player, balloonManager).open(),
                        () -> new BalloonSettingsMenu(getManager(), player, balloonManager).open());
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.NAME_TAG)
                        .setName("&eMenu Title")
                        .setLore("&7Current: &f" + balloonManager.getMenuTitle())
                        .toItemStack();
            }
        });

        int slot = 12;
        for (String[] entry : MESSAGE_KEYS) {
            final String key = entry[0];
            final String label = entry[1];
            map.put(slot++, messageButton(player, key, label));
        }

        slot = 21;
        for (String[] entry : SOUND_KEYS) {
            final String key = entry[0];
            final String label = entry[1];
            map.put(slot++, soundButton(player, key, label));
        }

        map.put(31, new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                new BalloonAdminMenu(getManager(), player, balloonManager).open();
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.ARROW)
                        .setName("&cBack")
                        .setLore("&7Return to manager")
                        .toItemStack();
            }
        });

        return map;
    }

    private Button messageButton(Player player, String key, String label) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                balloonManager.requestInput(player,
                        "New message for " + label,
                        (p, text) -> {
                            balloonManager.setMessage(key, text);
                            p.sendMessage(CC.t("&aMessage updated."));
                            return true;
                        },
                        () -> new BalloonSettingsMenu(getManager(), player, balloonManager).open(),
                        () -> new BalloonSettingsMenu(getManager(), player, balloonManager).open());
            }

            @Override
            public ItemStack getItemStack() {
                String value;
                switch (key) {
                    case "EQUIPPED": value = balloonManager.getMessageEquipped(); break;
                    case "REMOVED": value = balloonManager.getMessageRemoved(); break;
                    case "LOST": value = balloonManager.getMessageLost(); break;
                    case "BLOCKED": value = balloonManager.getMessageBlocked(); break;
                    case "OBTAINED": value = balloonManager.getMessageObtained(); break;
                    case "UNAVAILABLE": value = balloonManager.getMessageUnavailable(); break;
                    default: value = ""; break;
                }
                return new ItemBuilder(Material.PAPER)
                        .setName("&e" + label)
                        .setLore("&7Current:", CC.t(" &f" + value), " ", "&7Click to edit")
                        .toItemStack();
            }
        };
    }

    private Button soundButton(Player player, String key, String label) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                balloonManager.requestInput(player,
                        "Sound name (use 'none' to disable)",
                        (p, text) -> {
                            String value = text.trim();
                            if (value.equalsIgnoreCase("none") || value.equalsIgnoreCase("clear")) {
                                value = "";
                            }
                            balloonManager.setSound(key, value);
                            p.sendMessage(CC.t("&aSound updated."));
                            return true;
                        },
                        () -> new BalloonSettingsMenu(getManager(), player, balloonManager).open(),
                        () -> new BalloonSettingsMenu(getManager(), player, balloonManager).open());
            }

            @Override
            public ItemStack getItemStack() {
                String value;
                switch (key) {
                    case "EQUIP": value = balloonManager.getSoundEquip(); break;
                    case "REMOVE": value = balloonManager.getSoundRemove(); break;
                    case "OBTAIN": value = balloonManager.getSoundObtain(); break;
                    case "BLOCKED": value = balloonManager.getSoundBlocked(); break;
                    default: value = ""; break;
                }
                String shown = value == null || value.isEmpty() ? "&cNone" : "&f" + value;
                return new ItemBuilder(Material.NOTE_BLOCK)
                        .setName("&e" + label)
                        .setLore("&7Current: " + shown, "&7Click to edit")
                        .toItemStack();
            }
        };
    }
}

