package me.keano.azurite.modules.ability.type;

import me.keano.azurite.modules.ability.Ability;
import me.keano.azurite.modules.ability.AbilityManager;
import me.keano.azurite.modules.ability.extra.AbilityUseType;
import me.keano.azurite.modules.framework.menu.Menu;
import me.keano.azurite.modules.framework.menu.MenuManager;
import me.keano.azurite.modules.framework.menu.button.Button;
import me.keano.azurite.utils.ItemBuilder;
import me.keano.azurite.utils.ItemUtils;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

import static org.bukkit.Bukkit.getLogger;

public class PocketBardAbility extends Ability {

    private ItemStack strengthItem;
    private ItemStack resistanceItem;
    private ItemStack speedItem;
    private ItemStack jumpItem;
    private ItemStack regenerationItem;

    private int menuSize;
    private int strengthSlot;
    private int resistanceSlot;
    private int speedSlot;
    private int jumpSlot;
    private int regenerationSlot;
    private String menuTitle;

    public PocketBardAbility(AbilityManager manager) {
        super(manager, AbilityUseType.INTERACT, "PocketBard");
        loadConfigurableSettings();
        loadItems();
    }

    private void loadConfigurableSettings() {
        String rawTitle = getAbilitiesConfig().getString("POCKETBARD.MENU.TITLE", "&dSelecciona tu habilidad");
        this.menuTitle = ChatColor.translateAlternateColorCodes('&', rawTitle);
        this.menuSize = getAbilitiesConfig().getInt("POCKETBARD.MENU.SIZE", 27);
        this.strengthSlot = getAbilitiesConfig().getInt("POCKETBARD.MENU.STRENGTH_SLOT", 10);
        this.resistanceSlot = getAbilitiesConfig().getInt("POCKETBARD.MENU.RESISTANCE_SLOT", 12);
        this.speedSlot = getAbilitiesConfig().getInt("POCKETBARD.MENU.SPEED_SLOT", 14);
        this.jumpSlot = getAbilitiesConfig().getInt("POCKETBARD.MENU.JUMP_SLOT", 16);
        this.regenerationSlot = getAbilitiesConfig().getInt("POCKETBARD.MENU.REGENERATION_SLOT", 19);
    }

    private void loadItems() {
        loadStrengthItem();
        loadResistanceItem();
        loadSpeedItem();
        loadJumpItem();
        loadRegenerationItem();
    }

    private void loadStrengthItem() {
        loadItem("TYPES.STRENGTH.", item -> this.strengthItem = item);
    }

    private void loadResistanceItem() {
        loadItem("TYPES.RESISTANCE.", item -> this.resistanceItem = item);
    }

    private void loadSpeedItem() {
        loadItem("TYPES.SPEED.", item -> this.speedItem = item);
    }

    private void loadJumpItem() {
        loadItem("TYPES.JUMP.", item -> this.jumpItem = item);
    }

    private void loadRegenerationItem() {
        loadItem("TYPES.REGENERATION.", item -> this.regenerationItem = item);
    }

    private void loadItem(String basePath, java.util.function.Consumer<ItemStack> setter) {
        if (!getAbilitiesConfig().contains(basePath + "MATERIAL")) {
            getLogger().warning("No se encontró " + basePath + "MATERIAL en abilities.yml. ¡El item no se cargará!");
            return;
        }

        String materialStr = getAbilitiesConfig().getString(basePath + "MATERIAL");
        String displayName = getAbilitiesConfig().getString(basePath + "DISPLAY_NAME");
        int data = getAbilitiesConfig().getInt(basePath + "DATA", 0);
        boolean addGlow = getAbilitiesConfig().getBoolean(basePath + "ADD_GLOW", false);

        ItemBuilder builder = new ItemBuilder(ItemUtils.getMat(materialStr));

        if (displayName != null) {
            builder.setName(displayName);
        }

        if (getAbilitiesConfig().contains(basePath + "LORE")) {
            builder.setLore(getAbilitiesConfig().getStringList(basePath + "LORE"));
        }

        builder.data(getManager(), data);
        ItemStack built = builder.toItemStack();

        if (addGlow) {
            setter.accept(getInstance().getVersionManager().getVersion().addGlow(built));
        } else {
            setter.accept(built);
        }
    }

    @Override
    public void onClick(Player player) {
        new BardSelectionMenu(
                getInstance().getMenuManager(),
                this,
                player,
                this.strengthItem,
                this.resistanceItem,
                this.speedItem,
                this.jumpItem,
                this.regenerationItem,
                this.menuTitle,
                this.menuSize,
                this.strengthSlot,
                this.resistanceSlot,
                this.speedSlot,
                this.jumpSlot,
                this.regenerationSlot
        ).open();
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {


    }

    public PocketBard getPocketBardInHand(Player player) {
        return null;
    }

    public static class PocketBard {
    }

    private static class BardSelectionMenu extends Menu {

        private final PocketBardAbility pocketBardAbility;
        private final ItemStack strengthItem;
        private final ItemStack resistanceItem;
        private final ItemStack speedItem;
        private final ItemStack jumpItem;
        private final ItemStack regenerationItem;
        private final int strengthSlot;
        private final int resistanceSlot;
        private final int speedSlot;
        private final int jumpSlot;
        private final int regenerationSlot;

        public BardSelectionMenu(MenuManager manager, PocketBardAbility pocketBardAbility, Player player,
                                 ItemStack strengthItem, ItemStack resistanceItem, ItemStack speedItem,
                                 ItemStack jumpItem, ItemStack regenerationItem,
                                 String title, int size,
                                 int strengthSlot, int resistanceSlot, int speedSlot, int jumpSlot, int regenerationSlot) {
            super(manager, player, title, size, false);
            this.pocketBardAbility = pocketBardAbility;
            this.strengthItem = strengthItem;
            this.resistanceItem = resistanceItem;
            this.speedItem = speedItem;
            this.jumpItem = jumpItem;
            this.regenerationItem = regenerationItem;
            this.strengthSlot = strengthSlot;
            this.resistanceSlot = resistanceSlot;
            this.speedSlot = speedSlot;
            this.jumpSlot = jumpSlot;
            this.regenerationSlot = regenerationSlot;
        }

        @Override
        public Map<Integer, Button> getButtons(Player player) {
            Map<Integer, Button> buttons = new HashMap<>();

            addItemButton(buttons, strengthSlot, strengthItem);
            addItemButton(buttons, resistanceSlot, resistanceItem);
            addItemButton(buttons, speedSlot, speedItem);
            addItemButton(buttons, jumpSlot, jumpItem);
            addItemButton(buttons, regenerationSlot, regenerationItem);

            return buttons;
        }

        private void addItemButton(Map<Integer, Button> buttons, int slot, ItemStack item) {
            if (item == null) return;

            buttons.put(slot, new Button() {
                @Override
                public void onClick(InventoryClickEvent e) {
                    if (!hasPocketBardItem(player)) {
                        player.closeInventory();
                        e.setCancelled(true);
                        return;
                    }

                    pocketBardAbility.getManager().takeItemInHand(player, 1);
                    ItemUtils.giveItem(player, item, player.getLocation());
                    e.setCancelled(true);
                }

                @Override
                public ItemStack getItemStack() {
                    return item;
                }
            });
        }

        private boolean hasPocketBardItem(Player player) {
            for (ItemStack item : player.getInventory().getContents()) {
                if (item != null && pocketBardAbility.isSimilar(item)) {
                    return true;
                }
            }
            return false;
        }
    }
}