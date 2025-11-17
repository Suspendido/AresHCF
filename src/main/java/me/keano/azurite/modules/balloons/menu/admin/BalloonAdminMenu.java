package me.keano.azurite.modules.balloons.menu.admin;

import me.keano.azurite.modules.balloons.Balloon;
import me.keano.azurite.modules.balloons.BalloonManager;
import me.keano.azurite.modules.balloons.menu.admin.edit.BalloonEditMenu;
import me.keano.azurite.modules.balloons.menu.admin.settings.BalloonSettingsMenu;
import me.keano.azurite.modules.framework.menu.MenuManager;
import me.keano.azurite.modules.framework.menu.button.Button;
import me.keano.azurite.modules.framework.menu.paginated.PaginatedMenu;
import me.keano.azurite.utils.CC;
import me.keano.azurite.utils.ItemBuilder;
import me.keano.azurite.utils.ItemUtils;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public class BalloonAdminMenu extends PaginatedMenu {

    private final BalloonManager balloonManager;

    public BalloonAdminMenu(MenuManager manager, Player player, BalloonManager balloonManager) {
        super(manager, player, CC.t("&d&lBalloon Manager"), 54, false);
        this.balloonManager = balloonManager;
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        Map<Integer, Button> map = new LinkedHashMap<>();
        int index = 0;
        for (Balloon balloon : balloonManager.getBalloons().values()) {
            final int slot = ++index;
            map.put(slot, new Button() {
                @Override
                public void onClick(InventoryClickEvent e) {
                    e.setCancelled(true);
                    ClickType click = e.getClick();
                    if (click == ClickType.LEFT || click == ClickType.SHIFT_LEFT) {
                        new BalloonEditMenu(getManager(), player, balloonManager, balloon.getId()).open();
                        return;
                    }

                    if (click == ClickType.RIGHT) {
                        balloonManager.giveBalloonItem(player, balloon);
                        getManager().playSound(player, "ORB_PICKUP", false);
                        return;
                    }

                    if (click == ClickType.SHIFT_RIGHT) {
                        if (!balloonManager.deleteBalloon(balloon.getId())) {
                            player.sendMessage(CC.t("&cUnable to remove balloon."));
                            return;
                        }
                        player.sendMessage(CC.t("&cBalloon removed."));
                        getManager().playSound(player, "ITEM_BREAK", false);
                        update();
                    }
                }

                @Override
                public ItemStack getItemStack() {
                    return new ItemBuilder(balloon.createMenuIcon().clone())
                            .setName(CC.t("&d" + balloon.getDisplayName()))
                            .setLore(
                                    CC.t("&7ID: &f" + balloon.getId()),
                                    CC.t("&7Effects: &f" + (balloon.getEffects().isEmpty() ? "None" : balloon.getEffects().size())),
                                    CC.t("&7Particles: &f" + (balloon.getParticles().isEnabled() ? balloon.getParticles().getType().name() : "Disabled")),
                                    " ",
                                    CC.t("&eLeft-Click &7- Edit"),
                                    CC.t("&eRight-Click &7- Give Item"),
                                    CC.t("&eShift-Right &7- Delete")
                            )
                            .toItemStack();
                }
            });
        }

        map.put(43, createNewButton(player));
        map.put(44, settingsButton(player));
        map.put(45, reloadButton(player));

        return map;
    }

    private Button createNewButton(Player player) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                AtomicReference<String> chosenId = new AtomicReference<>();
                balloonManager.requestInput(player,
                        "Enter the new balloon ID (no spaces)",
                        (p, text) -> {
                            String trimmed = text.trim();
                            if (trimmed.length() < 3 || trimmed.length() > 32) {
                                p.sendMessage(CC.t("&cID must be between 3 and 32 characters."));
                                return false;
                            }
                            String id = trimmed.replace(' ', '_').toUpperCase(Locale.ROOT);
                            if (!id.matches("[A-Z0-9_\\-]+")) {
                                p.sendMessage(CC.t("&cOnly letters, numbers, hyphen and underscore are allowed."));
                                return false;
                            }
                            if (!balloonManager.createBalloonDefinition(id, "&f" + id)) {
                                p.sendMessage(CC.t("&cThat ID is already in use."));
                                return false;
                            }
                            chosenId.set(id);
                            p.sendMessage(CC.t("&aBalloon &f" + id + " &acreated."));
                            return true;
                        },
                        () -> {
                            String id = chosenId.get();
                            if (id != null) {
                                new BalloonEditMenu(getManager(), player, balloonManager, id).open();
                            } else {
                                update();
                            }
                        },
                        () -> new BalloonAdminMenu(getManager(), player, balloonManager).open());
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.ANVIL)
                        .setName("&aCreate Balloon")
                        .setLore("&7Open prompt to create a new balloon")
                        .toItemStack();
            }
        };
    }

    private Button settingsButton(Player player) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                new BalloonSettingsMenu(getManager(), player, balloonManager).open();
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.REDSTONE_COMPARATOR)
                        .setName("&bMessages & Sounds")
                        .setLore("&7Edit menu title, messages and sounds")
                        .toItemStack();
            }
        };
    }

    private Button reloadButton(Player player) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                balloonManager.reload();
                player.sendMessage(CC.t("&aBalloons reloaded from configuration."));
                update();
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(ItemUtils.getMat("BOOK_AND_QUILL"))
                        .setName("&eReload")
                        .setLore("&7Reload configuration file")
                        .toItemStack();
            }
        };
    }
}
