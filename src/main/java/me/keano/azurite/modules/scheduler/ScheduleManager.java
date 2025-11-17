package me.keano.azurite.modules.scheduler;

import lombok.Getter;
import me.keano.azurite.HCF;
import me.keano.azurite.modules.framework.Config;
import me.keano.azurite.modules.framework.Manager;
import me.keano.azurite.modules.scheduler.config.ScheduleSettings;
import me.keano.azurite.modules.scheduler.config.ScheduleSettings.KothTemplate;
import me.keano.azurite.modules.scheduler.config.ScheduleSettings.TimeWindow;
import me.keano.azurite.modules.scheduler.config.ScheduleSettings.WeeklyTemplate;
import me.keano.azurite.modules.scheduler.extra.NextSchedule;
import me.keano.azurite.modules.scheduler.extra.ScheduleDay;
import me.keano.azurite.utils.Tasks;
import me.keano.azurite.utils.extra.Triple;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.concurrent.TimeUnit;

/**
 * Copyright (c) 2025. Keano
 * Use or redistribution of source or file is
 * only permitted if given explicit permission.
 */
@Getter
public class ScheduleManager extends Manager {

    private static final String LOG_PREFIX = "[Schedules] ";
    private static final String STATE_INDEX_PATH = "koth-rotation.index";
    private static final String STATE_LAST_SLOT_PATH = "koth-rotation.last-slot";
    private static final long DEFAULT_LAST_SLOT = -1L;

    private final Triple<Integer, Long, List<Schedule>> normal; // Day, Time -> Schedules
    private final Map<Long, List<Schedule>> daily; // Time -> Schedules
    private final Map<Integer, List<Schedule>> hourly; // Hour -> Schedules
    private final Map<Long, List<Schedule>> kothSchedules;
    private final List<Schedule> kothRotation;
    private final File schedulerStateFile;
    private YamlConfiguration schedulerState;

    private long kothIntervalMillis;
    private int kothIntervalMinutes;
    private long lastKothExecutionSlot;
    private int kothRotationIndex;
    private int requiredPlayers;

    // These can be cached
    private Calendar calendar;
    private TimeZone timeZone;
    private ZoneId zoneId;
    private NextSchedule nextSchedule;
    private int oldMin;
    private boolean intervalWindowActive;
    private boolean debugEnabled;
    private ScheduleSettings scheduleSettings;

    public ScheduleManager(HCF instance) {
        super(instance);

        this.normal = new Triple<>(new LinkedHashMap<>());
        this.daily = new LinkedHashMap<>();
        this.hourly = new LinkedHashMap<>();
        this.kothSchedules = new LinkedHashMap<>();
        this.kothRotation = new ArrayList<>();
        this.schedulerStateFile = new File(instance.getDataFolder(), "data" + File.separator + "scheduler-state.yml");
        this.kothIntervalMillis = 0L;
        this.kothIntervalMinutes = 0;
        this.requiredPlayers = 0;
        this.lastKothExecutionSlot = -1L;
        this.kothRotationIndex = 0;
        this.timeZone = TimeZone.getTimeZone(Config.SCHEDULE_TIMEZONE);
        this.zoneId = this.timeZone.toZoneId();
        this.calendar = Calendar.getInstance(timeZone);
        this.intervalWindowActive = false;
        this.debugEnabled = false;
        this.scheduleSettings = ScheduleSettings.empty();

        ensureStateStorage();
        this.load();
        Tasks.executeScheduled(this, 20, this::tick);
    }

    @Override
    public void reload() {
        normal.clear();
        daily.clear();
        hourly.clear();
        kothSchedules.clear();
        kothRotation.clear();
        this.kothIntervalMillis = 0L;
        this.kothIntervalMinutes = 0;
        this.requiredPlayers = 0;
        this.lastKothExecutionSlot = -1L;
        this.kothRotationIndex = 0;
        this.intervalWindowActive = false;
        this.timeZone = TimeZone.getTimeZone(Config.SCHEDULE_TIMEZONE);
        this.zoneId = this.timeZone.toZoneId();
        this.calendar = Calendar.getInstance(timeZone);
        this.scheduleSettings = ScheduleSettings.empty();
        ensureStateStorage();
        this.load();
    }

