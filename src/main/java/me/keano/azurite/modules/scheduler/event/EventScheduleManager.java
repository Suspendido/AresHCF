package me.keano.azurite.modules.scheduler.event;

import lombok.Getter;
import me.keano.azurite.HCF;
import me.keano.azurite.modules.framework.Manager;
import me.keano.azurite.utils.Tasks;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 9/22/2025
 * Project: Ares
 *
 */

@Getter
public class EventScheduleManager extends Manager {

    static final String LOG_PREFIX = "[EventSchedule] ";
    private static final long TICK_INTERVAL = 20L;

    private final PriorityQueue<EventSchedule> queue = new PriorityQueue<>(Comparator.comparingLong(EventSchedule::getScheduledTime));

    private EventScheduleSettings settings = EventScheduleSettings.empty();
    private ZoneId zoneId = ZoneId.systemDefault();
    private Duration tolerance = Duration.ofSeconds(30);
    private EventSchedule nextEvent;

    public EventScheduleManager(HCF instance) {
        super(instance);
        reload();
        Tasks.executeScheduled(this, TICK_INTERVAL, this::tick);
    }

    @Override
    public void reload() {
        queue.clear();
        settings = EventScheduleSettings.load(getInstance().getConfigsObject().getEventsScheduleConfig(), LOG_PREFIX);
        zoneId = settings.getZoneId();
        tolerance = settings.getTolerance();

        populateQueue();
        updateNextEvent();
    }

    private void populateQueue() {
        ZonedDateTime now = ZonedDateTime.now(zoneId);
        for (Map.Entry<DayOfWeek, List<EventScheduleSettings.EventTemplate>> entry : settings.getEventsByDay().entrySet()) {
            for (EventScheduleSettings.EventTemplate template : entry.getValue()) {
                EventSchedule schedule = settings.createSchedule(template, now);
                queue.add(schedule);
            }
        }
    }

    private void tick() {
        runDueEvents();
        updateNextEvent();
    }

    private void runDueEvents() {
        if (queue.isEmpty()) {
            return;
        }

        long now = System.currentTimeMillis();
        long toleranceMillis = tolerance.toMillis();

        while (true) {
            EventSchedule schedule = queue.peek();
            if (schedule == null) {
                return;
            }

            long diff = schedule.getScheduledTime() - now;
            if (diff > toleranceMillis) {
                return;
            }

            queue.poll();
            schedule.execute();
            enqueueNext(schedule);
        }
    }

    private void enqueueNext(EventSchedule schedule) {
        EventSchedule next = schedule.nextOccurrence(zoneId);
        queue.add(next);
    }

    private void updateNextEvent() {
        nextEvent = queue.peek();
    }

    public List<EventScheduleSettings.EventTemplate> getEventsForDay(DayOfWeek day) {
        return settings.getEvents(day);
    }

    public EventScheduleSettings.MenuSettings getMenuSettings() {
        return settings.getMenuSettings();
    }

    public String getNoEventName() {
        return settings.getNoEventName();
    }

    public String getNoEventTime() {
        return settings.getNoEventTime();
    }

    public String formatDayName(DayOfWeek day) {
        switch (day) {
            case MONDAY:
                return "Monday";
            case TUESDAY:
                return "Tuesday";
            case WEDNESDAY:
                return "Wednesday";
            case THURSDAY:
                return "Thursday";
            case FRIDAY:
                return "Friday";
            case SATURDAY:
                return "Saturday";
            case SUNDAY:
                return "Sunday";
            default:
                return day.name();
        }
    }
}
