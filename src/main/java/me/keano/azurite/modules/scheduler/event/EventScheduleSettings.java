package me.keano.azurite.modules.scheduler.event;

import me.keano.azurite.utils.CC;
import me.keano.azurite.utils.configs.ConfigYML;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Locale;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 9/22/2025
 * Project: Ares
 *
 */

final class EventScheduleSettings {

    private static final String DEFAULT_TIME_ZONE = "America/New_York";
    private static final Duration DEFAULT_TOLERANCE = Duration.ofSeconds(30);

    private final ZoneId zoneId;
    private final Duration tolerance;
    private final Map<DayOfWeek, List<EventTemplate>> eventsByDay;
    private final MenuSettings menuSettings;
    private final String noEventName;
    private final String noEventTime;

    private EventScheduleSettings(ZoneId zoneId,
                                  Duration tolerance,
                                  Map<DayOfWeek, List<EventTemplate>> eventsByDay,
                                  MenuSettings menuSettings,
                                  String noEventName,
                                  String noEventTime) {
        this.zoneId = zoneId;
        this.tolerance = tolerance;
        this.eventsByDay = eventsByDay;
        this.menuSettings = menuSettings;
        this.noEventName = noEventName;
        this.noEventTime = noEventTime;
    }

    static EventScheduleSettings load(ConfigYML config, String logPrefix) {
        String zoneIdValue = config.getString("EVENT_SCHEDULE.TIME_ZONE", DEFAULT_TIME_ZONE);
        ZoneId zoneId = parseZoneId(zoneIdValue, logPrefix);
        long toleranceSeconds = config.getInt("EVENT_SCHEDULE.TOLERANCE_SECONDS", (int) DEFAULT_TOLERANCE.getSeconds());
        Duration tolerance = Duration.ofSeconds(Math.max(1L, toleranceSeconds));

        MenuSettings menuSettings = MenuSettings.fromConfig(config, logPrefix);
        String noEventName = CC.t(config.getString("EVENT_SCHEDULE.NO_EVENT_NAME", "&fNo events scheduled"));
        String noEventTime = CC.t(config.getString("EVENT_SCHEDULE.NO_EVENT_TIME", ""));

        Map<DayOfWeek, List<EventTemplate>> eventsByDay = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            eventsByDay.put(day, Collections.emptyList());
        }

        if (!config.contains("EVENTS")) {
            Bukkit.getLogger().warning(logPrefix + "No EVENTS section found in events.yml. Scheduler will be idle.");
        } else {
            for (String dayKey : config.getConfigurationSection("EVENTS").getKeys(false)) {
                DayOfWeek day = parseDay(dayKey);
                if (day == null) {
                    Bukkit.getLogger().warning(logPrefix + "Skipping unknown day '" + dayKey + "' in events.yml.");
                    continue;
                }

                List<Map<String, Object>> rawTemplates = castMapList(config.getMapList("EVENTS." + dayKey));
                if (rawTemplates.isEmpty()) {
                    continue;
                }

                List<EventTemplate> templates = new ArrayList<>();
                for (Map<String, Object> raw : rawTemplates) {
                    EventTemplate template = parseTemplate(day, raw, logPrefix);
                    if (template != null) {
                        templates.add(template);
                    }
                }

                if (!templates.isEmpty()) {
                    eventsByDay.put(day, Collections.unmodifiableList(templates));
                }
            }
        }

