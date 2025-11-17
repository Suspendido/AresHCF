package me.keano.azurite.modules.scheduler.event;

import me.keano.azurite.modules.framework.menu.Menu;
import me.keano.azurite.modules.framework.menu.MenuManager;
import me.keano.azurite.modules.framework.menu.button.Button;
import me.keano.azurite.utils.CC;
import me.keano.azurite.utils.Formatter;
import me.keano.azurite.utils.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 9/22/2025
 * Project: Ares
 *
 */

public class EventScheduleMenu extends Menu {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DayOfWeek[] DAYS = {
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
            DayOfWeek.SATURDAY,
            DayOfWeek.SUNDAY
    };

    private final EventScheduleManager eventScheduleManager;
    private final EventScheduleSettings.MenuSettings menuSettings;
    private final Map<DayOfWeek, List<EventScheduleSettings.EventTemplate>> cachedEvents;

    public EventScheduleMenu(MenuManager manager, Player player, EventScheduleManager eventScheduleManager) {
        super(manager, player, eventScheduleManager.getMenuSettings().getTitle(), eventScheduleManager.getMenuSettings().getSize(), false);
        this.eventScheduleManager = eventScheduleManager;
        this.menuSettings = eventScheduleManager.getMenuSettings();
        this.cachedEvents = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : DAYS) {
            cachedEvents.put(day, new ArrayList<>(eventScheduleManager.getEventsForDay(day)));
        }

        EventScheduleSettings.MenuSettings.FillerSettings fillerSettings = menuSettings.getFillerSettings();
        boolean fillerEnabled = fillerSettings.isEnabled();
        setFillEnabled(fillerEnabled);
        if (fillerEnabled) {
            ItemBuilder fillerBuilder = new ItemBuilder(fillerSettings.getMaterial());
            int fillerData = fillerSettings.getData();
            if (fillerData != 0) {
                fillerBuilder.data(getManager(), fillerData);
            }
            String fillerName = fillerSettings.getName();
            fillerBuilder.setName((fillerName == null || fillerName.isEmpty()) ? " " : fillerName);
            List<String> fillerLore = fillerSettings.getLore();
            if (!fillerLore.isEmpty()) {
                fillerBuilder.setLore(new ArrayList<>(fillerLore));
            }
            setFiller(fillerBuilder.toItemStack());
        }
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        Map<Integer, Button> buttons = new LinkedHashMap<>();
        ZonedDateTime now = ZonedDateTime.now(eventScheduleManager.getZoneId());
        DayOfWeek today = now.getDayOfWeek();

        for (EventScheduleSettings.MenuSettings.StaticItem item : menuSettings.getStaticItems()) {
            int slot = item.getSlot();
            if (!isWithinBounds(slot) || buttons.containsKey(slot)) {
                continue;
            }
            buttons.put(slot, createStaticButton(item));
        }

        for (DayOfWeek day : DAYS) {
            int slot = menuSettings.getDaySlot(day);
            if (!isWithinBounds(slot) || buttons.containsKey(slot)) {
                continue;
            }
            List<EventScheduleSettings.EventTemplate> events = cachedEvents.getOrDefault(day, Collections.emptyList());
            EventScheduleSettings.MenuSettings.DayItemSettings.VisualState state = resolveVisualState(now, day);
            buttons.put(slot, createDayButton(player, day, state, events, now));
        }

