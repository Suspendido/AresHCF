package me.keano.azurite.modules.teams.menus;

import lombok.Getter;
import me.keano.azurite.modules.framework.menu.Menu;
import me.keano.azurite.modules.framework.menu.MenuManager;
import me.keano.azurite.modules.framework.menu.button.Button;
import me.keano.azurite.modules.teams.claims.Claim;
import me.keano.azurite.modules.teams.task.FalltrapTask;
import me.keano.azurite.modules.teams.type.PlayerTeam;
import me.keano.azurite.modules.users.User;
import me.keano.azurite.utils.CC;
import me.keano.azurite.utils.ItemBuilder;
import me.keano.azurite.utils.ItemUtils;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class TeamFalltrapMenu extends Menu {

    private final List<FalltrapData> data;
    private final Claim claim;
    private final int amountPerTick;

    public TeamFalltrapMenu(MenuManager manager, Player player, Claim claim) {
        super(
                manager,
                player,
                manager.getTeamConfig().getString("FALLTRAP_CONFIG.FALLTRAP_MENU.TITLE"),
                manager.getTeamConfig().getInt("FALLTRAP_CONFIG.FALLTRAP_MENU.SIZE"),
                false
        );
        this.data = new ArrayList<>();
        this.claim = claim;
        this.amountPerTick = Math.max(1, manager.getTeamConfig().getInt("FALLTRAP_CONFIG.AMOUNT_PER_TICK"));
        setFillEnabled(true);
        setFiller(new ItemBuilder(Material.STAINED_GLASS_PANE).data(getManager(), 15).setName(" ").toItemStack());
        this.load();
    }

    private void load() {
        for (String s : getTeamConfig().getStringList("FALLTRAP_CONFIG.FALLTRAP_MENU.FALLTRAP_WALLS")) {
            String[] split = s.split(",\\s*");
            if (split.length < 3) {
                continue;
            }

            Material material = ItemUtils.getMat(split[0]);
            ItemStack menuStack;
            ItemStack actualStack = null;

            if (material == null) {
                // NONE option
                menuStack = new ItemBuilder(Material.IRON_BARDING).setName(split[2]).toItemStack();
            } else {
                short dataValue = (short) Integer.parseInt(split[1]);
                menuStack = new ItemBuilder(material).data(getManager(), dataValue).setName(split[2]).toItemStack();
                actualStack = new ItemBuilder(material).data(getManager(), dataValue).toItemStack();
            }

            List<String> extraLore = new ArrayList<>();
            for (int i = 3; i < split.length; i++) {
                extraLore.add(split[i]);
            }
            data.add(new FalltrapData(menuStack, actualStack, extraLore));
        }
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        LinkedHashMap<Integer, Button> buttons = new LinkedHashMap<>();
        List<Integer> slots = computeSlots(data.size());

        for (int i = 0; i < data.size(); i++) {
            int slot = (i < slots.size() ? slots.get(i) : (i + 1));
            FalltrapData option = data.get(i);
            buttons.put(slot, new Button() {
                @Override
                public void onClick(InventoryClickEvent e) {
                    e.setCancelled(true);
                    if (e.isRightClick()) {
                        sendPreview(player, option);
                        player.playSound(player.getLocation(), Sound.CLICK, 1.0F, 1.2F);
                        return;
                    }

                    if (!e.isLeftClick()) {
                        return;
                    }

                    User user = getInstance().getUserManager().getByUUID(player.getUniqueId());
                    if (user.getFalltrapTokens() <= 0) {
                        player.closeInventory();
                        player.sendMessage(getLanguageConfig().getString("TEAM_COMMAND.TEAM_FALLTRAP.NOT_ENOUGH_TOKENS"));
                        return;
                    }

                    player.sendMessage(getLanguageConfig().getString("TEAM_COMMAND.TEAM_FALLTRAP.STARTED_PROCESS"));
                    player.closeInventory();
                    user.setFalltrapTokens(user.getFalltrapTokens() - 1);
                    user.save();
                    PlayerTeam pt = getInstance().getTeamManager().getByPlayer(player.getUniqueId());
                    pt.getFalltrapTasks().add(new FalltrapTask(getManager(), player.getUniqueId(), claim, option.getActualItem()));
                    pt.save();
                }

                @Override
                public ItemStack getItemStack() {
                    User user = getInstance().getUserManager().getByUUID(player.getUniqueId());
                    ItemBuilder builder = new ItemBuilder(option.getMenuItem().clone());
                    List<String> lore = new ArrayList<>();
                    if (!option.getExtraLore().isEmpty()) {
                        lore.addAll(option.getExtraLore());
                        lore.add(" ");
                    }
                    String materialName = option.getActualItem() == null ? "&fSin paredes" : ItemUtils.getItemName(option.getActualItem());
                    lore.add("&7Material: &f" + materialName);
                    lore.add("&7Tokens disponibles: &b" + user.getFalltrapTokens());
                    lore.add("&7Bloques por tick: &b" + amountPerTick);
                    lore.add(" ");
                    lore.add("&eClick Izquierdo &7para construir");
                    lore.add("&bClick Derecho &7para vista previa");
                    builder.setLore(lore);
                    return builder.toItemStack();
                }
            });
        }

        placeInfoButton(buttons, player);
        return buttons;
    }

    private List<Integer> computeSlots(int count) {
        List<Integer> slots = new ArrayList<>();
        if (count <= 0) {
            return slots;
        }

        int size = getSize();
        if (count >= size) {
            for (int i = 1; i <= size; i++) {
                slots.add(i);
            }
            return slots;
        }

        double spacing = (double) size / (count + 1);
        for (int i = 1; i <= count; i++) {
            int slot = (int) Math.round(spacing * i);
            slot = Math.min(Math.max(slot, 1), size);
            while (slots.contains(slot)) {
                slot++;
                if (slot > size) {
                    slot = size;
                    break;
                }
            }
            slots.add(slot);
        }
        return slots;
    }

    private void placeInfoButton(Map<Integer, Button> buttons, Player player) {
        Button info = createInfoButton(player);
        for (int slot = getSize(); slot >= 1; slot--) {
            if (!buttons.containsKey(slot)) {
                buttons.put(slot, info);
                return;
            }
        }
        buttons.put(getSize(), info);
    }

    private Button createInfoButton(Player player) {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                sendSummary(player);
            }

            @Override
            public ItemStack getItemStack() {
                User user = getInstance().getUserManager().getByUUID(player.getUniqueId());
                int width = claim.getMaximumX() - claim.getMinimumX() + 1;
                int length = claim.getMaximumZ() - claim.getMinimumZ() + 1;
                return new ItemBuilder(Material.BOOK_AND_QUILL)
                        .setName("&dDetalles de la falltrap")
                        .setLore(Arrays.asList(
                                "&7Tokens disponibles: &b" + user.getFalltrapTokens(),
                                "&7Area de trabajo: &f" + width + "x" + length,
                                "&7Bloques por tick: &f" + amountPerTick,
                                " ",
                                "&7Click para mostrar resumen"
                        ))
                        .toItemStack();
            }
        };
    }

    private void sendPreview(Player player, FalltrapData option) {
        User user = getInstance().getUserManager().getByUUID(player.getUniqueId());
        int width = claim.getMaximumX() - claim.getMinimumX() + 1;
        int length = claim.getMaximumZ() - claim.getMinimumZ() + 1;
        String materialName = option.getActualItem() == null ? "&fSin paredes" : ItemUtils.getItemName(option.getActualItem());

        player.sendMessage(CC.t("&d[Falltrap] &7Material seleccionado: &f" + materialName));
        player.sendMessage(CC.t("&d[Falltrap] &7Area del claim: &f" + width + "x" + length));
        player.sendMessage(CC.t("&d[Falltrap] &7Bloques procesados por tick: &f" + amountPerTick));
        player.sendMessage(CC.t("&d[Falltrap] &7Tokens restantes: &f" + user.getFalltrapTokens()));
    }

    private void sendSummary(Player player) {
        player.sendMessage(CC.t("&d[Falltrap] &7Recuerda delimitar correctamente la zona."));
        player.sendMessage(CC.t("&d[Falltrap] &7El proceso usa 1 token por ejecucion."));
    }

    @Getter
    private static class FalltrapData {

        private final ItemStack menuItem;
        private final ItemStack actualItem;
        private final List<String> extraLore;

        public FalltrapData(ItemStack menuItem, ItemStack actualItem, List<String> extraLore) {
            this.menuItem = menuItem;
            this.actualItem = actualItem;
            this.extraLore = Collections.unmodifiableList(new ArrayList<>(extraLore));
        }
    }
}