        return new EventScheduleSettings(
                zoneId,
                tolerance,
                Collections.unmodifiableMap(new EnumMap<>(eventsByDay)),
                menuSettings,
                noEventName,
                noEventTime
        );
    }

    static EventScheduleSettings empty() {
        Map<DayOfWeek, List<EventTemplate>> map = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            map.put(day, Collections.emptyList());
        }
        return new EventScheduleSettings(
                ZoneId.systemDefault(),
                DEFAULT_TOLERANCE,
                Collections.unmodifiableMap(new EnumMap<>(map)),
                MenuSettings.defaultSettings(),
                "",
                ""
        );
    }

    private static EventTemplate parseTemplate(DayOfWeek day, Map<String, Object> raw, String logPrefix) {
        Object nameObj = raw.getOrDefault("name", "&fUnknown Event");
        String name = CC.t(String.valueOf(nameObj));

        Object timeObj = raw.get("time");
        if (timeObj == null) {
            Bukkit.getLogger().warning(logPrefix + "Missing time for event '" + name + "'.");
            return null;
        }

        LocalTime time = parseTime(String.valueOf(timeObj), logPrefix, name);
        if (time == null) {
            return null;
        }

        List<String> commands = parseCommands(raw.get("commands"));
        if (commands.isEmpty()) {
            Bukkit.getLogger().warning(logPrefix + "Event '" + name + "' has no commands. Skipping.");
            return null;
        }

        List<String> description = parseDescription(raw.get("description"));
        return new EventTemplate(name, day, time, commands, description);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> castMapList(List<?> list) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object obj : list) {
            if (obj instanceof Map) {
                result.add((Map<String, Object>) obj);
            }
        }
        return result;
    }

    private static List<String> parseCommands(Object value) {
        List<String> commands = new ArrayList<>();
        if (value instanceof List) {
            for (Object entry : (List<?>) value) {
                if (entry != null) {
                    String command = entry.toString().trim();
                    if (!command.isEmpty()) {
                        commands.add(command);
                    }
                }
            }
        } else if (value != null) {
            String raw = value.toString();
            for (String part : raw.split(";")) {
                String command = part.trim();
                if (!command.isEmpty()) {
                    commands.add(command);
                }
            }
        }
        return commands;
    }

    private static List<String> parseDescription(Object value) {
        List<String> description = new ArrayList<>();
        if (value instanceof List) {
            for (Object entry : (List<?>) value) {
                if (entry != null) {
                    String line = CC.t(entry.toString());
                    if (!line.isEmpty()) {
                        description.add(line);
                    }
                }
            }
        } else if (value != null) {
            String line = CC.t(value.toString());
            if (!line.isEmpty()) {
                description.add(line);
            }
        }
        return description;
    }

    private static ZoneId parseZoneId(String raw, String logPrefix) {
        try {
            return ZoneId.of(raw);
        } catch (DateTimeException ex) {
            Bukkit.getLogger().warning(logPrefix + "Unknown timezone '" + raw + "'. Falling back to system default.");
            return ZoneId.systemDefault();
        }
    }

    private static LocalTime parseTime(String raw, String logPrefix, String name) {
        String value = raw.trim();
        String[] parts = value.split(":");
        if (parts.length < 2) {
            Bukkit.getLogger().warning(logPrefix + "Invalid time '" + raw + "' for event '" + name + "'. Expected HH:mm format.");
            return null;
        }
        try {
            int hour = Integer.parseInt(parts[0]);
            int minute = Integer.parseInt(parts[1]);
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
                throw new NumberFormatException();
            }
            return LocalTime.of(hour, minute);
        } catch (NumberFormatException ex) {
            Bukkit.getLogger().warning(logPrefix + "Invalid time '" + raw + "' for event '" + name + "'.");
            return null;
        }
    }

    private static DayOfWeek parseDay(String raw) {
        try {
            return DayOfWeek.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    ZoneId getZoneId() {
        return zoneId;
    }

    Duration getTolerance() {
        return tolerance;
    }

    Map<DayOfWeek, List<EventTemplate>> getEventsByDay() {
        return eventsByDay;
    }

    List<EventTemplate> getEvents(DayOfWeek day) {
        return eventsByDay.getOrDefault(day, Collections.emptyList());
    }

    MenuSettings getMenuSettings() {
        return menuSettings;
    }

    String getNoEventName() {
        return noEventName;
    }

    String getNoEventTime() {
        return noEventTime;
    }

    EventSchedule createSchedule(EventTemplate template, ZonedDateTime reference) {
        ZonedDateTime occurrence = reference.with(TemporalAdjusters.nextOrSame(template.getDay()))
                .withHour(template.getTime().getHour())
                .withMinute(template.getTime().getMinute())
                .withSecond(0)
                .withNano(0);

        if (occurrence.isBefore(reference.minus(tolerance))) {
            occurrence = occurrence.plusWeeks(1);
        }
        return new EventSchedule(template, occurrence.toInstant().toEpochMilli());
    }

    static final class EventTemplate {
        private final String name;
        private final DayOfWeek day;
        private final LocalTime time;
        private final List<String> commands;
        private final List<String> description;

        EventTemplate(String name, DayOfWeek day, LocalTime time, List<String> commands, List<String> description) {
            this.name = Objects.requireNonNull(name, "name");
            this.day = Objects.requireNonNull(day, "day");
            this.time = Objects.requireNonNull(time, "time");
            this.commands = Collections.unmodifiableList(new ArrayList<>(commands));
            this.description = Collections.unmodifiableList(new ArrayList<>(description));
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

        public List<String> getDescription() {
            return description;
        }
    }


    static final class MenuSettings {
        private static final DayOfWeek[] DAYS = {
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY,
                DayOfWeek.SATURDAY,
                DayOfWeek.SUNDAY
        };
        private static final List<String> DEFAULT_EMPTY_LORE = Collections.singletonList("&7No events scheduled.");
        private static final int DEFAULT_MENU_SIZE = 36;

        private final String title;
        private final int size;
        private final List<String> emptyLore;
        private final FillerSettings fillerSettings;
        private final DayItemSettings defaultDayItem;
        private final Map<DayOfWeek, DayItemSettings> dayItems;
        private final Map<DayOfWeek, Integer> daySlots;
        private final List<StaticItem> staticItems;

        private MenuSettings(String title,
                             int size,
                             List<String> emptyLore,
                             FillerSettings fillerSettings,
                             DayItemSettings defaultDayItem,
                             Map<DayOfWeek, DayItemSettings> dayItems,
                             Map<DayOfWeek, Integer> daySlots,
                             List<StaticItem> staticItems) {
            this.title = title;
            this.size = size;
            this.emptyLore = Collections.unmodifiableList(new ArrayList<>(emptyLore));
            this.fillerSettings = fillerSettings;
            this.defaultDayItem = defaultDayItem;
            EnumMap<DayOfWeek, DayItemSettings> itemsCopy = new EnumMap<>(DayOfWeek.class);
            itemsCopy.putAll(dayItems);
            this.dayItems = Collections.unmodifiableMap(itemsCopy);
            EnumMap<DayOfWeek, Integer> slotsCopy = new EnumMap<>(DayOfWeek.class);
            slotsCopy.putAll(daySlots);
            this.daySlots = Collections.unmodifiableMap(slotsCopy);
            this.staticItems = Collections.unmodifiableList(new ArrayList<>(staticItems));
        }

        static MenuSettings fromConfig(ConfigYML config, String logPrefix) {
            String basePath = "EVENT_SCHEDULE.MENU";
            String title = getString(config, basePath + ".TITLE", "&dEvent Calendar");
            int size = resolveMenuSize(getInt(config, basePath + ".SIZE", DEFAULT_MENU_SIZE), logPrefix);
            List<String> emptyLore = getStringList(config, basePath + ".EMPTY_LORE", DEFAULT_EMPTY_LORE);

            FillerSettings fillerSettings = FillerSettings.fromConfig(config, basePath + ".FILLER", logPrefix);

            DayItemSettings defaultDayItem = DayItemSettings.defaultSettings();
            if (config.contains(basePath + ".DAY_ITEMS.DEFAULT")) {
                defaultDayItem = DayItemSettings.fromConfig(config, basePath + ".DAY_ITEMS.DEFAULT", defaultDayItem, size, logPrefix);
            }

            Map<DayOfWeek, DayItemSettings> dayItems = new EnumMap<>(DayOfWeek.class);
            if (config.contains(basePath + ".DAY_ITEMS")) {
                ConfigurationSection section = config.getConfigurationSection(basePath + ".DAY_ITEMS");
                if (section != null) {
                    for (String key : section.getKeys(false)) {
                        if ("DEFAULT".equalsIgnoreCase(key)) {
                            continue;
                        }

                        DayOfWeek day = parseDay(key);
                        if (day == null) {
                            Bukkit.getLogger().warning(logPrefix + "Unknown day '" + key + "' in EVENT_SCHEDULE.MENU.DAY_ITEMS.");
                            continue;
                        }

                        String dayPath = basePath + ".DAY_ITEMS." + key;
                        DayItemSettings settings = DayItemSettings.fromConfig(config, dayPath, defaultDayItem, size, logPrefix);
                        dayItems.put(day, settings);
                    }
                }
            }

            Map<DayOfWeek, Integer> daySlots = parseDaySlots(config, basePath + ".DAY_SLOTS", size, logPrefix);
            for (Map.Entry<DayOfWeek, DayItemSettings> entry : dayItems.entrySet()) {
                entry.getValue().getSlotOverride().ifPresent(slot -> {
                    if (isValidSlot(slot, size)) {
                        daySlots.put(entry.getKey(), slot);
                    } else {
                        Bukkit.getLogger().warning(logPrefix + "Invalid slot '" + slot + "' for day '" + entry.getKey() + "' in EVENT_SCHEDULE.MENU.DAY_ITEMS. Using existing value.");
                    }
                });
            }

            List<StaticItem> staticItems = parseStaticItems(config, basePath + ".STATIC_ITEMS", size, logPrefix);

            return new MenuSettings(title, size, emptyLore, fillerSettings, defaultDayItem, dayItems, daySlots, staticItems);
        }

        static MenuSettings defaultSettings() {
            DayItemSettings defaultDayItem = DayItemSettings.defaultSettings();
            Map<DayOfWeek, DayItemSettings> dayItems = Collections.emptyMap();
            Map<DayOfWeek, Integer> daySlots = buildDefaultDaySlotMap(DEFAULT_MENU_SIZE);
            List<StaticItem> staticItems = Collections.singletonList(StaticItem.defaultInfoItem());

            return new MenuSettings(
                    "&dEvent Calendar",
                    DEFAULT_MENU_SIZE,
                    DEFAULT_EMPTY_LORE,
                    FillerSettings.defaultSettings(),
                    defaultDayItem,
                    dayItems,
                    daySlots,
                    staticItems
            );
        }

        public String getTitle() {
            return title;
        }

        public int getSize() {
            return size;
        }

        public List<String> getEmptyLore() {
            return emptyLore;
        }

        public FillerSettings getFillerSettings() {
            return fillerSettings;
        }

        public DayItemSettings getDayItemSettings(DayOfWeek day) {
            return dayItems.getOrDefault(day, defaultDayItem);
        }

        public int getDaySlot(DayOfWeek day) {
            return daySlots.getOrDefault(day, 1);
        }

        public List<StaticItem> getStaticItems() {
            return staticItems;
        }

        private static List<StaticItem> parseStaticItems(ConfigYML config, String basePath, int size, String logPrefix) {
            if (!config.contains(basePath)) {
                return Collections.emptyList();
            }

            ConfigurationSection section = config.getConfigurationSection(basePath);
            if (section == null) {
                return Collections.emptyList();
            }

            List<StaticItem> items = new ArrayList<>();
            for (String key : section.getKeys(false)) {
                ConfigurationSection itemSection = section.getConfigurationSection(key);
                if (itemSection == null) {
                    continue;
                }

                StaticItem item = StaticItem.fromSection(itemSection, size, logPrefix + ".STATIC_ITEMS." + key);
                if (item != null) {
                    items.add(item);
                }
            }
            return items;
        }

        private static int resolveMenuSize(int size, String logPrefix) {
            if (size <= 0 || size % 9 != 0 || size > 54) {
                Bukkit.getLogger().warning(logPrefix + "Invalid menu size '" + size + "'. Falling back to " + DEFAULT_MENU_SIZE + ".");
                return DEFAULT_MENU_SIZE;
            }
            return size;
        }

        private static Map<DayOfWeek, Integer> parseDaySlots(ConfigYML config, String basePath, int size, String logPrefix) {
            Map<DayOfWeek, Integer> slots = buildDefaultDaySlotMap(size);

            if (!config.contains(basePath)) {
                return slots;
            }

            if (config.isList(basePath)) {
                List<Integer> values = config.getIntegerList(basePath);
                for (int i = 0; i < values.size() && i < DAYS.length; i++) {
                    int slot = values.get(i);
                    if (isValidSlot(slot, size)) {
                        slots.put(DAYS[i], slot);
                    } else {
                        Bukkit.getLogger().warning(logPrefix + "Invalid slot '" + slot + "' at index " + i + " in " + basePath + ". Keeping default.");
                    }
                }
                return slots;
            }

            ConfigurationSection section = config.getConfigurationSection(basePath);
            if (section != null) {
                for (String key : section.getKeys(false)) {
                    DayOfWeek day = parseDay(key);
                    if (day == null) {
                        Bukkit.getLogger().warning(logPrefix + "Unknown day '" + key + "' in " + basePath + ".");
                        continue;
                    }

                    if (!section.isInt(key)) {
                        Bukkit.getLogger().warning(logPrefix + "Expected numeric slot for day '" + key + "' in " + basePath + ".");
                        continue;
                    }

                    int slot = section.getInt(key);
                    if (isValidSlot(slot, size)) {
                        slots.put(day, slot);
                    } else {
                        Bukkit.getLogger().warning(logPrefix + "Invalid slot '" + slot + "' for day '" + key + "' in " + basePath + ". Keeping default.");
                    }
                }
            }

            return slots;
        }

        private static Map<DayOfWeek, Integer> buildDefaultDaySlotMap(int size) {
            List<Integer> defaults = computeDefaultDaySlots(size);
            Map<DayOfWeek, Integer> map = new EnumMap<>(DayOfWeek.class);
            for (int i = 0; i < DAYS.length && i < defaults.size(); i++) {
                map.put(DAYS[i], defaults.get(i));
            }
            return map;
        }

        private static List<Integer> computeDefaultDaySlots(int size) {
            int columns = 9;
            int rows = Math.max(1, size / columns);
            int rowIndex = rows >= 2 ? 1 : 0;
            int rowStart = rowIndex * columns + 1;
            int availableColumns = Math.min(columns, size - rowStart + 1);
            int margin = Math.max(0, (availableColumns - DAYS.length) / 2);
            int start = rowStart + margin;

            List<Integer> slots = new ArrayList<>(DAYS.length);
            for (int i = 0; i < DAYS.length; i++) {
                int slot = start + i;
                if (!isValidSlot(slot, size)) {
                    slot = Math.min(size, slot);
                }
                slots.add(slot);
            }

            return slots;
        }

        private static boolean isValidSlot(int slot, int size) {
            return slot >= 1 && slot <= size;
        }

        private static String getString(ConfigYML config, String path, String defaultValue) {
            return config.contains(path) ? config.getString(path) : CC.t(defaultValue);
        }

        private static List<String> getStringList(ConfigYML config, String path, List<String> defaultValue) {
            if (!config.contains(path)) {
                return new ArrayList<>(defaultValue);
            }

            List<String> list = config.getStringList(path);
            if (list.isEmpty()) {
                return new ArrayList<>(defaultValue);
            }

            return list;
        }

        private static int getInt(ConfigYML config, String path, int defaultValue) {
            return config.contains(path) ? config.getInt(path) : defaultValue;
        }

        private static boolean getBoolean(ConfigYML config, String path, boolean defaultValue) {
            return config.contains(path) ? config.getBoolean(path) : defaultValue;
        }

        private static Material parseMaterial(String value, Material fallback, String logPrefix, String path) {
            if (value == null || value.trim().isEmpty()) {
                return fallback;
            }

            try {
                return Material.valueOf(value.trim().toUpperCase(Locale.ENGLISH));
            } catch (IllegalArgumentException ex) {
                Bukkit.getLogger().warning(logPrefix + "Unknown material '" + value + "' at " + path + ". Using " + fallback.name() + ".");
                return fallback;
            }
        }

        private static int coerceData(int data) {
            return Math.max(0, Math.min(15, data));
        }

        static final class StaticItem {
            private static final Material DEFAULT_MATERIAL = Material.BOOK_AND_QUILL;

            private final int slot;
            private final Material material;
            private final int data;
            private final String displayName;
            private final List<String> lore;

            StaticItem(int slot, Material material, int data, String displayName, List<String> lore) {
                this.slot = slot;
                this.material = material;
                this.data = data;
                this.displayName = displayName;
                this.lore = Collections.unmodifiableList(new ArrayList<>(lore));
            }

            static StaticItem fromSection(ConfigurationSection section, int menuSize, String logPath) {
                int slot = section.getInt("SLOT", -1);
                if (!isValidSlot(slot, menuSize)) {
                    Bukkit.getLogger().warning(logPath + ".SLOT is missing or invalid. Skipping static item.");
                    return null;
                }

                Material material = parseMaterial(section.getString("MATERIAL"), DEFAULT_MATERIAL, logPath, logPath + ".MATERIAL");
                int data = section.contains("DATA") ? coerceData(section.getInt("DATA")) : 0;
                String displayName = section.getString("DISPLAY_NAME");
                List<String> lore = section.contains("LORE") ? section.getStringList("LORE") : Collections.emptyList();

                return new StaticItem(slot, material, data, displayName, lore);
            }

            static StaticItem defaultInfoItem() {
                return new StaticItem(5, DEFAULT_MATERIAL, 0, "&4&lEvents Schedule", Collections.singletonList("&7Check the weekly events."));
            }

            int getSlot() {
                return slot;
            }

            Material getMaterial() {
                return material;
            }

            int getData() {
                return data;
            }

            String getDisplayName() {
                return displayName;
            }

            List<String> getLore() {
                return lore;
            }
        }

        static final class FillerSettings {
            private final boolean enabled;
            private final Material material;
            private final int data;
            private final String name;
            private final List<String> lore;

            FillerSettings(boolean enabled, Material material, int data, String name, List<String> lore) {
                this.enabled = enabled;
                this.material = material;
                this.data = data;
                this.name = name;
                this.lore = Collections.unmodifiableList(new ArrayList<>(lore));
            }

            static FillerSettings fromConfig(ConfigYML config, String path, String logPrefix) {
                boolean enabled = getBoolean(config, path + ".ENABLED", true);
                Material material = parseMaterial(config.contains(path + ".MATERIAL") ? config.getString(path + ".MATERIAL") : null,
                        Material.STAINED_GLASS_PANE, logPrefix, path + ".MATERIAL");
                int data = config.contains(path + ".DATA") ? coerceData(config.getInt(path + ".DATA")) : 7;
                String name = getString(config, path + ".NAME", " ");
                List<String> lore = getStringList(config, path + ".LORE", Collections.emptyList());

                return new FillerSettings(enabled, material, data, name, lore);
            }

            static FillerSettings defaultSettings() {
                return new FillerSettings(true, Material.STAINED_GLASS_PANE, 7, " ", Collections.emptyList());
            }

            public boolean isEnabled() {
                return enabled;
            }

            public Material getMaterial() {
                return material;
            }

            public int getData() {
                return data;
            }

            public String getName() {
                return name;
            }

            public List<String> getLore() {
                return lore;
            }
        }

        static final class DayItemSettings {
            private static final Material DEFAULT_DAY_MATERIAL = Material.PAPER;
            private static final Material DEFAULT_TODAY_MATERIAL = Material.EMERALD;
            private static final Material DEFAULT_PAST_MATERIAL = Material.PAPER;

            private final String displayName;
            private final List<String> lore;
            private final Material material;
            private final int data;
            private final Material todayMaterial;
            private final int todayData;
            private final Material pastMaterial;
            private final int pastData;
            private final Integer slotOverride;

            DayItemSettings(String displayName,
                            List<String> lore,
                            Material material,
                            int data,
                            Material todayMaterial,
                            int todayData,
                            Material pastMaterial,
                            int pastData,
                            Integer slotOverride) {
                this.displayName = displayName;
                this.lore = Collections.unmodifiableList(new ArrayList<>(lore));
                this.material = material;
                this.data = data;
                this.todayMaterial = todayMaterial;
                this.todayData = todayData;
                this.pastMaterial = pastMaterial;
                this.pastData = pastData;
                this.slotOverride = slotOverride;
            }

            static DayItemSettings defaultSettings() {
                return new DayItemSettings(null, Collections.emptyList(), DEFAULT_DAY_MATERIAL, 0, DEFAULT_TODAY_MATERIAL, 0, DEFAULT_PAST_MATERIAL, 0, null);
            }

            static DayItemSettings fromConfig(ConfigYML config,
                                              String path,
                                              DayItemSettings fallback,
                                              int menuSize,
                                              String logPrefix) {
                String displayName = fallback.displayName;
                if (config.contains(path + ".DISPLAY_NAME")) {
                    displayName = config.getString(path + ".DISPLAY_NAME");
                }

                List<String> lore = fallback.lore;
                if (config.contains(path + ".LORE")) {
                    List<String> customLore = config.getStringList(path + ".LORE");
                    lore = customLore.isEmpty() ? Collections.emptyList() : customLore;
                }

                Material material = fallback.material;
                if (config.contains(path + ".MATERIAL")) {
                    material = parseMaterial(config.getString(path + ".MATERIAL"), fallback.material, logPrefix, path + ".MATERIAL");
                }

                int data = fallback.data;
                if (config.contains(path + ".DATA")) {
                    data = coerceData(config.getInt(path + ".DATA"));
                }

                Material todayMaterial = fallback.todayMaterial;
                boolean todayMaterialProvided = false;
                if (config.contains(path + ".TODAY_MATERIAL")) {
                    todayMaterial = parseMaterial(config.getString(path + ".TODAY_MATERIAL"), fallback.todayMaterial, logPrefix, path + ".TODAY_MATERIAL");
                    todayMaterialProvided = true;
                }

                int todayData = fallback.todayData;
                boolean todayDataProvided = false;
                if (config.contains(path + ".TODAY_DATA")) {
                    todayData = coerceData(config.getInt(path + ".TODAY_DATA"));
                    todayDataProvided = true;
                }

                if (!todayDataProvided && todayMaterialProvided && todayMaterial == material) {
                    todayData = data;
                }

                Material pastMaterial = fallback.pastMaterial;
                if (config.contains(path + ".PAST_MATERIAL")) {
                    pastMaterial = parseMaterial(config.getString(path + ".PAST_MATERIAL"), fallback.pastMaterial, logPrefix, path + ".PAST_MATERIAL");
                }

                int pastData = fallback.pastData;
                boolean pastDataProvided = false;
                if (config.contains(path + ".PAST_DATA")) {
                    pastData = coerceData(config.getInt(path + ".PAST_DATA"));
                    pastDataProvided = true;
                }

                if (!pastDataProvided && pastMaterial == material) {
                    pastData = data;
                }

                Integer slotOverride = fallback.slotOverride;
                if (config.contains(path + ".SLOT")) {
                    int slot = config.getInt(path + ".SLOT");
                    if (isValidSlot(slot, menuSize)) {
                        slotOverride = slot;
                    } else {
                        Bukkit.getLogger().warning(logPrefix + "Invalid slot '" + slot + "' at " + path + ".SLOT. Keeping previous value.");
                    }
                }

                return new DayItemSettings(displayName, lore, material, data, todayMaterial, todayData, pastMaterial, pastData, slotOverride);
            }

            public Optional<String> getDisplayName() {
                return Optional.ofNullable(displayName);
            }

            public List<String> getLore() {
                return lore;
            }

            public boolean hasLore() {
                return !lore.isEmpty();
            }

            public Material getMaterial(boolean today) {
                return getMaterial(today ? VisualState.TODAY : VisualState.FUTURE);
            }

            public int getData(boolean today) {
                return getData(today ? VisualState.TODAY : VisualState.FUTURE);
            }

            public Material getMaterial(VisualState state) {
                switch (state) {
                    case TODAY:
                        return todayMaterial;
                    case PAST:
                        return pastMaterial;
                    default:
                        return material;
                }
            }

            public int getData(VisualState state) {
                switch (state) {
                    case TODAY:
                        return todayData;
                    case PAST:
                        return pastData;
                    default:
                        return data;
                }
            }

            public OptionalInt getSlotOverride() {
                return slotOverride == null ? OptionalInt.empty() : OptionalInt.of(slotOverride);
            }

            public enum VisualState {
                FUTURE,
                TODAY,
                PAST
            }
        }
    }

    static final class DayItemSettings {
        private static final Material DEFAULT_DAY_MATERIAL = Material.PAPER;
        private static final Material DEFAULT_TODAY_MATERIAL = Material.EMERALD;
        private static final Material DEFAULT_PAST_MATERIAL = Material.PAPER;

        private final String displayName;
        private final List<String> lore;
        private final Material material;
        private final int data;
        private final Material todayMaterial;
        private final int todayData;
        private final Material pastMaterial;
        private final int pastData;
        private final Integer slotOverride;

        DayItemSettings(String displayName,
                        List<String> lore,
                        Material material,
                        int data,
                        Material todayMaterial,
                        int todayData,
                        Material pastMaterial,
                        int pastData,
                        Integer slotOverride) {
            this.displayName = displayName;
            this.lore = Collections.unmodifiableList(new ArrayList<>(lore));
            this.material = material;
            this.data = data;
            this.todayMaterial = todayMaterial;
            this.todayData = todayData;
            this.pastMaterial = pastMaterial;
            this.pastData = pastData;
            this.slotOverride = slotOverride;
        }

        static DayItemSettings defaultSettings() {
            return new DayItemSettings(null, Collections.emptyList(), DEFAULT_DAY_MATERIAL, 0, DEFAULT_TODAY_MATERIAL, 0, DEFAULT_PAST_MATERIAL, 0, null);
        }

        static DayItemSettings fromConfig(ConfigYML config,
                                          String path,
                                          DayItemSettings fallback,
                                          int menuSize,
                                          String logPrefix) {
            String displayName = fallback.displayName;
            if (config.contains(path + ".DISPLAY_NAME")) {
                displayName = config.getString(path + ".DISPLAY_NAME");
            }

            List<String> lore = fallback.lore;
            if (config.contains(path + ".LORE")) {
                List<String> customLore = config.getStringList(path + ".LORE");
                lore = customLore.isEmpty() ? Collections.emptyList() : customLore;
            }

            Material material = fallback.material;
            if (config.contains(path + ".MATERIAL")) {
                material = MenuSettings.parseMaterial(config.getString(path + ".MATERIAL"), fallback.material, logPrefix, path + ".MATERIAL");
            }

            int data = fallback.data;
            if (config.contains(path + ".DATA")) {
                data = MenuSettings.coerceData(config.getInt(path + ".DATA"));
            }

            Material todayMaterial = fallback.todayMaterial;
            boolean todayMaterialProvided = false;
            if (config.contains(path + ".TODAY_MATERIAL")) {
                todayMaterial = MenuSettings.parseMaterial(config.getString(path + ".TODAY_MATERIAL"), fallback.todayMaterial, logPrefix, path + ".TODAY_MATERIAL");
                todayMaterialProvided = true;
            }

            int todayData = fallback.todayData;
            boolean todayDataProvided = false;
            if (config.contains(path + ".TODAY_DATA")) {
                todayData = MenuSettings.coerceData(config.getInt(path + ".TODAY_DATA"));
                todayDataProvided = true;
            }

            if (!todayDataProvided && todayMaterialProvided && todayMaterial == material) {
                todayData = data;
            }

            Material pastMaterial = fallback.pastMaterial;
            if (config.contains(path + ".PAST_MATERIAL")) {
                pastMaterial = MenuSettings.parseMaterial(config.getString(path + ".PAST_MATERIAL"), fallback.pastMaterial, logPrefix, path + ".PAST_MATERIAL");
            }

            int pastData = fallback.pastData;
            boolean pastDataProvided = false;
            if (config.contains(path + ".PAST_DATA")) {
                pastData = MenuSettings.coerceData(config.getInt(path + ".PAST_DATA"));
                pastDataProvided = true;
            }

            if (!pastDataProvided && pastMaterial == material) {
                pastData = data;
            }

            Integer slotOverride = fallback.slotOverride;
            if (config.contains(path + ".SLOT")) {
                int slot = config.getInt(path + ".SLOT");
                if (MenuSettings.isValidSlot(slot, menuSize)) {
                    slotOverride = slot;
                } else {
                    Bukkit.getLogger().warning(logPrefix + "Invalid slot '" + slot + "' at " + path + ".SLOT. Keeping previous value.");
                }
            }

            return new DayItemSettings(displayName, lore, material, data, todayMaterial, todayData, pastMaterial, pastData, slotOverride);
        }

        public Optional<String> getDisplayName() {
            return Optional.ofNullable(displayName);
        }

        public List<String> getLore() {
            return lore;
        }

        public boolean hasLore() {
            return !lore.isEmpty();
        }

        public Material getMaterial(boolean today) {
            return getMaterial(today ? VisualState.TODAY : VisualState.FUTURE);
        }

        public int getData(boolean today) {
            return getData(today ? VisualState.TODAY : VisualState.FUTURE);
        }

        public Material getMaterial(VisualState state) {
            switch (state) {
                case TODAY:
                    return todayMaterial;
                case PAST:
                    return pastMaterial;
                default:
                    return material;
            }
        }

        public int getData(VisualState state) {
            switch (state) {
                case TODAY:
                    return todayData;
                case PAST:
                    return pastData;
                default:
                    return data;
            }
        }

        public OptionalInt getSlotOverride() {
            return slotOverride == null ? OptionalInt.empty() : OptionalInt.of(slotOverride);
        }

        public enum VisualState {
            FUTURE,
            TODAY,
            PAST
        }
    }


}









