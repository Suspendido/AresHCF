package me.keano.azurite.modules.commands.type;

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.framework.Config;
import me.keano.azurite.modules.framework.commands.Command;
import me.keano.azurite.modules.pvpclass.PvPClass;
import me.keano.azurite.modules.pvpclass.PvPClassManager;
import org.bukkit.command.CommandSender;

import java.util.*;
import java.util.stream.Collectors;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 12/10/2025
 * Project: Ares
 */

public class ClassCommand extends Command {

    private static final List<String> SUB_COMMANDS = Arrays.asList("enable", "disable");

    public ClassCommand(CommandManager manager) {
        super(manager, "class");
        this.permissible = "azurite.command.class";
    }

    @Override
    public List<String> aliases() {
        return Collections.emptyList();
    }

    @Override
    public List<String> usage() {
        return Collections.singletonList("&cUsage: /class <enable|disable> <class>");
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (permissible != null && !permissible.isEmpty() && !sender.hasPermission(permissible)) {
            sendMessage(sender, Config.INSUFFICIENT_PERM);
            return;
        }

        if (args.length < 2) {
            sendUsage(sender);
            return;
        }

        String action = args[0].toLowerCase(Locale.ENGLISH);
        if (!SUB_COMMANDS.contains(action)) {
            sendUsage(sender);
            return;
        }

        PvPClassManager classManager = getInstance().getClassManager();
        boolean enable = action.equals("enable");
        String target = args[1];

        if (target.equalsIgnoreCase("all")) {
            toggleAllClasses(classManager, enable, sender);
            return;
        }

        PvPClass targetClass = findClass(target, classManager);

        if (targetClass == null) {
            sendMessage(sender, getMessage("PVP_CLASSES.COMMAND.INVALID",
                    "&cThat class is not available."));
            return;
        }

        boolean currentlyEnabled = classManager.isClassGloballyEnabled(targetClass);

        if (enable && currentlyEnabled) {
            sendMessage(sender, getMessage("PVP_CLASSES.COMMAND.ALREADY_ENABLED",
                            "&c%class% class is already enabled.")
                    .replace("%class%", targetClass.getName()));
            return;
        }

        if (!enable && !currentlyEnabled) {
            sendMessage(sender, getMessage("PVP_CLASSES.COMMAND.ALREADY_DISABLED",
                            "&c%class% class is already disabled.")
                    .replace("%class%", targetClass.getName()));
            return;
        }

        classManager.setClassGloballyEnabled(targetClass, enable);

        sendMessage(sender, getMessage(
                        enable ? "PVP_CLASSES.COMMAND.ENABLED" : "PVP_CLASSES.COMMAND.DISABLED",
                        enable ? "<p>Class: &l%class% &7--> &aEnabled globally."
                                : "<p>Class: &l%class% &7--> &cDisabled globally.")
                .replace("%class%", targetClass.getName()));
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (permissible != null && !sender.hasPermission(permissible)) {
            return Collections.emptyList();
        }

        if (args.length == 1) {
            return SUB_COMMANDS.stream()
                    .filter(sub -> sub.regionMatches(true, 0, args[0], 0, args[0].length()))
                    .collect(Collectors.toList());
        }

        if (args.length == 2) {
            PvPClassManager classManager = getInstance().getClassManager();
            boolean enable = args[0].equalsIgnoreCase("enable");
            boolean disable = args[0].equalsIgnoreCase("disable");

            if (!enable && !disable) {
                return Collections.emptyList();
            }

            return classManager.getClasses().values().stream()
                    .filter(pvpClass -> enable ? !classManager.isClassGloballyEnabled(pvpClass)
                            : classManager.isClassGloballyEnabled(pvpClass))
                    .map(PvPClass::getName)
                    .filter(name -> name.regionMatches(true, 0, args[1], 0, args[1].length()))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .collect(Collectors.toList());
        }

        return Collections.emptyList();
    }

    private PvPClass findClass(String input, PvPClassManager manager) {
        return manager.getClasses().values().stream()
                .filter(pvpClass -> pvpClass.getName().equalsIgnoreCase(input))
                .findFirst()
                .orElse(null);
    }

    private String getMessage(String path, String def) {
        String message = getLanguageConfig().getString(path);
        return (message == null || message.isEmpty()) ? def : message;
    }

    private void toggleAllClasses(PvPClassManager classManager, boolean enable, CommandSender sender) {
        Collection<PvPClass> classes = classManager.getClasses().values();
        if (classes.isEmpty()) {
            sendMessage(sender, "&cThere are no classes configured.");
            return;
        }

        int changed = 0;
        for (PvPClass pvpClass : classes) {
            boolean currentlyEnabled = classManager.isClassGloballyEnabled(pvpClass);
            if (enable && currentlyEnabled) {
                continue;
            }
            if (!enable && !currentlyEnabled) {
                continue;
            }
            classManager.setClassGloballyEnabled(pvpClass, enable);
            changed++;
        }

        if (changed == 0) {
            sendMessage(sender, enable
                    ? "&cAll classes are already enabled."
                    : "&cAll classes are already disabled.");
            return;
        }

        sendMessage(sender, enable
                ? "&aEnabled all PvP classes globally."
                : "&cDisabled all PvP classes globally.");
    }
}
