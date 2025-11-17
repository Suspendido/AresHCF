package me.keano.azurite.modules.scheduler.command;

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.framework.Config;
import me.keano.azurite.modules.framework.commands.Command;
import me.keano.azurite.modules.scheduler.event.EventScheduleMenu;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;

public class EventScheduleCommand extends Command {

    public EventScheduleCommand(CommandManager manager) {
        super(manager, "events");
    }

    @Override
    public List<String> aliases() {
        return Arrays.asList("eventschedule", "event");
    }

    @Override
    public List<String> usage() {
        return Arrays.asList("&c/events", "&c/events reload");
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("azurite.events.reload")) {
                sendMessage(sender, Config.INSUFFICIENT_PERM);
                return;
            }

            getInstance().getEventScheduleManager().reload();
            sendMessage(sender, "&aReloaded events config.");
            return;
        }

        if (!(sender instanceof Player)) {
            sendMessage(sender, Config.PLAYER_ONLY);
            return;
        }

        Player player = (Player) sender;
        new EventScheduleMenu(getInstance().getMenuManager(), player, getInstance().getEventScheduleManager()).open();
    }
}

