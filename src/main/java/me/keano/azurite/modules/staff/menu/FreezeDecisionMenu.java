package me.keano.azurite.modules.staff.menu;

import me.keano.azurite.modules.framework.menu.Menu;
import me.keano.azurite.modules.framework.menu.MenuManager;
import me.keano.azurite.modules.framework.menu.button.Button;
import me.keano.azurite.modules.staff.StaffManager;
import me.keano.azurite.modules.staff.extra.FreezeDecision;
import me.keano.azurite.utils.ItemBuilder;
import me.keano.azurite.utils.ItemUtils;
import me.keano.azurite.utils.Tasks;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Menú mostrado al jugador congelado para que elija entre admitir o hacer SS.
 */
public class FreezeDecisionMenu extends Menu {

    public FreezeDecisionMenu(MenuManager manager, Player player) {
        super(
                manager,
                player,
                manager.getLanguageConfig().getString("FREEZE_COMMAND.MENU.TITLE"),
                9,
                false
        );

        this.fillEnabled = true;
        this.filler = createFiller();
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        Map<Integer, Button> buttons = new HashMap<>();
        StaffManager staffManager = getInstance().getStaffManager();

        buttons.put(4, new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                staffManager.setFreezeDecision(player.getUniqueId(), FreezeDecision.ADMITTED);
                staffManager.broadcastFreezeDecision(player, FreezeDecision.ADMITTED);

                String message = getLanguageConfig().getString("FREEZE_COMMAND.MENU.ADMIT_PLAYER");
                if (message != null && !message.isEmpty()) {
                    player.sendMessage(message);
                }

                player.closeInventory();
            }

            @Override
            public ItemStack getItemStack() {
                return createOption(
                        Material.WOOL,
                        getLanguageConfig().getInt("FREEZE_COMMAND.MENU.ADMIT.DATA"),
                        "FREEZE_COMMAND.MENU.ADMIT.NAME",
                        getLanguageConfig().getStringList("FREEZE_COMMAND.MENU.ADMIT.LORE")
                );
            }
        });

        buttons.put(6, new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                staffManager.setFreezeDecision(player.getUniqueId(), FreezeDecision.SCREENSHARE);
                staffManager.broadcastFreezeDecision(player, FreezeDecision.SCREENSHARE);

                String message = getLanguageConfig().getString("FREEZE_COMMAND.MENU.SCREENSHARE_PLAYER");
                if (message != null && !message.isEmpty()) {
                    player.sendMessage(message);
                }

                player.closeInventory();
            }

            @Override
            public ItemStack getItemStack() {
                return createOption(
                        Material.WOOL,
                        getLanguageConfig().getInt("FREEZE_COMMAND.MENU.SCREENSHARE.DATA"),
                        "FREEZE_COMMAND.MENU.SCREENSHARE.NAME",
                        getLanguageConfig().getStringList("FREEZE_COMMAND.MENU.SCREENSHARE.LORE")
                );
            }
        });

        return buttons;
    }

    @Override
    public void onClose() {
        StaffManager staffManager = getInstance().getStaffManager();

        if (!player.isOnline()) {
            return;
        }

        if (!staffManager.isFrozen(player)) {
            return;
        }

        if (!staffManager.isWaitingFreezeDecision(player)) {
            return;
        }

        Tasks.executeLater(getManager(), 2L, () -> {
            if (!player.isOnline()) {
                return;
            }

            if (!staffManager.isFrozen(player)) {
                return;
            }

            if (!staffManager.isWaitingFreezeDecision(player)) {
                return;
            }

            new FreezeDecisionMenu(getManager(), player).open();
        });
    }

    private ItemStack createFiller() {
        String materialName = getLanguageConfig().getString("FREEZE_COMMAND.MENU.FILLER.MATERIAL");
        if (materialName == null || materialName.isEmpty()) {
            materialName = "STAINED_GLASS_PANE";
        }
        int data = getLanguageConfig().getInt("FREEZE_COMMAND.MENU.FILLER.DATA");
        String name = getLanguageConfig().getString("FREEZE_COMMAND.MENU.FILLER.NAME");
        if (name == null || name.isEmpty()) {
            name = "&7 ";
        }

        Material material = ItemUtils.getMat(materialName);
        return new ItemBuilder(material)
                .data(getManager(), data)
                .setName(name)
                .toItemStack();
    }

    private ItemStack createOption(Material material, int data, String namePath, List<String> lore) {
        ItemBuilder builder = new ItemBuilder(material)
                .data(getManager(), data)
                .setName(getLanguageConfig().getString(namePath));

        if (lore != null && !lore.isEmpty()) {
            builder.setLore(lore.toArray(new String[0]));
        }

        return builder.toItemStack();
    }
}