    public NextSchedule getNextSchedule() {
        if (nextSchedule == null || nextSchedule.getSchedules() == null || nextSchedule.getSchedules().isEmpty()) {
            return new NextSchedule(Config.SCHEDULE_NONE_NAME, Config.SCHEDULE_NONE_TIME);
        }

        return nextSchedule;
    }

    // TODO: clean up schedules completely this shit is filthy
    private void load() {
        kothRotation.clear();
        kothRotationIndex = 0;
        lastKothExecutionSlot = -1L;

        this.scheduleSettings = ScheduleSettings.load(getSchedulesConfig(), LOG_PREFIX);
        this.zoneId = scheduleSettings.getZoneId();
        this.timeZone = TimeZone.getTimeZone(zoneId);
        this.calendar = Calendar.getInstance(timeZone);
        this.debugEnabled = getSchedulesConfig().getBoolean("SCHEDULE_CONFIG.DEBUG", false);
        this.requiredPlayers = scheduleSettings.getRequiredPlayers();
        this.kothIntervalMinutes = Math.max(0, scheduleSettings.getIntervalMinutes());
        this.kothIntervalMillis = TimeUnit.MINUTES.toMillis(kothIntervalMinutes);
        this.intervalWindowActive = false;

        for (String s : getSchedulesConfig().getStringList("SCHEDULES.HOURLY")) {
            String[] split = s.split(", ");
            Schedule schedule = new Schedule(this, split[0], split[1], Arrays.asList(split[2].split(";")));
            hourly.putIfAbsent(schedule.getMinute(), new ArrayList<>());
            hourly.get(schedule.getMinute()).add(schedule);
        }

        for (String s : getSchedulesConfig().getStringList("SCHEDULES.DAILY")) {
            String[] split = s.split(", ");
            Schedule schedule = new Schedule(this, split[0], split[1], ScheduleDay.NONE, Arrays.asList(split[2].split(";")));
            long time = toLong(schedule.getHour(), schedule.getMinute());
            daily.putIfAbsent(time, new ArrayList<>());
            daily.get(time).add(schedule);
        }

        for (String s : getSchedulesConfig().getStringList("SCHEDULES.NORMAL")) {
            String[] split = s.split(", ");
            Schedule schedule = new Schedule(this, split[0], split[1], ScheduleDay.valueOf(split[2]), Arrays.asList(split[3].split(";")));
            long time = toLong(schedule.getHour(), schedule.getMinute());
            int day = schedule.getDay().ordinal();
            if (normal.get(day, time) == null) normal.put(day, time, new ArrayList<>());
            normal.get(day, time).add(schedule);
        }

        List<String> legacyKothSchedules = getSchedulesConfig().getStringList("KOTH_SCHEDULES");
        if (!legacyKothSchedules.isEmpty()) {
            int legacyInterval = getSchedulesConfig().getInt("SCHEDULE_CONFIG.KOTH_ROTATION.INTERVAL_MINUTES", 0);
            this.kothIntervalMinutes = Math.max(0, legacyInterval);
            this.kothIntervalMillis = TimeUnit.MINUTES.toMillis(kothIntervalMinutes);
            loadLegacyKothSchedules(legacyKothSchedules);
        } else {
            buildIntervalRotationFromSettings();
        }

        for (WeeklyTemplate template : scheduleSettings.getWeeklyTemplates()) {
            ScheduleDay day = ScheduleDay.valueOf(template.getDay().name());
            Schedule schedule = new Schedule(this, template.getName(), formatTime(template.getTime()), day, template.getCommands());
            long time = toLong(schedule.getHour(), schedule.getMinute());
            int index = schedule.getDay().ordinal();
            if (normal.get(index, time) == null) normal.put(index, time, new ArrayList<>());
            normal.get(index, time).add(schedule);
        }

        restoreRotationState();
        updateNextSchedule(calendar);
    }

