package me.keano.azurite.modules.vouchers;

import lombok.Getter;
import lombok.Setter;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 11/8/2025
 * Project: Ares
 */

@Getter
public class Voucher {

    private final String id;
    @Setter
    private ItemStack template;
    private final List<String> commands;

    public Voucher(String id, ItemStack template, List<String> commands) {
        this.id = id;
        this.template = template;
        this.commands = new ArrayList<>(commands == null ? Collections.emptyList() : commands);
    }

    public List<String> getCommands() {
        return Collections.unmodifiableList(commands);
    }

    public void addCommand(String command) {
        commands.add(command);
    }

    public boolean removeCommand(int index) {
        if (index < 0 || index >= commands.size()) {
            return false;
        }
        commands.remove(index);
        return true;
    }
}
