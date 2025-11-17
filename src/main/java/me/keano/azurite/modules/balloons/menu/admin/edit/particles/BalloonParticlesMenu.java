package me.keano.azurite.modules.balloons.menu.admin.edit.particles;

import me.keano.azurite.modules.balloons.Balloon;
import me.keano.azurite.modules.balloons.BalloonManager;
import me.keano.azurite.modules.balloons.menu.admin.edit.BalloonEditMenu;
import me.keano.azurite.modules.framework.menu.Menu;
import me.keano.azurite.modules.framework.menu.MenuManager;
import me.keano.azurite.modules.framework.menu.button.Button;
import me.keano.azurite.utils.CC;
import me.keano.azurite.utils.ItemBuilder;
import me.keano.azurite.utils.ItemUtils;
import net.minecraft.server.v1_8_R3.EnumParticle;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class BalloonParticlesMenu extends Menu {

    private static final EnumParticle[] ALLOWED = {
            EnumParticle.REDSTONE,
            EnumParticle.CLOUD,
            EnumParticle.FIREWORKS_SPARK,
            EnumParticle.FLAME,
            EnumParticle.HEART,
            EnumParticle.SPELL_WITCH,
            EnumParticle.VILLAGER_HAPPY,
            EnumParticle.CRIT
    };

    private final BalloonManager balloonManager;
    private final String balloonId;

    public BalloonParticlesMenu(MenuManager manager, Player player, BalloonManager balloonManager, String balloonId) {
        super(manager, player, CC.t("&dBalloon Particles"), 27, false);
        this.balloonManager = balloonManager;
        this.balloonId = balloonId;
        setAllowInteract(false);
        setFillEnabled(true);
        ItemStack filler;
        try {
            filler = new ItemBuilder(ItemUtils.getMat("STAINED_GLASS_PANE")).setName("&7").toItemStack();
            balloonManager.setData(filler, 4);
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

        map.put(11, toggleButton(player, balloon));
        map.put(12, typeButton(player, balloon));
        map.put(13, colorButton(player, balloon));
        map.put(14, sizeButton(player, balloon));
        map.put(22, backButton(player));

        return map;
    }

    private Button toggleButton(Player player, Balloon balloon) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                boolean enabled = !balloon.getParticles().isEnabled();
                balloonManager.setParticleEnabled(balloonId, enabled);
                player.sendMessage(CC.t(enabled ? "&aParticles enabled." : "&cParticles disabled."));
                new BalloonParticlesMenu(getManager(), player, balloonManager, balloonId).open();
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.LEVER)
                        .setName("&eState")
                        .setLore("&7Current: " + (balloon.getParticles().isEnabled() ? "&aEnabled" : "&cDisabled"))
                        .toItemStack();
            }
        };
    }

    private Button typeButton(Player player, Balloon balloon) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                EnumParticle current = balloon.getParticles().getType();
                EnumParticle next = nextParticle(current);
                balloonManager.setParticleType(balloonId, next);
                player.sendMessage(CC.t("&aType updated to &f" + next.name()));
                new BalloonParticlesMenu(getManager(), player, balloonManager, balloonId).open();
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.FIREWORK)
                        .setName("&eParticle type")
                        .setLore("&7Current: &f" + balloon.getParticles().getType().name(), "&7Click to cycle")
                        .toItemStack();
            }
        };
    }

    private Button colorButton(Player player, Balloon balloon) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                balloonManager.requestInput(player,
                        "RGB color separated by commas (e.g. 255,0,0)",
                        (p, text) -> {
                            String[] parts = text.split(",");
                            if (parts.length != 3) {
                                p.sendMessage(CC.t("&cUse the R,G,B format."));
                                return false;
                            }
                            try {
                                int r = Integer.parseInt(parts[0].trim());
                                int g = Integer.parseInt(parts[1].trim());
                                int b = Integer.parseInt(parts[2].trim());
                                balloonManager.setParticleColorRaw(balloonId, r, g, b);
                                p.sendMessage(CC.t("&aColor updated."));
                                return true;
                            } catch (NumberFormatException ex) {
                                p.sendMessage(CC.t("&cValues must be numbers."));
                                return false;
                            }
                        },
                        () -> new BalloonParticlesMenu(getManager(), player, balloonManager, balloonId).open(),
                        () -> new BalloonParticlesMenu(getManager(), player, balloonManager, balloonId).open());
            }

            @Override
            public ItemStack getItemStack() {
                int r = Math.max(0, Math.min(255, (int) Math.round(balloon.getParticles().getRed() * 255.0F)));
                int g = Math.max(0, Math.min(255, (int) Math.round(balloon.getParticles().getGreen() * 255.0F)));
                int b = Math.max(0, Math.min(255, (int) Math.round(balloon.getParticles().getBlue() * 255.0F)));
                return new ItemBuilder(Material.INK_SACK)
                        .setName("&eColor")
                        .setLore("&7Current: &f" + r + "," + g + "," + b, "&7Click to edit")
                        .toItemStack();
            }
        };
    }

    private Button sizeButton(Player player, Balloon balloon) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                balloonManager.requestInput(player,
                        "Size (decimal value, e.g. 1.0)",
                        (p, text) -> {
                            try {
                                double size = Double.parseDouble(text.trim());
                                balloonManager.setParticleSize(balloonId, size);
                                p.sendMessage(CC.t("&aSize updated."));
                                return true;
                            } catch (NumberFormatException ex) {
                                p.sendMessage(CC.t("&cInvalid value."));
                                return false;
                            }
                        },
                        () -> new BalloonParticlesMenu(getManager(), player, balloonManager, balloonId).open(),
                        () -> new BalloonParticlesMenu(getManager(), player, balloonManager, balloonId).open());
            }

            @Override
            public ItemStack getItemStack() {
                return new ItemBuilder(Material.SLIME_BALL)
                        .setName("&eSize")
                        .setLore("&7Current: &f" + String.format(Locale.ROOT, "%.2f", balloon.getParticles().getSize()), "&7Click to edit")
                        .toItemStack();
            }
        };
    }

    private Button backButton(Player player) {
        return new Button() {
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
        };
    }

    private EnumParticle nextParticle(EnumParticle current) {
        int index = Arrays.asList(ALLOWED).indexOf(current);
        if (index == -1) return ALLOWED[0];
        return ALLOWED[(index + 1) % ALLOWED.length];
    }
}
