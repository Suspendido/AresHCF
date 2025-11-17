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

public class TeamBaseHeightMenu extends Menu {

    private final List<HeightData> data;
    private final ItemStack wallItem;
    private final Claim claim;

    public TeamBaseHeightMenu(MenuManager manager, Player player, ItemStack wallItem, Claim claim) {
        super(
                manager,
                player,
                manager.getTeamConfig().getString("BASE_CONFIG.BASE_HEIGHT_MENU.TITLE"),
                manager.getTeamConfig().getInt("BASE_CONFIG.BASE_HEIGHT_MENU.SIZE"),
                false
        );
        this.data = new ArrayList<>();
        this.wallItem = wallItem;
        this.claim = claim;
        setFillEnabled(true);
        setFiller(new ItemBuilder(Material.STAINED_GLASS_PANE).data(getManager(), 7).setName(" ").toItemStack());
        this.load();
    }

    private void load() {
        for (String s : getTeamConfig().getStringList("BASE_CONFIG.BASE_HEIGHT_MENU.BASE_HEIGHTS")) {
            String[] split = s.split(",\\s*");

            if (split.length < 5) {
                continue;
            }

            Material material = ItemUtils.getMat(split[0]);
            if (material == null) {
                continue;
            }

            short dataValue = (short) Integer.parseInt(split[1]);
            int amount = Integer.parseInt(split[2]);
            int height = Integer.parseInt(split[3]);
            String display = split[4];
            ItemStack menuStack = new ItemBuilder(material, amount).data(getManager(), dataValue).setName(display).toItemStack();
            List<String> extraLore = new ArrayList<>();
            for (int i = 5; i < split.length; i++) {
                extraLore.add(split[i]);
            }
            data.add(new HeightData(menuStack, height, extraLore));
        }
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        LinkedHashMap<Integer, Button> buttons = new LinkedHashMap<>();
        List<Integer> slots = computeSlots(data.size());

        for (int i = 0; i < data.size(); i++) {
            int slot = (i < slots.size() ? slots.get(i) : (i + 1));
            HeightData option = data.get(i);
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
                    claim.setY2(claim.getY2() + option.getHeight());
                    new TeamBaseOutlineMenu(getInstance().getMenuManager(), player, claim, wallItem).open();
                }

                @Override
                public ItemStack getItemStack() {
                    ItemBuilder builder = new ItemBuilder(option.getMenuItem().clone());
                    List<String> lore = new ArrayList<>();
                    if (!option.getExtraLore().isEmpty()) {
                        lore.addAll(option.getExtraLore());
                        lore.add(" ");
                    }

                    int currentHeight = claim.getMaximumY() - claim.getMinimumY();
                    lore.add("&7Altura extra: &f" + option.getHeight());
                    lore.add("&7Altura final estimada: &f" + (currentHeight + option.getHeight()));
                    lore.add(" ");
                    lore.add("&eClick Izquierdo &7para continuar");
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
                int baseHeight = claim.getMaximumY() - claim.getMinimumY();
                return new ItemBuilder(Material.BOOK)
                        .setName("&dDefine la altura")
                        .setLore(Arrays.asList(
                                "&7Altura base actual: &f" + baseHeight,
                                "&7Selecciona cuantos bloques deseas sumar.",
                                " ",
                                "&7Click para mostrar esta informacion"
                        ))
                        .toItemStack();
            }
        };
    }

    private void sendPreview(Player player, HeightData option) {
        int currentHeight = claim.getMaximumY() - claim.getMinimumY();
        player.sendMessage(CC.t("&d[Base] &7Altura adicional: &f" + option.getHeight()));
        player.sendMessage(CC.t("&d[Base] &7Altura final estimada: &f" + (currentHeight + option.getHeight())));
    }

    private void sendSummary(Player player) {
        int currentHeight = claim.getMaximumY() - claim.getMinimumY();
        player.sendMessage(CC.t("&d[Base] &7Altura base actual: &f" + currentHeight));
        player.sendMessage(CC.t("&d[Base] &7Selecciona el incremento para continuar."));
    }

    @Getter
    private static class HeightData {

        private final ItemStack menuItem;
        private final int height;
        private final List<String> extraLore;

        public HeightData(ItemStack menuItem, int height, List<String> extraLore) {
            this.menuItem = menuItem;
            this.height = height;
            this.extraLore = Collections.unmodifiableList(new ArrayList<>(extraLore));
        }
    }
}
