package me.keano.azurite.modules.scheduler.command;

import me.keano.azurite.modules.commands.CommandManager;
import me.keano.azurite.modules.events.koth.Koth;
import me.keano.azurite.modules.framework.commands.Command;
import me.keano.azurite.modules.scheduler.extra.ScheduleDay;
import me.keano.azurite.utils.Formatter;
import org.bukkit.command.CommandSender;
import org.bukkit.util.StringUtil;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 26/9/2025
 * Project: Ares
 */

public class ScheduleAdminCommand extends Command {

    private static final List<String> ACTIONS = Arrays.asList("list", "add", "remove", "edit");
    private static final Pattern TIME_PATTERN = Pattern.compile("^(\\d{1,2}):(\\d{2})$");
    private static final Pattern MINUTE_PATTERN = Pattern.compile("^\\d{1,2}$");

    public ScheduleAdminCommand(CommandManager manager) {
        super(manager, "scheduleadmin");
        setPermissible("azurite.scheduleadmin");
    }

    @Override
    public List<String> aliases() {
        return Arrays.asList("schedulectl", "sadmin", "schedulemanager");
    }

    @Override
    public List<String> usage() {
        return Arrays.asList(
                "&c/scheduleadmin reload",
                "&c/scheduleadmin interval <time/off>",
                "&c/scheduleadmin <type> list",
                "&c/scheduleadmin <type> add <...>",
                "&c/scheduleadmin <type> edit <index> <...>",
                "&c/scheduleadmin <type> remove <index|all>",
                "&7Use '|' to separate fields and ';' between commands."
        );
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length == 0) { sendUsage(sender); return; }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload":
                reloadAll(sender); return;
            case "interval":
                handleInterval(sender, args); return;
        }

        if (args.length < 2) { sendUsage(sender); return; }

        ScheduleType type = ScheduleType.from(args[0]);
        if (type == null) {
            sendMessage(sender, "&cUnknown schedule type. Options: " + ScheduleType.names());
            return;
        }

        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "list": handleList(sender, type); break;
            case "add": handleAdd(sender, type, args); break;
            case "remove": handleRemove(sender, type, args); break;
            case "edit": handleEdit(sender, type, args); break;
            default: sendUsage(sender);
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            List<String> opts = new ArrayList<>(ScheduleType.completionValues());
            opts.addAll(Arrays.asList("reload", "interval"));
            return partial(opts, args[0]);
        }
        if (args.length == 2) {
            if (args[0].equalsIgnoreCase("interval"))
                return partial(Arrays.asList("off", "disable", "0"), args[1]);
            ScheduleType type = ScheduleType.from(args[0]);
            return type == null ? Collections.emptyList() : partial(ACTIONS, args[1]);
        }
        if (args.length == 3) {
            ScheduleType type = ScheduleType.from(args[0]);
            if (type == null) return Collections.emptyList();
            if (args[1].equalsIgnoreCase("add") && type == ScheduleType.KOTH) {
                return partial(Collections.singletonList("all"), args[2]);
            }
            if (args[1].equalsIgnoreCase("remove") || args[1].equalsIgnoreCase("edit")) {
                List<String> indices = new ArrayList<>();
                if (args[1].equals("remove")) indices.add("all");
                for (int i = 1; i <= getEntries(type).size(); i++) indices.add(String.valueOf(i));
                return partial(indices, args[2]);
            }
        }
        return Collections.emptyList();
    }

    /* ---------------- Core Handlers ---------------- */

    private void reloadAll(CommandSender sender) {
        getSchedulesConfig().reload();
        getSchedulesConfig().reloadCache();
        getInstance().getScheduleManager().reload();
        sendMessage(sender, "&aSchedules config reloaded.");
    }

    private void handleList(CommandSender sender, ScheduleType type) {
        List<String> entries = getEntries(type);
        if (entries.isEmpty()) {
            sendMessage(sender, "&cNo " + type.getDisplayName().toLowerCase() + " schedules.");
            return;
        }
        sendMessage(sender, "&7&m------------------------------");
        sendMessage(sender, "&f" + type.getDisplayName() + " schedules &7(" + entries.size() + ")");
        for (int i = 0; i < entries.size(); i++)
            sendMessage(sender, type.formatForDisplay(entries.get(i), i));
        sendMessage(sender, "&7&m------------------------------");
    }

    private void handleAdd(CommandSender sender, ScheduleType type, String[] args) {
        if (type == ScheduleType.KOTH && args.length >= 3 && args[2].equalsIgnoreCase("all")) {
            handleAddAllKoths(sender, type);
            return;
        }

        if (args.length < 3) { sendMessage(sender, "&cUsage: /scheduleadmin " + type.getPrimaryName() + " add " + type.getSyntax()); return; }
        try {
            String entry = type.createEntry(joinArgs(args, 2));
            List<String> entries = getEntries(type);
            entries.add(entry); saveEntries(type, entries);
            sendMessage(sender, "&aAdded " + type.getDisplayName().toLowerCase() + " schedule (#" + entries.size() + ").");
        } catch (IllegalArgumentException ex) { sendMessage(sender, "&c" + ex.getMessage()); }
    }

    private void handleAddAllKoths(CommandSender sender, ScheduleType type) {
        Collection<Koth> koths = getInstance().getKothManager().getKoths().values();

        if (koths.isEmpty()) {
            sendMessage(sender, "&cNo KOTH events found to import.");
            return;
        }

        List<String> entries = getEntries(type);
        Set<String> existingDisplays = entries.stream()
                .map(entry -> entry.split(", ", 2)[0].trim())
                .collect(Collectors.toCollection(HashSet::new));

        int intervalMinutes = Math.max(1, resolveIntervalMinutesRaw());
        int startMinutes = Math.max(0, parseStartMinutes(resolveWindowStartRaw()));
        int offset = entries.size();
        int added = 0;

        for (Koth koth : koths) {
            String display = formatKothDisplay(koth);

            if (display.isEmpty() || existingDisplays.contains(display)) {
                continue;
            }

            String command = "koth start " + koth.getName();
            int minutesFromStart = startMinutes + (offset + added) * intervalMinutes;
            int hour = Math.floorMod(minutesFromStart / 60, 24);
            int minute = Math.floorMod(minutesFromStart % 60, 60);
            String time = String.format("%02d:%02d", hour, minute);

            try {
                String entry = type.createEntry(String.join(" | ", display, time, "DAILY", command));
                entries.add(entry);
                existingDisplays.add(display);
                added++;
            } catch (IllegalArgumentException ignored) {
                // Skip malformed entries; validation handled by createEntry
            }
        }

        if (added <= 0) {
            sendMessage(sender, "&eAll existing KOTH events are already scheduled.");
            return;
        }

        saveEntries(type, entries);
        sendMessage(sender, "&aImported &f" + added + " &aKOTH schedule" + (added == 1 ? "" : "s") + ".");
    }

    private void handleRemove(CommandSender sender, ScheduleType type, String[] args) {
        if (args.length < 3) { sendMessage(sender, "&cUsage: /scheduleadmin " + type.getPrimaryName() + " remove <index|all>"); return; }
        List<String> entries = getEntries(type);

        if (args[2].equalsIgnoreCase("all")) {
            if (entries.isEmpty()) { sendMessage(sender, "&cNothing to remove."); return; }
            entries.clear(); saveEntries(type, entries);
            sendMessage(sender, "&aCleared all " + type.getDisplayName().toLowerCase() + " schedules."); return;
        }

        int index = parseIndex(args[2]);
        if (index < 1 || index > entries.size()) { sendMessage(sender, "&cInvalid index."); return; }
        String removed = entries.remove(index - 1);
        saveEntries(type, entries);
        sendMessage(sender, "&aRemoved #" + index + " (&f" + removed + "&a).");
    }

    private void handleEdit(CommandSender sender, ScheduleType type, String[] args) {
        if (args.length < 4) { sendMessage(sender, "&cUsage: /scheduleadmin " + type.getPrimaryName() + " edit <index> <...>"); return; }
        int index = parseIndex(args[2]); List<String> entries = getEntries(type);
        if (index < 1 || index > entries.size()) { sendMessage(sender, "&cInvalid index."); return; }
        try {
            String entry = type.createEntry(joinArgs(args, 3));
            entries.set(index - 1, entry); saveEntries(type, entries);
            sendMessage(sender, "&aUpdated entry #" + index + ".");
        } catch (IllegalArgumentException ex) { sendMessage(sender, "&c" + ex.getMessage()); }
    }

    private void handleInterval(CommandSender sender, String[] args) {
        if (args.length == 1) {
            int current = resolveIntervalMinutesRaw();
            sendMessage(sender, current <= 0 ? "&eCurrent KOTH interval: &cdisabled"
                    : "&eCurrent KOTH interval: &f" + current + " minute" + (current == 1 ? "" : "s"));
            return;
        }

        String raw = joinArgs(args, 1).trim();
        if (raw.isEmpty()) { sendMessage(sender, "&cUsage: /scheduleadmin interval <time/off>"); return; }
        if (raw.equalsIgnoreCase("off") || raw.equalsIgnoreCase("disable") || raw.equals("0")) {
            saveInterval(0); sendMessage(sender, "&aDisabled automatic KOTH interval."); return;
        }

        Long parsed = Optional.ofNullable(Formatter.parse(raw.replace(" ", "")))
                .orElseGet(() -> Optional.ofNullable(Formatter.parseInt(raw)).map(TimeUnit.MINUTES::toMillis).orElse(null));

        if (parsed == null || parsed <= 0) { sendMessage(sender, "&cInvalid time. Example: 45m, 2h, 90."); return; }

        int minutes = (int) Math.max(1, Math.min(TimeUnit.MILLISECONDS.toMinutes(parsed), Integer.MAX_VALUE));
        saveInterval(minutes); sendMessage(sender, "&aSet KOTH interval to &f" + minutes + " minute" + (minutes == 1 ? "" : "s") + "&a.");
    }

    /* ---------------- Util ---------------- */

    private List<String> getEntries(ScheduleType type) {
        List<?> raw = getSchedulesConfig().getList(type.getPath());
        if (raw == null) return new ArrayList<>();
        return raw.stream().map(String::valueOf).collect(Collectors.toList());
    }

    private void saveEntries(ScheduleType type, List<String> entries) {
        getSchedulesConfig().set(type.getPath(), entries);
        getSchedulesConfig().save(); getSchedulesConfig().reload(); getSchedulesConfig().reloadCache();
        getInstance().getScheduleManager().reload();
    }

    private void saveInterval(int minutes) {
        getSchedulesConfig().set("SCHEDULE_CONFIG.KOTH_ROTATION.INTERVAL_MINUTES", minutes);
        getSchedulesConfig().save(); getSchedulesConfig().reload(); getSchedulesConfig().reloadCache();
        getInstance().getScheduleManager().reload();
    }

    private int resolveIntervalMinutesRaw() {
        return getSchedulesConfig().getInt("SCHEDULE_CONFIG.KOTH_ROTATION.INTERVAL_MINUTES", 30);
    }

    private String resolveWindowStartRaw() {
        return getSchedulesConfig().getString("SCHEDULE_CONFIG.KOTH_ROTATION.WINDOW.START", "9:00");
    }

    private int parseStartMinutes(String value) {
        if (value == null) {
            return 0;
        }

        var matcher = TIME_PATTERN.matcher(value.trim());
        if (!matcher.matches()) {
            return 0;
        }

        int hour = Integer.parseInt(matcher.group(1));
        int minute = Integer.parseInt(matcher.group(2));
        hour = Math.max(0, Math.min(23, hour));
        minute = Math.max(0, Math.min(59, minute));
        return hour * 60 + minute;
    }

    private String formatKothDisplay(Koth koth) {
        if (koth == null || koth.getName() == null) {
            return "";
        }

        String color = Optional.ofNullable(koth.getColor()).orElse("");
        return color + koth.getName();
    }

    private int parseIndex(String arg) { try { return Integer.parseInt(arg); } catch (Exception e) { return -1; } }

    private String joinArgs(String[] args, int start) {
        return String.join(" ", Arrays.copyOfRange(args, start, args.length));
    }

    private List<String> partial(Collection<String> options, String token) {
        List<String> out = new ArrayList<>(); StringUtil.copyPartialMatches(token, options, out);
        out.sort(String.CASE_INSENSITIVE_ORDER); return out;
    }

    /* ---------------- Enum ---------------- */

    private enum ScheduleType {
        HOURLY("SCHEDULES.HOURLY",3,"Hourly","<display | minute | commands>","hourly"),
        DAILY("SCHEDULES.DAILY",3,"Daily","<display | HH:mm | commands>","daily"),
        NORMAL("SCHEDULES.NORMAL",4,"Normal","<display | HH:mm | day | commands>","normal"),
        KOTH("KOTH_SCHEDULES",4,"KOTH","<display | HH:mm | day/DAILY/number | koth-name>","koth");

        private final String path; private final int parts; private final String display, syntax, primary;

        ScheduleType(String path,int parts,String display,String syntax,String primary){
            this.path=path;this.parts=parts;this.display=display;this.syntax=syntax;this.primary=primary;
        }

        String getPath(){return path;} String getDisplayName(){return display;}
        String getSyntax(){return syntax;} String getPrimaryName(){return primary;}

        static ScheduleType from(String input){
            if (input==null) return null;
            switch(input.trim().toUpperCase()){
                case "H": case "HOURLY": return HOURLY;
                case "D": case "DAILY": return DAILY;
                case "N": case "NORMAL": case "WEEKLY": return NORMAL;
                case "K": case "KOTH": return KOTH;
                default: return null;
            }
        }

        static String names(){return "HOURLY, DAILY, NORMAL, KOTH";}
        static List<String> completionValues(){return Arrays.asList("hourly","daily","normal","koth");}

        String createEntry(String raw){
            String[] partsArr = raw.split("\\|",-1);
            if (partsArr.length != parts) throw new IllegalArgumentException("Expected "+parts+" parts separated by '|'.");
            for (int i=0;i<partsArr.length;i++) partsArr[i]=partsArr[i].trim();
            switch(this){
                case HOURLY: return partsArr[0]+", "+validateMinute(partsArr[1])+", "+normalizeCmd(partsArr[2]);
                case DAILY: return partsArr[0]+", "+validateTime(partsArr[1])+", "+normalizeCmd(partsArr[2]);
                case NORMAL: return partsArr[0]+", "+validateTime(partsArr[1])+", "+validateDay(partsArr[2])+", "+normalizeCmd(partsArr[3]);
                case KOTH: return partsArr[0]+", "+validateTime(partsArr[1])+", "+validateKothDay(partsArr[2])+", "+normalizeCmd(partsArr[3]);
            }
            throw new IllegalArgumentException("Unsupported type");
        }

        String formatForDisplay(String entry,int idx){
            String prefix="&7#"+(idx+1)+" &f";
            String[] p=entry.split(", ",parts); for(int i=0;i<p.length;i++) p[i]=p[i].trim();
            switch(this){
                case HOURLY: return prefix+p[0]+" &7minute &f"+p[1]+formatCmds(p[2]);
                case DAILY: return prefix+p[0]+" &7at &f"+p[1]+formatCmds(p[2]);
                case NORMAL: return prefix+p[0]+" &7on &f"+p[2]+" &7at &f"+p[1]+formatCmds(p[3]);
                case KOTH: return prefix+p[0]+" &7("+p[2]+" "+p[1]+")"+formatCmds(p[3]);
            }
            return prefix+entry;
        }

        /* ---- validators ---- */
        private static String validateMinute(String v){
            if(!MINUTE_PATTERN.matcher(v).matches()) throw new IllegalArgumentException("Minute 0-59.");
            int m=Integer.parseInt(v); if(m<0||m>59) throw new IllegalArgumentException("Minute 0-59.");
            return String.format("%02d",m);
        }
        private static String validateTime(String v){
            var m=TIME_PATTERN.matcher(v); if(!m.matches()) throw new IllegalArgumentException("Time HH:mm.");
            int h=Integer.parseInt(m.group(1)),min=Integer.parseInt(m.group(2));
            if(h<0||h>23||min<0||min>59) throw new IllegalArgumentException("Invalid time.");
            return String.format("%02d:%02d",h,min);
        }
        private static String validateDay(String v){
            try{ return ScheduleDay.valueOf(v.toUpperCase()).name(); }
            catch(Exception e){ throw new IllegalArgumentException("Day must be SUNDAY-SATURDAY.");}
        }
        private static String validateKothDay(String v){
            v=v.toUpperCase(); if(v.equals("DAILY")) return v;
            try{ return ScheduleDay.valueOf(v).name();}
            catch(Exception e){ try{ int d=Integer.parseInt(v); if(d<1||d>31) throw e; return String.valueOf(d);}
            catch(Exception ex){ throw new IllegalArgumentException("KOTH day invalid.");}}
        }
        private static String normalizeCmd(String raw){
            List<String> cmds=Arrays.stream(raw.split(";")).map(String::trim).filter(s->!s.isEmpty()).collect(Collectors.toList());
            if(cmds.isEmpty()) throw new IllegalArgumentException("At least one command.");
            return String.join(";",cmds);
        }
        private static String formatCmds(String c){
            if(c==null||c.isEmpty()) return ""; List<String> list=Arrays.stream(c.split(";")).map(String::trim).filter(s->!s.isEmpty()).collect(Collectors.toList());
            return list.isEmpty()? "":" &7-> &f"+String.join("&7, &f",list);
        }
    }
}