        return buttons;
    }

    private Button createStaticButton(EventScheduleSettings.MenuSettings.StaticItem item) {
        ItemBuilder builder = new ItemBuilder(item.getMaterial());
        int dataValue = item.getData();
        if (dataValue != 0) {
            builder.data(getManager(), dataValue);
        }
        String displayName = item.getDisplayName();
        if (displayName != null && !displayName.isEmpty()) {
            builder.setName(displayName);
        }
        List<String> lore = item.getLore();
        if (!lore.isEmpty()) {
            builder.setLore(new ArrayList<>(lore));
        }
        ItemStack itemStack = builder.toItemStack();

        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                Player holder = (Player) e.getWhoClicked();
                holder.playSound(holder.getLocation(), Sound.CLICK, 1.0F, 1.0F);
            }

            @Override
            public ItemStack getItemStack() {
                return itemStack;
            }
        };
    }

    private Button createDayButton(Player player,
                                   DayOfWeek day,
                                   EventScheduleSettings.MenuSettings.DayItemSettings.VisualState state,
                                   List<EventScheduleSettings.EventTemplate> events,
                                   ZonedDateTime referenceTime) {
        EventScheduleSettings.MenuSettings.DayItemSettings daySettings = menuSettings.getDayItemSettings(day);
        ItemBuilder builder;
        Material material = daySettings.getMaterial(state);
        if (material == null) {
            material = Material.WOOL;
        }

        builder = new ItemBuilder(material);
        int dataValue = daySettings.getData(state);
        if (dataValue != 0) {
            builder.data(getManager(), dataValue);
        }

        String displayName = daySettings.getDisplayName().orElse("&d" + eventScheduleManager.formatDayName(day));
        builder.setName(displayName);

        List<String> lore = buildLore(daySettings, events);
        if (!lore.isEmpty()) {
            builder.setLore(lore);
        }
        ItemStack itemStack = builder.toItemStack();

        return new Button() {
            @Override
            public void onClick(InventoryClickEvent e) {
                e.setCancelled(true);
                boolean today = state == EventScheduleSettings.MenuSettings.DayItemSettings.VisualState.TODAY;
                player.playSound(player.getLocation(), Sound.CLICK, 1.0F, today ? 1.2F : 1.0F);
                player.closeInventory();
                sendDayCountdown(player, day, events);
            }

            @Override
            public ItemStack getItemStack() {
                return itemStack;
            }
        };
    }

    private EventScheduleSettings.MenuSettings.DayItemSettings.VisualState resolveVisualState(ZonedDateTime now,
                                                                                             DayOfWeek target) {
        DayOfWeek today = now.getDayOfWeek();
        if (target == today) {
            return EventScheduleSettings.MenuSettings.DayItemSettings.VisualState.TODAY;
        }

        return EventScheduleSettings.MenuSettings.DayItemSettings.VisualState.FUTURE;
    }

    private List<String> buildLore(EventScheduleSettings.MenuSettings.DayItemSettings customSettings,
                                   List<EventScheduleSettings.EventTemplate> events) {
        List<String> dynamicLines = buildEventLines(events);
        List<String> lore = new ArrayList<>();
        boolean injected = false;

        if (customSettings != null && customSettings.hasLore()) {
            for (String line : customSettings.getLore()) {
                if ("%event_lines%".equalsIgnoreCase(line.trim())) {
                    lore.addAll(dynamicLines);
                    injected = true;
                } else {
                    lore.add(line);
                }
            }
        }

        if (!injected) {
            lore.addAll(dynamicLines);
        }

        return lore;
    }

    private List<String> buildEventLines(List<EventScheduleSettings.EventTemplate> events) {
        List<String> lines = new ArrayList<>();
        if (events.isEmpty()) {
            lines.addAll(menuSettings.getEmptyLore());
            return lines;
        }

        for (EventScheduleSettings.EventTemplate event : events) {
            String time = TIME_FORMAT.format(event.getTime());
            lines.add("&7" + time + " &f" + event.getName());
            for (String descriptionLine : event.getDescription()) {
                lines.add("&8" + descriptionLine);
            }
        }
        return lines;
    }


    private void sendDayCountdown(Player player, DayOfWeek day, List<EventScheduleSettings.EventTemplate> events) {
        String m = getEventsScheduleConfig().getString("MESSAGES.NO_EVENT");
        player.sendMessage(CC.t(m.replace("%day%", eventScheduleManager.formatDayName(day))));
        if (events.isEmpty()) {
            for (String line : menuSettings.getEmptyLore()) {
                player.sendMessage(CC.t(" &7" + line));
            }
            return;
        }

        ZonedDateTime now = ZonedDateTime.now(eventScheduleManager.getZoneId());
        for (EventScheduleSettings.EventTemplate event : events) {
            ZonedDateTime next = now.with(TemporalAdjusters.nextOrSame(event.getDay()))
                    .withHour(event.getTime().getHour())
                    .withMinute(event.getTime().getMinute())
                    .withSecond(0)
                    .withNano(0);
            if (next.isBefore(now)) {
                next = next.plusWeeks(1);
            }

            long millis = Duration.between(now, next).toMillis();
            String formatted = Formatter.formatSchedule(millis);
            String msg = getEventsScheduleConfig().getString("MESSAGES.LEFT");
            String formattedName = event.getName().replace("%left%", formatted);
            player.sendMessage(CC.t(msg.replace("%event%", formattedName).replace("%left%", formatted)));
        }
    }

    private boolean isWithinBounds(int slot) {
        return slot >= 1 && slot <= getSize();
    }
}
