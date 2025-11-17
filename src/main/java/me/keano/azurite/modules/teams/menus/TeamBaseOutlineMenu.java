package me.keano.azurite.modules.teams.menus;

import lombok.Getter;
import me.keano.azurite.modules.framework.menu.Menu;
import me.keano.azurite.modules.framework.menu.MenuManager;
import me.keano.azurite.modules.framework.menu.button.Button;
import me.keano.azurite.modules.teams.claims.Claim;
import me.keano.azurite.modules.teams.task.BaseTask;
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

public class TeamBaseOutlineMenu extends Menu {

    private final List<OutlineData> data;
    private final Claim claim;
    private final ItemStack wallItem;
    private final int baseBlocksPerTick;

    public TeamBaseOutlineMenu(MenuManager manager, Player player, Claim claim, ItemStack wallItem) {
        super(
                manager,
                player,
                manager.getTeamConfig().getString("BASE_CONFIG.BASE_OUTLINE_MENU.TITLE"),
                manager.getTeamConfig().getInt("BASE_CONFIG.BASE_OUTLINE_MENU.SIZE"),
                false
        );
        this.data = new ArrayList<>();
        this.claim = claim;
        this.wallItem = wallItem;
        this.baseBlocksPerTick = (manager.getTeamConfig().contains("BASE_CONFIG.BLOCKS_PER_TICK") ?
                manager.getTeamConfig().getInt("BASE_CONFIG.BLOCKS_PER_TICK") : 4);
        setFillEnabled(true);
        setFiller(new ItemBuilder(Material.STAINED_GLASS_PANE).data(getManager(), 7).setName(" ").toItemStack());
        this.load();
    }

    private void load() {
        for (String s : getTeamConfig().getStringList("BASE_CONFIG.BASE_OUTLINE_MENU.BASE_OUTLINES")) {
            String[] split = s.split(",\\s*");
            if (split.length < 2) {
                continue;
            }

            Material material = ItemUtils.getMat(split[0]);
            if (material == null) {
                continue;
            }

            short dataValue = (short) Integer.parseInt(split[1]);
            String display = split.length > 2 ? split[2] : ItemUtils.getItemName(new ItemStack(material));

            ItemStack menuStack = new ItemBuilder(material).data(getManager(), dataValue).setName(display).toItemStack();
            ItemStack actualStack = new ItemBuilder(material).data(getManager(), dataValue).toItemStack();
            List<String> extraLore = new ArrayList<>();
            for (int i = 3; i < split.length; i++) {
                extraLore.add(split[i]);
            }
            data.add(new OutlineData(menuStack, actualStack, extraLore));
        }
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        LinkedHashMap<Integer, Button> buttons = new LinkedHashMap<>();
        List<Integer> slots = computeSlots(data.size());

        for (int i = 0; i < data.size(); i++) {
            int slot = (i < slots.size() ? slots.get(i) : (i + 1));
            OutlineData option = data.get(i);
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
                    if (user.getBaseTokens() <= 0) {
                        player.closeInventory();
                        player.sendMessage(getLanguageConfig().getString("TEAM_COMMAND.TEAM_BASE.NOT_ENOUGH_TOKENS"));
                        return;
                    }

                    player.closeInventory();
                    player.sendMessage(getLanguageConfig().getString("TEAM_COMMAND.TEAM_BASE.STARTED_PROCESS"));
                    user.setBaseTokens(user.getBaseTokens() - 1);
                    user.save();
                    PlayerTeam pt = getInstance().getTeamManager().getByPlayer(player.getUniqueId());
                    pt.getBaseTasks().add(new BaseTask(getManager(), player.getUniqueId(), claim, wallItem, option.getActualItem()));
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
                    lore.add("&7Material: &f" + ItemUtils.getItemName(option.getActualItem()));
                    lore.add("&7Tokens disponibles: &b" + user.getBaseTokens());
                    lore.add("&7Bloques por tick: &b" + baseBlocksPerTick);
                    lore.add(" ");
                    lore.add("&eClick Izquierdo &7para construir");
                    lore.add("&bClick Derecho &7para ver detalles");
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
                int height = claim.getMaximumY() - claim.getMinimumY();

                return new ItemBuilder(Material.BOOK_AND_QUILL)
                        .setName("&dInformacion de la base")
                        .setLore(Arrays.asList(
                                "&7Tokens disponibles: &b" + user.getBaseTokens(),
                                "&7Dimensiones: &f" + width + "x" + length,
                                "&7Altura actual: &f" + height,
                                "&7Bloques por tick: &f" + baseBlocksPerTick,
                                " ",
                                "&7Click para mostrar estos datos"
                        ))
                        .toItemStack();
            }
        };
    }

    private void sendPreview(Player player, OutlineData option) {
        User user = getInstance().getUserManager().getByUUID(player.getUniqueId());
        int width = claim.getMaximumX() - claim.getMinimumX() + 1;
        int length = claim.getMaximumZ() - claim.getMinimumZ() + 1;
        int height = claim.getMaximumY() - claim.getMinimumY();

        player.sendMessage(CC.t("&d[Base] &7Material seleccionado: &f" + ItemUtils.getItemName(option.getActualItem())));
        player.sendMessage(CC.t("&d[Base] &7Dimensiones del claim: &f" + width + "x" + length));
        player.sendMessage(CC.t("&d[Base] &7Altura actual: &f" + height));
        player.sendMessage(CC.t("&d[Base] &7Bloques procesados por tick: &f" + baseBlocksPerTick));
        player.sendMessage(CC.t("&d[Base] &7Tokens restantes: &f" + user.getBaseTokens()));
    }

    private void sendSummary(Player player) {
        int width = claim.getMaximumX() - claim.getMinimumX() + 1;
        int length = claim.getMaximumZ() - claim.getMinimumZ() + 1;
        int height = claim.getMaximumY() - claim.getMinimumY();

        player.sendMessage(CC.t("&d[Base] &7Resumen del claim:"));
        player.sendMessage(CC.t(" &8- &7Dimensiones: &f" + width + "x" + length));
        player.sendMessage(CC.t(" &8- &7Altura actual: &f" + height));
        player.sendMessage(CC.t(" &8- &7Bloques por tick: &f" + baseBlocksPerTick));
        player.sendMessage(CC.t(" &8- &7Token requerido: &f1"));
    }

    @Getter
    private static class OutlineData {

        private final ItemStack menuItem;
        private final ItemStack actualItem;
        private final List<String> extraLore;

        public OutlineData(ItemStack menuItem, ItemStack actualItem, List<String> extraLore) {
            this.menuItem = menuItem;
            this.actualItem = actualItem;
            this.extraLore = Collections.unmodifiableList(new ArrayList<>(extraLore));
        }
    }
}