    private void tick() {
        calendar.setTimeInMillis(System.currentTimeMillis());
        int min = calendar.get(Calendar.MINUTE);

        updateNextSchedule(calendar);

        if (oldMin == min) return;

        int day = calendar.get(Calendar.DAY_OF_WEEK) - 1;
        int hour = calendar.get(Calendar.HOUR_OF_DAY);

        // These are needed otherwise the time might be slight off for koth schedules
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        this.oldMin = min;
        long time = toLong(hour, min);

        List<Schedule> normalSchedule = normal.get(day, time);
        List<Schedule> dailySchedule = daily.get(time);
        List<Schedule> hourlySchedule = hourly.get(min);
        List<Schedule> kothSchedule = (kothIntervalMillis > 0L ? null : kothSchedules.get(calendar.getTimeInMillis()));

        if (normalSchedule != null) normalSchedule.forEach(Schedule::execute);
        if (dailySchedule != null) dailySchedule.forEach(Schedule::execute);
        if (hourlySchedule != null) hourlySchedule.forEach(Schedule::execute);

        if (kothSchedule != null) {
            if (requiredPlayers > 0 && Bukkit.getOnlinePlayers().size() < requiredPlayers) {
                Bukkit.broadcastMessage(Config.SCHEDULE_NO_PLAYERS_START
                        .replace("%amount%", String.valueOf(requiredPlayers))
                );
                debug("Skipped fixed KOTH schedule due to insufficient players (" + Bukkit.getOnlinePlayers().size() + "/" + requiredPlayers + ")");
                return;
            }

            kothSchedule.forEach(Schedule::execute);
            return;
        }

        if (kothIntervalMillis > 0L) {
            handleIntervalRotation(calendar);
            updateNextSchedule(calendar);
        }
    }

    private void handleIntervalRotation(Calendar currentCalendar) {
        if (kothIntervalMinutes <= 0 || kothRotation.isEmpty()) {
            return;
        }

        ZonedDateTime now = toZonedDateTime(currentCalendar);
        Optional<ZonedDateTime> activeStart = getActiveWindowStart(now);
        if (activeStart.isEmpty()) {
            return;
        }

        ZonedDateTime windowStart = activeStart.get();
        ZonedDateTime windowEnd = getWindowEnd(windowStart);

        ZonedDateTime currentSlotTime = now.truncatedTo(ChronoUnit.MINUTES);
        if (!currentSlotTime.isBefore(windowEnd)) {
            return;
        }

        long minutesFromStart = Duration.between(windowStart, currentSlotTime).toMinutes();
        if (minutesFromStart < 0 || minutesFromStart % kothIntervalMinutes != 0) {
            return;
        }

        long currentSlot = currentSlotTime.toInstant().toEpochMilli();
        if (currentSlot == lastKothExecutionSlot) {
            return;
        }

        if (requiredPlayers > 0 && Bukkit.getOnlinePlayers().size() < requiredPlayers) {
            Bukkit.broadcastMessage(Config.SCHEDULE_NO_PLAYERS_START
                    .replace("%amount%", String.valueOf(requiredPlayers))
            );
            debug("Skipped KOTH rotation due to insufficient players (" + Bukkit.getOnlinePlayers().size() + "/" + requiredPlayers + ")");
            lastKothExecutionSlot = currentSlot;
            persistRotationState(lastKothExecutionSlot);
            return;
        }

        if (kothRotationIndex >= kothRotation.size()) {
            kothRotationIndex = 0;
        }

        Schedule schedule = kothRotation.get(kothRotationIndex);
        schedule.execute();

        lastKothExecutionSlot = currentSlot;
        kothRotationIndex = (kothRotationIndex + 1) % kothRotation.size();
        debug("Executed KOTH schedule '" + schedule.getName() + "' at " + formatTimestamp(currentSlotTime) + ". Next index: " + kothRotationIndex);
        persistRotationState(lastKothExecutionSlot);
    }

