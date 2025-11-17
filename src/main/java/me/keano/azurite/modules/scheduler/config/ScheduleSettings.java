package me.keano.azurite.modules.scheduler.config;

import me.keano.azurite.utils.CC;
import me.keano.azurite.utils.configs.ConfigYML;
import org.bukkit.Bukkit;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Encapsulates schedule settings parsed from schedules.yml. Moving the parsing logic out
 * of ScheduleManager keeps the runtime code focused on execution concerns and makes
 * validation easier to follow.
 */
public final class ScheduleSettings {

    private final ZoneId zoneId;
    private final TimeWindow window;
    private final int intervalMinutes;
    private final int requiredPlayers;
    private final List<KothTemplate> kothTemplates;
    private final List<WeeklyTemplate> weeklyTemplates;

    private ScheduleSettings(ZoneId zoneId,
                             TimeWindow window,
                             int intervalMinutes,
                             int requiredPlayers,
                             List<KothTemplate> kothTemplates,
                             List<WeeklyTemplate> weeklyTemplates) {
        this.zoneId = Objects.requireNonNull(zoneId, "zoneId");
        this.window = Objects.requireNonNull(window, "window");
        this.intervalMinutes = intervalMinutes;
        this.requiredPlayers = requiredPlayers;
        this.kothTemplates = Collections.unmodifiableList(new ArrayList<>(kothTemplates));
        this.weeklyTemplates = Collections.unmodifiableList(new ArrayList<>(weeklyTemplates));
    }

    public static ScheduleSettings empty() {
        TimeWindow defaultWindow = new TimeWindow(LocalTime.of(9, 0), LocalTime.MIDNIGHT, true, 24, 0);
        return new ScheduleSettings(ZoneId.systemDefault(), defaultWindow, 30, 0,
                Collections.emptyList(), Collections.emptyList());
    }

    public static ScheduleSettings load(ConfigYML config, String logPrefix) {
        String zoneIdValue = config.getString("SCHEDULE_CONFIG.TIME_ZONE", "America/New_York");
        ZoneId zoneId = parseZoneId(zoneIdValue, logPrefix);

        int requiredPlayers = Math.max(0, config.getInt("SCHEDULE_CONFIG.KOTH_SCHEDULES_PLAYERS_REQUIRED", 0));

        String startRaw = config.getString("SCHEDULE_CONFIG.KOTH_ROTATION.WINDOW.START");
        String endRaw = config.getString("SCHEDULE_CONFIG.KOTH_ROTATION.WINDOW.END");

        ParsedTime start = parseTime(startRaw, "9:00");
        ParsedTime end = parseTime(endRaw, "24:00");
        boolean wraps = end.wrapsNextDay || !end.time.isAfter(start.time);
        TimeWindow window = new TimeWindow(start.time, end.time, wraps, end.hourRaw, end.minute);

        int interval = config.getInt("SCHEDULE_CONFIG.KOTH_ROTATION.INTERVAL_MINUTES", 30);
        if (interval < 0) {
            Bukkit.getLogger().warning(logPrefix + "KOTH rotation interval must be non-negative. Using 30 minutes.");
            interval = 30;
        }

        List<String> kothEntries = safeStringList(config, "KOTHS_LIST", logPrefix);
        List<KothTemplate> koths = parseKothTemplates(kothEntries, logPrefix);

        List<String> weeklyEntries = safeStringList(config, "EVENT_LIST", logPrefix);
        List<WeeklyTemplate> weekly = parseWeeklyTemplates(weeklyEntries, logPrefix);

        return new ScheduleSettings(zoneId, window, interval, requiredPlayers, koths, weekly);
    }

    public ZoneId getZoneId() {
        return zoneId;
    }

    public TimeWindow getWindow() {
        return window;
    }

    public int getIntervalMinutes() {
        return intervalMinutes;
    }

    public int getRequiredPlayers() {
        return requiredPlayers;
    }

    public List<KothTemplate> getKothTemplates() {
        return kothTemplates;
    }

    public List<WeeklyTemplate> getWeeklyTemplates() {
        return weeklyTemplates;
    }

    private static List<String> safeStringList(ConfigYML config, String path, String logPrefix) {
        try {
            return config.getStringList(path);
        } catch (IllegalArgumentException ex) {
            Bukkit.getLogger().warning(logPrefix + "Missing list '" + path + "' in schedules.yml. Defaulting to empty list.");
            return Collections.emptyList();
        }
    }

    private static ZoneId parseZoneId(String id, String logPrefix) {
        if (id == null || id.trim().isEmpty()) {
            return ZoneId.systemDefault();
        }
        try {
            return ZoneId.of(id.trim());
        } catch (DateTimeException ex) {
            Bukkit.getLogger().warning(logPrefix + "Unknown timezone '" + id + "'. Falling back to server default.");
            return ZoneId.systemDefault();
        }
    }

