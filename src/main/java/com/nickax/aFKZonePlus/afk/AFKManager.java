package com.nickax.aFKZonePlus.afk;

import com.nickax.aFKZonePlus.currency.CurrencyService;
import com.nickax.nexus.api.lang.Lang;
import com.nickax.nexus.api.lang.Placeholder;
import com.nickax.nexus.api.schedule.ScheduledTask;
import com.nickax.nexus.bukkit.schedule.BukkitScheduler;
import com.nickax.nexus.bukkit.text.Messages;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Runs a per-player reward loop on the player's own thread — the entity scheduler, which
 * is the main thread on Spigot/Paper and the player's region thread on Folia. While a
 * player's task is active the counter decrements each second; at zero it grants currency
 * and (only inside an AFK world) shows the reward action bar and sound. Outside AFK
 * worlds VIP players accrue currency silently.
 *
 * <p>The reward is persisted asynchronously by the data store, but every player-facing
 * effect (action bar, sound, world lookup) runs on the player's thread so it is safe on
 * Folia, which forbids touching an entity from another region's thread. A plain async
 * timer would silently fail (or throw) there, which is why the entity scheduler is used.
 */
public class AFKManager {

    private final Logger logger;
    private final Consumer<String> debug;
    private final BukkitScheduler scheduler;
    private final Messages messages;
    private final CurrencyService currency;
    private AFKSettings settings;
    private Lang lang;

    private final Map<UUID, ScheduledTask> tasks = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> counters = new ConcurrentHashMap<>();

    /**
     * Creates the manager.
     *
     * @param logger    the plugin logger for error output
     * @param debug     the centralized debug sink (no-op when debug mode is off)
     * @param scheduler the Nexus Bukkit scheduler used to register the per-player timer
     * @param messages  the Nexus messages service used to send action-bar feedback
     * @param lang      the localized message bundles for the action-bar text
     * @param currency  the currency service that persists and mirrors balances
     * @param settings  the initial reward settings snapshot
     */
    public AFKManager(Logger logger, Consumer<String> debug, BukkitScheduler scheduler, Messages messages, Lang lang, CurrencyService currency, AFKSettings settings) {
        this.logger = logger;
        this.debug = debug;
        this.scheduler = scheduler;
        this.messages = messages;
        this.lang = lang;
        this.currency = currency;
        this.settings = settings;
    }

    /**
     * Returns whether the player is eligible to run a reward task (in an AFK world or VIP).
     *
     * @param player the player to check
     * @return {@code true} if the player is in an AFK world or holds the VIP permission
     */
    public boolean isEligible(Player player) {
        return isInAfkWorld(player) || player.hasPermission(settings.vipPermission());
    }

    /**
     * Returns whether the player is currently inside one of the configured AFK worlds.
     *
     * @param player the player to check
     * @return {@code true} if the player's world is listed in the settings
     */
    public boolean isInAfkWorld(Player player) {
        return settings.worlds().contains(player.getWorld().getName());
    }

    /**
     * Starts (or restarts) the reward task for a player on the player's own thread,
     * resetting the counter to the configured reward interval. Any existing task for the
     * player is cancelled first.
     *
     * @param player the player whose task should start
     */
    public void startTask(Player player) {
        UUID uuid = player.getUniqueId();
        stopTask(uuid);
        counters.put(uuid, settings.rewardInterval());
        ScheduledTask task = scheduler.entityTimer(player, Duration.ofSeconds(1), Duration.ofSeconds(1), () -> tick(uuid));
        tasks.put(uuid, task);
        debug.accept("startTask " + player.getName() + " world=" + player.getWorld().getName()
                + " interval=" + settings.rewardInterval()
                + " scheduler=" + scheduler.getClass().getSimpleName()
                + " taskCancelled=" + task.isCancelled());
    }

    /**
     * Stops and removes the reward task and counter for a player.
     *
     * @param uuid the unique id of the player whose task should stop
     */
    public void stopTask(UUID uuid) {
        ScheduledTask task = tasks.remove(uuid);
        if (task != null) {
            task.cancel();
            debug.accept("stopTask " + uuid);
        }
        counters.remove(uuid);
    }

    /**
     * Cancels all running reward tasks and clears all counters (called on plugin disable).
     */
    public void stopAll() {
        tasks.values().forEach(ScheduledTask::cancel);
        tasks.clear();
        counters.clear();
    }

    /**
     * Applies new settings, stops all running tasks, and restarts tasks for every
     * currently online eligible player. Called on plugin reload.
     *
     * @param settings the new reward settings snapshot
     * @param lang     the freshly loaded localized message bundles
     */
    public void reload(AFKSettings settings, Lang lang) {
        stopAll();
        this.settings = settings;
        this.lang = lang;
        Bukkit.getOnlinePlayers().forEach(player -> {
            if (isEligible(player)) {
                startTask(player);
            }
        });
    }

    /**
     * Runs one tick for a player (on the player's thread): decrements the counter and
     * rewards at zero, or shows the countdown action bar when inside an AFK world.
     * Offline players are removed. Currency is granted asynchronously; the action bar and
     * sound are shown immediately on this thread.
     *
     * @param uuid the unique id of the player to tick
     */
    public void tick(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        if (player == null || !player.isOnline()) {
            stopTask(uuid);
            return;
        }

        boolean inWorld = isInAfkWorld(player);
        int remaining = counters.merge(uuid, -1, Integer::sum);
        debug.accept("tick " + player.getName() + " remaining=" + remaining + " inWorld=" + inWorld);

        if (remaining > 0) {
            if (inWorld) {
                messages.sendActionBar(player, lang, settings.format(), "currency-countdown-timer",
                        Placeholder.of("time_remaining", remaining));
            }
            return;
        }

        counters.put(uuid, settings.rewardInterval());
        debug.accept("reward " + player.getName() + " +" + settings.rewardAmount());
        currency.add(uuid, settings.rewardAmount()).exceptionally(throwable -> {
            logger.log(Level.WARNING, "Failed to grant AFK reward to " + uuid, throwable);
            return null;
        });

        if (!inWorld) {
            return;
        }

        messages.sendActionBar(player, lang, settings.format(), "currency-earned",
                Placeholder.of("amount", settings.rewardAmount()));

        if (settings.soundEnabled() && settings.sound() != null) {
            player.playSound(player, settings.sound(), settings.soundVolume(), settings.soundPitch());
        }
    }
}
