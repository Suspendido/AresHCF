package me.keano.azurite.modules.staff.menu;

import me.keano.azurite.modules.framework.menu.MenuManager;
import me.keano.azurite.modules.framework.menu.button.Button;
import me.keano.azurite.modules.framework.menu.paginated.PaginatedMenu;
import me.keano.azurite.modules.staff.extra.StaffLogEntry;
import me.keano.azurite.utils.Formatter;
import me.keano.azurite.utils.ItemBuilder;
import me.keano.azurite.utils.ItemUtils;
import me.keano.azurite.utils.Utils;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 03/11/2025
 * Project: Ares
 */

public class StaffLogsMenu extends PaginatedMenu {

    private final String staffName;
    private final java.util.UUID staffUuid;

    public StaffLogsMenu(MenuManager manager, Player player, java.util.UUID staffUuid, String staffName) {
        super(
                manager,
                player,
                manager.getConfig().getString("STAFF_MODE.STAFF_LOGS_MENU.TITLE").replace("%staff%", staffName),
                manager.getConfig().getInt("STAFF_MODE.STAFF_LOGS_MENU.SIZE"),
                true
        );
        this.staffUuid = staffUuid;
        this.staffName = staffName;
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        Map<Integer, Button> buttons = new HashMap<>();
        List<StaffLogEntry> logs = getInstance().getStaffManager().getStaffLogs(staffUuid);

        if (logs.isEmpty()) {
            buttons.put(5, buildEmptyButton());
            return buttons;
        }

        int index = 1;
        for (StaffLogEntry entry : logs) {
            String time = Formatter.formatDate(new Date(entry.getCreatedAt()));
            String message = entry.getMessage();
            String typeName = Utils.capitalize(entry.getType().name().toLowerCase(Locale.ROOT).replace("_", " "));

            buttons.put(index, new Button() {
                @Override
                public void onClick(InventoryClickEvent e) {
                    e.setCancelled(true);
                }

                @Override
                public ItemStack getItemStack() {
                    String path = "STAFF_MODE.STAFF_LOGS_MENU.ENTRY.";
                    String materialName = getConfig().getString(path + "MATERIAL");
                    String nameTemplate = getConfig().getString(path + "NAME");
                    if (materialName == null || materialName.isEmpty()) {
                        materialName = "PAPER";
                    }
                    if (nameTemplate == null || nameTemplate.isEmpty()) {
                        nameTemplate = "&f%time%";
                    }
                    UnaryOperator<String> replacer = line -> line
                            .replace("%staff%", staffName)
                            .replace("%time%", time)
                            .replace("%message%", message)
                            .replace("%type%", typeName);

                    ItemBuilder builder = new ItemBuilder(ItemUtils.getMatItem(materialName))
                            .data(getManager(), getConfig().getInt(path + "DATA"))
                            .setName(replacer.apply(nameTemplate));

                    List<String> lore = getConfig().getStringList(path + "LORE");
                    for (String line : lore) {
                        builder.addLoreLine(replacer.apply(line));
                    }

                    return builder.toItemStack();
                }
            });
            index++;
        }

        return buttons;
    }

    private Button buildEmptyButton() {
        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
            }

            @Override
            public ItemStack getItemStack() {
                String path = "STAFF_MODE.STAFF_LOGS_MENU.EMPTY.";
                String materialName = getConfig().getString(path + "MATERIAL");
                String nameTemplate = getConfig().getString(path + "NAME");
                if (materialName == null || materialName.isEmpty()) {
                    materialName = "BARRIER";
                }
                if (nameTemplate == null || nameTemplate.isEmpty()) {
                    nameTemplate = "&cSin registros";
                }
                UnaryOperator<String> replacer = line -> line.replace("%staff%", staffName);

                ItemBuilder builder = new ItemBuilder(ItemUtils.getMatItem(materialName))
                        .data(getManager(), getConfig().getInt(path + "DATA"))
                        .setName(replacer.apply(nameTemplate));

                List<String> lore = getConfig().getStringList(path + "LORE");
                for (String line : lore) {
                    builder.addLoreLine(replacer.apply(line));
                }

                return builder.toItemStack();
            }
        };
    }
}
