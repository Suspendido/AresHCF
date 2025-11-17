package me.keano.azurite.utils.extra;

import lombok.Getter;
import me.keano.azurite.modules.framework.Manager;
import me.keano.azurite.modules.framework.Module;
import me.keano.azurite.utils.Formatter;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Getter
public class Cooldown extends Module<Manager> {

    private final Map<UUID, Long> cooldowns;
    private final String identifier;

    public Cooldown(Manager manager) {
        super(manager);
        this.cooldowns = new ConcurrentHashMap<>();
        this.identifier = this.deriveIdentifier(manager);
        getInstance().getCooldowns().add(this);
    }

    public void clean() {
        cooldowns.values().removeIf(next -> next - System.currentTimeMillis() < 0L);
    }

    public void applyCooldown(Player player, int seconds) {
        cooldowns.put(player.getUniqueId(), System.currentTimeMillis() + (seconds * 1000L));
    }

    public void applyCooldownTicks(Player player, int ticks) {
        cooldowns.put(player.getUniqueId(), System.currentTimeMillis() + ticks);
    }

    public boolean hasCooldown(Player player) {
        return cooldowns.containsKey(player.getUniqueId()) && (cooldowns.get(player.getUniqueId()) >= System.currentTimeMillis());
    }

    public void removeCooldown(Player player) {
        cooldowns.remove(player.getUniqueId());
    }

    public String getRemaining(Player player) {
        long l = this.cooldowns.get(player.getUniqueId()) - System.currentTimeMillis();
        return Formatter.getRemaining(l, true);
    }

    public String getRemainingActionBar(Player player) {
        long l = this.cooldowns.get(player.getUniqueId()) - System.currentTimeMillis();
        return Formatter.getRemaining(l, false);
    }

    public String getRemainingOld(Player player) {
        long l = this.cooldowns.get(player.getUniqueId()) - System.currentTimeMillis();
        return Formatter.getRemaining(l, !getConfig().getBoolean("TIMERS_COOLDOWN.OLD_TIMER_FORMAT"));
    }

    private String deriveIdentifier(Manager manager) {
        StackTraceElement[] stackTrace = Thread.currentThread().getStackTrace();

        for (StackTraceElement element : stackTrace) {
            String className = element.getClassName();

            if (className.equals(Cooldown.class.getName())) continue;
            if (className.equals(Module.class.getName())) continue;
            if (className.startsWith("java.lang.Thread")) continue;

            return className + "#" + element.getMethodName() + ":" + element.getLineNumber();
        }

        return manager.getClass().getName() + "@" + System.identityHashCode(this);
    }
}
