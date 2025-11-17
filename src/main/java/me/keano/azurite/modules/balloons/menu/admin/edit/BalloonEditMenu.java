package me.keano.azurite.modules.balloons.menu.admin.edit;

import me.keano.azurite.modules.balloons.Balloon;
import me.keano.azurite.modules.balloons.BalloonManager;
import me.keano.azurite.modules.balloons.menu.admin.BalloonAdminMenu;
import me.keano.azurite.modules.balloons.menu.admin.edit.effects.BalloonEffectsMenu;
import me.keano.azurite.modules.balloons.menu.admin.edit.particles.BalloonParticlesMenu;
import me.keano.azurite.modules.framework.menu.Menu;
import me.keano.azurite.modules.framework.menu.MenuManager;
import me.keano.azurite.modules.framework.menu.button.Button;
import me.keano.azurite.utils.CC;
import me.keano.azurite.utils.ItemBuilder;
import me.keano.azurite.utils.ItemUtils;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class BalloonEditMenu extends Menu {

    private final BalloonManager balloonManager;
    private final String balloonId;

    public BalloonEditMenu(MenuManager manager, Player player, BalloonManager balloonManager, String balloonId) {
        super(manager, player, CC.t("&dEdit Balloon"), 27, false);
        this.balloonManager = balloonManager;
        this.balloonId = balloonId;
        setAllowInteract(false);
        setFillEnabled(true);
        ItemStack filler;
        try {
            filler = new ItemBuilder(ItemUtils.getMat("STAINED_GLASS_PANE")).setName("&7").toItemStack();
            balloonManager.setData(filler, 7);
        } catch (Exception ignored) {
            filler = new ItemBuilder(Material.THIN_GLASS).setName("&7").toItemStack();
        }
        setFiller(filler);
    }

    private Balloon getBalloon() {
        return balloonManager.getBalloons().get(balloonId);
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        Balloon balloon = getBalloon();
        if (balloon == null) {
            player.closeInventory();
            player.sendMessage(CC.t("&cThis balloon no longer exists."));
            return Collections.emptyMap();
        }

        Map<Integer, Button> map = new HashMap<>();

        map.put(10, new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(balloon.createTemplateItem().clone())
                        .setName(CC.t("&d" + balloon.getDisplayName()))
                        .setLore(Arrays.asList(
                                CC.t("&7ID: &f" + balloon.getId()),
                                CC.t("&7Effects: &f" + (balloon.getEffects().isEmpty() ? "None" : balloon.getEffects().size())),
                                CC.t("&7Particles: &f" + (balloon.getParticles().isEnabled() ? balloon.getParticles().getType().name() : "Disabled"))
                        ))
                        .toItemStack();
            }
        });

        map.put(11, renameButton(player));
        map.put(12, descriptionButton(player));
        map.put(13, textureButton(player));
        map.put(14, glowButton(player));
        map.put(15, itemButton(player));
        map.put(16, iconButton(player));
        map.put(19, effectsButton(player));
        map.put(20, particlesButton(player));
        map.put(22, giveItemButton(player));
        map.put(24, backButton(player));
        map.put(25, deleteButton(player));

        return map;
    }

    private Button renameButton(Player player) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                balloonManager.requestInput(player,
                        "New name (use & for colors)",
                        (p, text) -> {
                            if (text.trim().isEmpty()) {
                                p.sendMessage(CC.t("&cName cannot be empty."));
                                return false;
                            }
                            balloonManager.setDisplayName(balloonId, text);
                            p.sendMessage(CC.t("&aName updated."));
                            return true;
                        },
                        () -> new BalloonEditMenu(getManager(), player, balloonManager, balloonId).open(),
                        () -> new BalloonEditMenu(getManager(), player, balloonManager, balloonId).open());
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.NAME_TAG)
                        .setName("&eRename")
                        .setLore("&7Current: &f" + getBalloon().getDisplayName())
                        .toItemStack();
            }
        };
    }

    private Button descriptionButton(Player player) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                balloonManager.requestInput(player,
                        "Description (use | for line breaks, 'clear' to reset)",
                        (p, text) -> {
                            if (text.equalsIgnoreCase("clear")) {
                                balloonManager.setDescription(balloonId, Collections.emptyList());
                                p.sendMessage(CC.t("&aDescription cleared."));
                                return true;
                            }
                            String[] parts = text.split("\\|");
                            List<String> lines = new java.util.ArrayList<>();
                            for (String part : parts) {
                                if (part.trim().isEmpty()) continue;
                                lines.add(part.trim());
                            }
                            balloonManager.setDescription(balloonId, lines);
                            p.sendMessage(CC.t("&aDescription updated."));
                            return true;
                        },
                        () -> new BalloonEditMenu(getManager(), player, balloonManager, balloonId).open(),
                        () -> new BalloonEditMenu(getManager(), player, balloonManager, balloonId).open());
            }

            @Override
            public ItemStack getItemStack() {
                ItemBuilder builder = new ItemBuilder(Material.BOOK_AND_QUILL)
                        .setName("&eDescription")
                        .addLoreLine("&7Current:");
                List<String> lines = getBalloon().getDescription();
                if (lines.isEmpty()) {
                    builder.addLoreLine(" &cNone");
                } else {
                    lines.forEach(line -> builder.addLoreLine(" &f" + CC.t(line)));
                }
                builder.addLoreLine(" ");
                builder.addLoreLine("&eClick &7to edit");
                return builder.toItemStack();
            }
        };
    }

    private Button textureButton(Player player) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                balloonManager.requestInput(player,
                        "Enter texture base64 (or 'clear')",
                        (p, text) -> {
                            if (text.equalsIgnoreCase("clear")) {
                                balloonManager.setTexture(balloonId, "");
                                p.sendMessage(CC.t("&aTexture cleared."));
                                return true;
                            }
                            if (text.length() < 16) {
                                p.sendMessage(CC.t("&cValue too short."));
                                return false;
                            }
                            balloonManager.setTexture(balloonId, text.trim());
                            p.sendMessage(CC.t("&aTexture updated."));
                            return true;
                        },
                        () -> new BalloonEditMenu(getManager(), player, balloonManager, balloonId).open(),
                        () -> new BalloonEditMenu(getManager(), player, balloonManager, balloonId).open());
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.PAPER)
                        .setName("&eBalloon Texture")
                        .setLore("&7Current: &f" + (getBalloon().getTexture().isEmpty() ? "&cNone" : "&aCustom"))
                        .toItemStack();
            }
        };
    }

    private Button glowButton(Player player) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                boolean glow = balloonManager.toggleGlow(balloonId);
                player.sendMessage(CC.t(glow ? "&aGlow enabled." : "&cGlow disabled."));
                new BalloonEditMenu(getManager(), player, balloonManager, balloonId).open();
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.GLOWSTONE_DUST)
                        .setName("&eItem Glow")
                        .setLore("&7State: " + (getBalloon().isGlow() ? "&aEnabled" : "&cDisabled"))
                        .toItemStack();
            }
        };
    }

    private Button itemButton(Player player) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                ItemStack hand = balloonManager.getItemInHand(player);
                if (hand == null) {
                    player.sendMessage(CC.t("&cHold an item in your hand."));
                    return;
                }
                balloonManager.setBalloonItem(balloonId, hand.clone());
                player.sendMessage(CC.t("&aMain item updated."));
                new BalloonEditMenu(getManager(), player, balloonManager, balloonId).open();
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.CHEST)
                        .setName("&eMain Item")
                        .setLore("&7Use the item in your hand")
                        .toItemStack();
            }
        };
    }

    private Button iconButton(Player player) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                ItemStack hand = balloonManager.getItemInHand(player);
                if (hand == null) {
                    player.sendMessage(CC.t("&cHold an item in your hand."));
                    return;
                }
                balloonManager.setMenuIcon(balloonId, hand.clone());
                player.sendMessage(CC.t("&aMenu icon updated."));
                new BalloonEditMenu(getManager(), player, balloonManager, balloonId).open();
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.PAINTING)
                        .setName("&eMenu Icon")
                        .setLore("&7Use the item in your hand")
                        .toItemStack();
            }
        };
    }

    private Button effectsButton(Player player) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                new BalloonEffectsMenu(getManager(), player, balloonManager, balloonId).open();
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.POTION)
                        .setName("&eEffects")
                        .setLore("&7Configure applied effects")
                        .toItemStack();
            }
        };
    }

    private Button particlesButton(Player player) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                new BalloonParticlesMenu(getManager(), player, balloonManager, balloonId).open();
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.BLAZE_POWDER)
                        .setName("&eParticles")
                        .setLore("&7Adjust type, color and size")
                        .toItemStack();
            }
        };
    }

    private Button giveItemButton(Player player) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                balloonManager.giveBalloonItem(player, getBalloon());
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.ENDER_CHEST)
                        .setName("&eGive Item")
                        .setLore("&7Adds this balloon item to your inventory")
                        .toItemStack();
            }
        };
    }

    private Button backButton(Player player) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                new BalloonAdminMenu(getManager(), player, balloonManager).open();
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.ARROW)
                        .setName("&cBack")
                        .setLore("&7Return to the previous menu")
                        .toItemStack();
            }
        };
    }

    private Button deleteButton(Player player) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                if (e.getClick() != ClickType.SHIFT_RIGHT && e.getClick() != ClickType.SHIFT_LEFT) {
                    player.sendMessage(CC.t("&cUse Shift + Click to confirm."));
                    return;
                }
                if (balloonManager.deleteBalloon(balloonId)) {
                    player.sendMessage(CC.t("&cBalloon deleted."));
                }
                new BalloonAdminMenu(getManager(), player, balloonManager).open();
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.BARRIER)
                        .setName("&cDelete Balloon")
                        .setLore("&7Shift-click to confirm")
                        .toItemStack();
            }
        };
    }
}
