package me.keano.azurite.modules.balloons.menu.admin.edit.effects;

import me.keano.azurite.modules.balloons.Balloon;
import me.keano.azurite.modules.balloons.BalloonManager;
import me.keano.azurite.modules.balloons.menu.admin.edit.BalloonEditMenu;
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
import org.bukkit.potion.PotionEffectType;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 27/9/2025
 * Project: Ares
 */

public class BalloonEffectsMenu extends Menu {

    private final BalloonManager balloonManager;
    private final String balloonId;

    public BalloonEffectsMenu(MenuManager manager, Player player, BalloonManager balloonManager, String balloonId) {
        super(manager, player, CC.t("&dBalloon Effects"), 27, false);
        this.balloonManager = balloonManager;
        this.balloonId = balloonId;
        setAllowInteract(false);
        setFillEnabled(true);
        ItemStack filler;
        try {
            filler = new ItemBuilder(ItemUtils.getMat("STAINED_GLASS_PANE")).setName("&7").toItemStack();
            balloonManager.setData(filler, 15);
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
            return java.util.Collections.emptyMap();
        }

        Map<Integer, Button> map = new HashMap<>();
        int slot = 10;
        for (Map.Entry<PotionEffectType, Integer> entry : balloon.getEffects().entrySet()) {
            PotionEffectType type = entry.getKey();
            int amplifier = entry.getValue();
            if (type == null) continue;
            final String effectName = type.getName();
            map.put(slot++, new Button() {
                @Override
                public void onClick(InventoryClickEvent e) {
                    e.setCancelled(true);
                    if (balloonManager.removeEffect(balloonId, type)) {
                        player.sendMessage(CC.t("&cEffect " + effectName + " removed."));
                    }
                    new BalloonEffectsMenu(getManager(), player, balloonManager, balloonId).open();
                }

                @Override
                public ItemStack getItemStack() {
                    return new ItemBuilder(Material.POTION)
                            .setName("&e" + effectName + " &7(Level " + (amplifier + 1) + ")")
                            .setLore("&7Click to remove")
                            .toItemStack();
                }
            });
        }

        map.put(22, new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                balloonManager.requestInput(player,
                        "Format: effect level (e.g. SPEED 2)",
                        (p, text) -> {
                            String[] parts = text.trim().split("\\s+");
                            if (parts.length < 1) {
                                p.sendMessage(CC.t("&cYou must type an effect."));
                                return false;
                            }
                            PotionEffectType type = PotionEffectType.getByName(parts[0].toUpperCase(Locale.ROOT));
                            if (type == null) {
                                p.sendMessage(CC.t("&cUnknown effect."));
                                return false;
                            }
                            int level = 1;
                            if (parts.length >= 2) {
                                try {
                                    level = Integer.parseInt(parts[1]);
                                } catch (NumberFormatException ex) {
                                    p.sendMessage(CC.t("&cInvalid level."));
                                    return false;
                                }
                            }
                            balloonManager.addEffect(balloonId, type, level);
                            p.sendMessage(CC.t("&aEffect added."));
                            return true;
                        },
                        () -> new BalloonEffectsMenu(getManager(), player, balloonManager, balloonId).open(),
                        () -> new BalloonEffectsMenu(getManager(), player, balloonManager, balloonId).open());
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.ANVIL)
                        .setName("&aAdd Effect")
                        .setLore("&7Click to add a new effect")
                        .toItemStack();
            }
        });

        map.put(23, new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                balloonManager.clearEffects(balloonId);
                player.sendMessage(CC.t("&cAll effects removed."));
                new BalloonEffectsMenu(getManager(), player, balloonManager, balloonId).open();
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.REDSTONE)
                        .setName("&cClear")
                        .setLore("&7Remove all effects")
                        .toItemStack();
            }
        });

        map.put(24, new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                new BalloonEditMenu(getManager(), player, balloonManager, balloonId).open();
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.ARROW)
                        .setName("&cBack")
                        .setLore("&7Return to balloon editor")
                        .toItemStack();
            }
        });

        return map;
    }
}