    private static ParsedTime parseTime(String raw, String fallback) {
        String value = (raw == null || raw.trim().isEmpty()) ? fallback : raw.trim();
        String[] split = value.split(":");
        int hour = split.length > 0 ? safeParse(split[0], 0) : 0;
        int minute = split.length > 1 ? safeParse(split[1], 0) : 0;
        int hourRaw = hour;
        boolean wraps = hour >= 24;
        hour = Math.floorMod(hour, 24);
        minute = Math.min(Math.max(minute, 0), 59);
        return new ParsedTime(LocalTime.of(hour, minute), hourRaw, minute, wraps);
    }

    private static int safeParse(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static List<KothTemplate> parseKothTemplates(List<String> entries, String logPrefix) {
        if (entries.isEmpty()) {
            return Collections.emptyList();
        }
        List<KothTemplate> result = new ArrayList<>();
        for (String entry : entries) {
            if (entry == null || entry.trim().isEmpty()) {
                continue;
            }
            String[] parts = entry.split(",\\s*", 2);
            if (parts.length < 2) {
                Bukkit.getLogger().warning(logPrefix + "Invalid KOTH entry: " + entry);
                continue;
            }
            String name = CC.t(parts[0].trim());
            List<String> commands = splitCommands(parts[1]);
            result.add(new KothTemplate(name, commands));
        }
        return result;
    }

    private static List<WeeklyTemplate> parseWeeklyTemplates(List<String> entries, String logPrefix) {
        if (entries.isEmpty()) {
            return Collections.emptyList();
        }
        List<WeeklyTemplate> result = new ArrayList<>();
        for (String entry : entries) {
            if (entry == null || entry.trim().isEmpty()) {
                continue;
            }
            String[] parts = entry.split(",\\s*", 4);
            if (parts.length < 4) {
                Bukkit.getLogger().warning(logPrefix + "Invalid EVENT entry: " + entry);
                continue;
            }
            DayOfWeek day = parseDay(parts[1]);
            if (day == null) {
                Bukkit.getLogger().warning(logPrefix + "Invalid day for EVENT entry: " + entry);
                continue;
            }
            ParsedTime time = parseTime(parts[2], "0:00");
            String name = CC.t(parts[0].trim());
            List<String> commands = splitCommands(parts[3]);
            result.add(new WeeklyTemplate(name, day, time.time, commands));
        }
        return result;
    }

    private static DayOfWeek parseDay(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return DayOfWeek.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static List<String> splitCommands(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return Collections.emptyList();
        }
        List<String> commands = new ArrayList<>();
        Arrays.stream(raw.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .forEach(commands::add);
        return commands;
    }

    private static final class ParsedTime {
        private final LocalTime time;
        private final int hourRaw;
        private final int minute;
        private final boolean wrapsNextDay;

        private ParsedTime(LocalTime time, int hourRaw, int minute, boolean wrapsNextDay) {
            this.time = time;
            this.hourRaw = hourRaw;
            this.minute = minute;
            this.wrapsNextDay = wrapsNextDay;
        }
    }

    public static final class TimeWindow {
        private final LocalTime start;
        private final LocalTime end;
        private final boolean wrapsNextDay;
        private final int endHourRaw;
        private final int endMinuteRaw;

        private TimeWindow(LocalTime start, LocalTime end, boolean wrapsNextDay, int endHourRaw, int endMinuteRaw) {
            this.start = start;
            this.end = end;
            this.wrapsNextDay = wrapsNextDay;
            this.endHourRaw = endHourRaw;
            this.endMinuteRaw = endMinuteRaw;
        }

        public LocalTime getStart() {
            return start;
        }

        public LocalTime getEnd() {
            return end;
        }

        public boolean wrapsNextDay() {
            return wrapsNextDay;
        }

        public int getEndHourRaw() {
            return endHourRaw;
        }

        public int getEndMinuteRaw() {
            return endMinuteRaw;
        }
    }

    public static final class KothTemplate {
        private final String name;
        private final List<String> commands;

        private KothTemplate(String name, List<String> commands) {
            this.name = name;
            this.commands = Collections.unmodifiableList(new ArrayList<>(commands));
        }

        public String getName() {
            return name;
        }

        public List<String> getCommands() {
            return commands;
        }
    }

    public static final class WeeklyTemplate {
        private final String name;
        private final DayOfWeek day;
        private final LocalTime time;
        private final List<String> commands;

        private WeeklyTemplate(String name, DayOfWeek day, LocalTime time, List<String> commands) {
            this.name = name;
            this.day = day;
            this.time = time;
            this.commands = Collections.unmodifiableList(new ArrayList<>(commands));
        }

        public String getName() {
            return name;
        }

        public DayOfWeek getDay() {
            return day;
        }

        public LocalTime getTime() {
            return time;
        }

        public List<String> getCommands() {
            return commands;
        }
    }
}