    @Override
    public void disable() {
        persistRotationState(lastKothExecutionSlot);
    }

    private void updateNextSchedule(Calendar currentCalendar) {
        if (kothIntervalMillis > 0L) {
            this.nextSchedule = computeNextIntervalSchedule(currentCalendar);
        } else {
            this.nextSchedule = checkNextSchedule(currentCalendar.getTimeInMillis());
        }
    }

    private NextSchedule computeNextIntervalSchedule(Calendar currentCalendar) {
        if (kothRotation.isEmpty() || kothIntervalMinutes <= 0) {
            return new NextSchedule(Config.SCHEDULE_NONE_NAME, Config.SCHEDULE_NONE_TIME);
        }

        ZonedDateTime now = toZonedDateTime(currentCalendar);
        Optional<ZonedDateTime> activeStart = getActiveWindowStart(now);
        updateWindowState(now, activeStart.isPresent());

        Schedule nextScheduleEntry = kothRotation.get(Math.floorMod(kothRotationIndex, kothRotation.size()));

        if (activeStart.isEmpty()) {
            ZonedDateTime nextStart = getNextWindowStart(now);
            long remainingUntilStart = Math.max(0L, Duration.between(now, nextStart).toMillis());
            return new NextSchedule(Collections.singletonList(nextScheduleEntry), remainingUntilStart);
        }

        ZonedDateTime windowStart = activeStart.get();
        ZonedDateTime windowEnd = getWindowEnd(windowStart);
        ZonedDateTime slot = windowStart;
        ZonedDateTime currentMinute = now.truncatedTo(ChronoUnit.MINUTES);

        if (currentMinute.isBefore(slot)) {
            slot = windowStart;
        } else {
            long elapsedMinutes = Math.max(0L, Duration.between(windowStart, currentMinute).toMinutes());
            long intervalsPassed = elapsedMinutes / kothIntervalMinutes;
            slot = windowStart.plusMinutes((intervalsPassed + 1) * (long) kothIntervalMinutes);
            if (currentMinute.toInstant().toEpochMilli() != lastKothExecutionSlot
                    && elapsedMinutes % kothIntervalMinutes == 0) {
                slot = currentMinute;
            }
        }

        while (slot.toInstant().toEpochMilli() == lastKothExecutionSlot || !slot.isAfter(now)) {
            slot = slot.plusMinutes(kothIntervalMinutes);
        }

        if (!slot.isBefore(windowEnd)) {
            ZonedDateTime nextStart = getNextWindowStart(now);
            long remainingUntilStart = Math.max(0L, Duration.between(now, nextStart).toMillis());
            return new NextSchedule(Collections.singletonList(nextScheduleEntry), remainingUntilStart);
        }

        long remaining = Math.max(0L, Duration.between(now, slot).toMillis());
        return new NextSchedule(Collections.singletonList(nextScheduleEntry), remaining);
    }

    private NextSchedule checkNextSchedule(long currentTime) {
        long closest = 0L;

        for (Map.Entry<Long, List<Schedule>> entry : kothSchedules.entrySet()) {
            long time = entry.getKey();

            // Don't check if the time is already passed
            if (time < currentTime) continue;

            // Init first
            if (closest == 0L) {
                closest = time;
                continue;
            }

            // if time is less than the current closest we know its next
            if ((time - currentTime) < (closest - currentTime)) {
                closest = time;
            }
        }

        return new NextSchedule(kothSchedules.get(closest), closest - currentTime);
    }

    private long toLong(int msw, int lsw) {
        return ((long) msw << 32) + lsw - Integer.MIN_VALUE;
    }

