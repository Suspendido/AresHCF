package me.keano.azurite.modules.teams.menus;

import lombok.Getter;
import me.keano.azurite.modules.framework.menu.Menu;
import me.keano.azurite.modules.framework.menu.MenuManager;
import me.keano.azurite.modules.framework.menu.button.Button;
import me.keano.azurite.modules.teams.claims.Claim;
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

public class TeamBaseWallMenu extends Menu {

    private final List<WallData> data;
    private final Claim claim;
    private final int baseBlocksPerTick;

    public TeamBaseWallMenu(MenuManager manager, Player player, Claim claim) {
        super(
                manager,
                player,
                manager.getTeamConfig().getString("BASE_CONFIG.BASE_WALL_MENU.TITLE"),
                manager.getTeamConfig().getInt("BASE_CONFIG.BASE_WALL_MENU.SIZE"),
                false
        );
        this.data = new ArrayList<>();
        this.claim = claim;
        this.baseBlocksPerTick = (manager.getTeamConfig().contains("BASE_CONFIG.BLOCKS_PER_TICK") ?
                manager.getTeamConfig().getInt("BASE_CONFIG.BLOCKS_PER_TICK") : 4);
        setFillEnabled(true);
        setFiller(new ItemBuilder(Material.STAINED_GLASS_PANE).data(getManager(), 7).setName(" ").toItemStack());
        this.load();
    }

    private void load() {
        for (String s : getTeamConfig().getStringList("BASE_CONFIG.BASE_WALL_MENU.BASE_WALLS")) {
            String[] split = s.split(",\\s*");
            if (split.length < 3) {
                continue;
            }

            Material material = ItemUtils.getMat(split[0]);
            if (material == null) {
                continue;
            }

            short dataValue = (short) Integer.parseInt(split[1]);
            String display = split[2];
            ItemStack menuStack = new ItemBuilder(material).data(getManager(), dataValue).setName(display).toItemStack();
            ItemStack actualStack = new ItemBuilder(material).data(getManager(), dataValue).toItemStack();
            List<String> extraLore = new ArrayList<>();
            for (int i = 3; i < split.length; i++) {
                extraLore.add(split[i]);
            }
            data.add(new WallData(menuStack, actualStack, extraLore));
        }
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        LinkedHashMap<Integer, Button> buttons = new LinkedHashMap<>();
        List<Integer> slots = computeSlots(data.size());

        for (int i = 0; i < data.size(); i++) {
            int slot = (i < slots.size() ? slots.get(i) : (i + 1));
            WallData option = data.get(i);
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

                    player.closeInventory();
                    new TeamBaseHeightMenu(getInstance().getMenuManager(), player, option.getActualItem(), claim).open();
                }

                @Override
                public ItemStack getItemStack() {
                    ItemBuilder builder = new ItemBuilder(option.getMenuItem().clone());
                    List<String> lore = new ArrayList<>();
                    if (!option.getExtraLore().isEmpty()) {
                        lore.addAll(option.getExtraLore());
                        lore.add(" ");
                    }

                    lore.add("&7Material: &f" + ItemUtils.getItemName(option.getActualItem()));
                    lore.add("&7Bloques por tick: &b" + baseBlocksPerTick);
                    lore.add(" ");
                    lore.add("&eClick Izquierdo &7para elegir altura");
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
                return new ItemBuilder(Material.BOOK_AND_QUILL)
                        .setName("&dSelecciona el estilo")
                        .setLore(Arrays.asList(
                                "&7Escoge el material para el borde externo.",
                                "&7Luego define la altura y finalmente el outline.",
                                " ",
                                "&7Click para ver un resumen en el chat"
                        ))
                        .toItemStack();
            }
        };
    }

    private void sendPreview(Player player, WallData option) {
        player.sendMessage(CC.t("&d[Base] &7Material de paredes: &f" + ItemUtils.getItemName(option.getActualItem())));
        player.sendMessage(CC.t("&d[Base] &7Recuerda escoger la altura en el siguiente paso."));
    }

    private void sendSummary(Player player) {
        player.sendMessage(CC.t("&d[Base] &7Secuencia de construccion:"));
        player.sendMessage(CC.t(" &8- &7Paso 1: &fSelecciona el material de las paredes."));
        player.sendMessage(CC.t(" &8- &7Paso 2: &fElige la altura deseada."));
        player.sendMessage(CC.t(" &8- &7Paso 3: &fEscoge el outline exterior."));
    }

    @Getter
    private static class WallData {

        private final ItemStack menuItem;
        private final ItemStack actualItem;
        private final List<String> extraLore;

        public WallData(ItemStack menuItem, ItemStack actualItem, List<String> extraLore) {
            this.menuItem = menuItem;
            this.actualItem = actualItem;
            this.extraLore = Collections.unmodifiableList(new ArrayList<>(extraLore));
        }
    }
}
