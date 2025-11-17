package me.keano.azurite.modules.scheduler.event;

import org.bukkit.Bukkit;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 9/22/2025
 * Project: Ares
 *
 */

public final class EventSchedule {

    private final EventScheduleSettings.EventTemplate template;
    private final long scheduledTime;

    EventSchedule(EventScheduleSettings.EventTemplate template, long scheduledTime) {
        this.template = Objects.requireNonNull(template, "template");
        this.scheduledTime = scheduledTime;
    }

    public EventScheduleSettings.EventTemplate getTemplate() {
        return template;
    }

    public long getScheduledTime() {
        return scheduledTime;
    }

    public String getName() {
        return template.getName();
    }

    public List<String> getCommands() {
        return template.getCommands();
    }

    EventSchedule nextOccurrence(ZoneId zoneId) {
        ZonedDateTime next = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(scheduledTime), zoneId).plusWeeks(1).truncatedTo(ChronoUnit.MINUTES);
        return new EventSchedule(template, next.toInstant().toEpochMilli());
    }

    void execute() {
        Bukkit.getLogger().info(EventScheduleManager.LOG_PREFIX + "Executing event '" + template.getName() + "'.");
        for (String command : getCommands()) {
            String trimmed = command.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), trimmed);
        }
    }

    List<String> getDescription() {
        return Collections.unmodifiableList(template.getDescription());
    }
}