    private void loadLegacyKothSchedules(List<String> entries) {
        for (String s : entries) {
            String[] split = s.split(", ");
            if (split.length < 4) {
                continue;
            }

            List<String> commands = Arrays.asList(split[3].split(";"));
            kothRotation.add(new Schedule(this, split[0], split[1], ScheduleDay.NONE, commands));

            if (kothIntervalMillis > 0L) {
                continue;
            }

            boolean daily = split[2].equalsIgnoreCase("DAILY");

            if (daily) {
                for (int i = 1; i <= calendar.getActualMaximum(Calendar.DAY_OF_MONTH); i++) {
                    Schedule schedule = new Schedule(this, split[0], split[1], i, commands);
                    kothSchedules.putIfAbsent(schedule.getDayTime(), new ArrayList<>());
                    kothSchedules.get(schedule.getDayTime()).add(schedule);
                }
                continue;
            }

            try {
                ScheduleDay scheduleDay = ScheduleDay.valueOf(split[2].toUpperCase());

                for (int i = 1; i <= calendar.getActualMaximum(Calendar.DAY_OF_MONTH); i++) {
                    int dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK);

                    if (dayOfWeek == scheduleDay.getNumber()) {
                        Schedule schedule = new Schedule(this, split[0], split[1], i, commands);
                        kothSchedules.putIfAbsent(schedule.getDayTime(), new ArrayList<>());
                        kothSchedules.get(schedule.getDayTime()).add(schedule);
                    }
                }

            } catch (IllegalArgumentException e) {
                try {
                    Schedule schedule = new Schedule(this, split[0], split[1], Integer.parseInt(split[2]), commands);
                    kothSchedules.putIfAbsent(schedule.getDayTime(), new ArrayList<>());
                    kothSchedules.get(schedule.getDayTime()).add(schedule);
                } catch (NumberFormatException ignored) {
                    // Ignore malformed entry
                }
            }
        }
    }

    private void buildIntervalRotationFromSettings() {
        if (scheduleSettings.getKothTemplates().isEmpty()) {
            return;
        }

        TimeWindow window = scheduleSettings.getWindow();
        String timeLabel = formatTime(window.getStart());

        for (KothTemplate template : scheduleSettings.getKothTemplates()) {
            Schedule schedule = new Schedule(this, template.getName(), timeLabel, ScheduleDay.NONE, template.getCommands());
            kothRotation.add(schedule);
        }
    }

    private String formatTime(LocalTime time) {
        return String.format(Locale.US, "%02d:%02d", time.getHour(), time.getMinute());
    }

    private ZonedDateTime toZonedDateTime(Calendar cal) {
        Instant instant = cal.toInstant();
        return instant.atZone(zoneId);
    }

    private Optional<ZonedDateTime> getActiveWindowStart(ZonedDateTime now) {
        if (kothIntervalMinutes <= 0) {
            return Optional.empty();
        }

        TimeWindow window = scheduleSettings.getWindow();
        LocalTime current = now.toLocalTime();

        boolean afterStart = !current.isBefore(window.getStart());
        boolean beforeEnd = current.isBefore(window.getEnd());

        if (!window.wrapsNextDay()) {
            if (!afterStart || !beforeEnd) {
                return Optional.empty();
            }
            return Optional.of(withTime(now, window.getStart()));
        }

        if (!afterStart && !beforeEnd) {
            return Optional.empty();
        }

        ZonedDateTime start = withTime(now, window.getStart());
        if (!afterStart) {
            start = start.minusDays(1);
        }
        return Optional.of(start);
    }

    private ZonedDateTime getWindowEnd(ZonedDateTime windowStart) {
        TimeWindow window = scheduleSettings.getWindow();
        ZonedDateTime endBase = withTime(windowStart, window.getEnd());

        if (window.wrapsNextDay() || !endBase.isAfter(windowStart)) {
            endBase = endBase.plusDays(1);
        }

        int extraDays = Math.max(0, window.getEndHourRaw() / 24);
        if (extraDays > 0) {
            endBase = endBase.plusDays(extraDays - (window.wrapsNextDay() ? 1 : 0));
        }

        return endBase;
    }

    private ZonedDateTime getNextWindowStart(ZonedDateTime now) {
        TimeWindow window = scheduleSettings.getWindow();
        ZonedDateTime candidate = withTime(now, window.getStart());
        LocalTime current = now.toLocalTime();

        if (current.isBefore(window.getStart())) {
            return candidate;
        }

        if (!window.wrapsNextDay()) {
            if (!current.isBefore(window.getEnd())) {
                return candidate.plusDays(1);
            }
            return candidate;
        }

        if (!current.isBefore(window.getEnd())) {
            return candidate.plusDays(1);
        }

        return candidate.plusDays(1);
    }

    private ZonedDateTime withTime(ZonedDateTime dateTime, LocalTime time) {
        return dateTime
                .withHour(time.getHour())
                .withMinute(time.getMinute())
                .withSecond(0)
                .withNano(0);
    }

    private void updateWindowState(ZonedDateTime now, boolean active) {
        if (active != intervalWindowActive) {
            intervalWindowActive = active;
            debug("KOTH rotation window " + (active ? "opened" : "closed") + " at " + formatTimestamp(now));
        }
    }

    private void ensureStateStorage() {
        File parent = schedulerStateFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            getInstance().getLogger().warning(LOG_PREFIX + "Failed to create scheduler state directory: " + parent.getPath());
        }

        if (!schedulerStateFile.exists()) {
            schedulerState = new YamlConfiguration();
            schedulerState.set(STATE_INDEX_PATH, 0);
            schedulerState.set(STATE_LAST_SLOT_PATH, DEFAULT_LAST_SLOT);
            saveStateConfiguration();
        } else {
            schedulerState = YamlConfiguration.loadConfiguration(schedulerStateFile);
        }
    }

    private void restoreRotationState() {
        if (schedulerState == null) {
            return;
        }

        if (kothRotation.isEmpty() || kothIntervalMinutes <= 0) {
            kothRotationIndex = 0;
            lastKothExecutionSlot = DEFAULT_LAST_SLOT;
            return;
        }

        int storedIndex = Math.max(0, schedulerState.getInt(STATE_INDEX_PATH, 0));
        long storedSlot = schedulerState.getLong(STATE_LAST_SLOT_PATH, DEFAULT_LAST_SLOT);

        int resolvedIndex = Math.floorMod(storedIndex, kothRotation.size());
        boolean indexAdjusted = resolvedIndex != storedIndex;
        kothRotationIndex = resolvedIndex;
        long resolvedSlot = (storedSlot <= 0L ? DEFAULT_LAST_SLOT : storedSlot);
        boolean slotAdjusted = resolvedSlot != storedSlot;
        lastKothExecutionSlot = resolvedSlot;

        if (indexAdjusted || slotAdjusted) {
            persistRotationState(lastKothExecutionSlot);
        }
    }

    private void persistRotationState(long lastSlot) {
        if (schedulerState == null || kothIntervalMinutes <= 0 || kothRotation.isEmpty()) {
            return;
        }

        schedulerState.set(STATE_INDEX_PATH, Math.max(0, kothRotationIndex));
        schedulerState.set(STATE_LAST_SLOT_PATH, lastSlot <= 0L ? DEFAULT_LAST_SLOT : lastSlot);
        saveStateConfiguration();
    }

    private void saveStateConfiguration() {
        if (schedulerState == null) {
            return;
        }

        try {
            schedulerState.save(schedulerStateFile);
        } catch (IOException e) {
            getInstance().getLogger().log(Level.SEVERE, LOG_PREFIX + "Failed to save scheduler state.", e);
        }
    }

    private void debug(String message) {
        if (!debugEnabled) {
            return;
        }
        Bukkit.getLogger().info(LOG_PREFIX + message);
    }

    private String formatTimestamp(ZonedDateTime time) {
        return String.format(Locale.US, "%02d:%02d", time.getHour(), time.getMinute());
    }
}
