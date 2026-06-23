package com.nickax.aFKZonePlus;

import com.nickax.aFKZonePlus.afk.AFKManager;
import com.nickax.aFKZonePlus.api.AFKZonePlusAPI;
import com.nickax.aFKZonePlus.command.AFKZonePlusCommands;
import com.nickax.aFKZonePlus.config.MainConfiguration;
import com.nickax.aFKZonePlus.currency.CurrencyService;
import com.nickax.aFKZonePlus.data.PlayerData;
import com.nickax.aFKZonePlus.hook.AFKZonePlusPlaceholder;
import com.nickax.aFKZonePlus.listener.AFKListener;
import com.nickax.aFKZonePlus.listener.PlayerDataListener;
import com.nickax.nexus.api.data.DataStore;
import com.nickax.nexus.api.data.DataStoreBuilder;
import com.nickax.nexus.api.data.KeyMapper;
import com.nickax.nexus.api.lang.Lang;
import com.nickax.nexus.bukkit.BukkitNexus;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * AFKZonePlus: a configurable, world-based AFK currency reward plugin built on Nexus,
 * with per-player localized messages loaded from the {@code lang/} folder.
 */
public final class AFKZonePlus extends JavaPlugin {

    private BukkitNexus nexus;
    private MainConfiguration mainConfiguration;
    private CurrencyService currencyService;
    private AFKManager afkManager;
    private Lang lang;
    private @Nullable AFKZonePlusPlaceholder placeholder;

    /**
     * Enables the plugin: resolves Nexus, loads config, the currency store and the
     * language bundles, then wires the AFK manager, listeners, commands, API and (if
     * present) the PlaceholderAPI expansion.
     */
    @Override
    public void onEnable() {
        nexus = BukkitNexus.get();

        mainConfiguration = new MainConfiguration(this, nexus, this::debug);
        mainConfiguration.load();
        lang = mainConfiguration.loadLang();
        debug("Enabling AFKZonePlus (default locale=" + mainConfiguration.getDefaultLanguage() + ")");

        DataStoreBuilder<UUID, PlayerData> builder = nexus.data().<UUID, PlayerData>store("afkzoneplus_players", PlayerData.class).key(KeyMapper.uuid());
        mainConfiguration.applyStorage(builder);
        builder.writePolicy(mainConfiguration.getWritePolicy());
        DataStore<UUID, PlayerData> store = builder.build();
        debug("Currency store built");

        currencyService = new CurrencyService(store, this::debug);
        AFKZonePlusAPI.init(currencyService);

        afkManager = new AFKManager(getLogger(), this::debug, nexus.scheduler(), nexus.messages(), lang, currencyService, mainConfiguration.afkSettings());

        Bukkit.getOnlinePlayers().forEach(player -> {
            currencyService.load(player.getUniqueId());
            if (afkManager.isEligible(player)) {
                afkManager.startTask(player);
            }
        });
        debug("Seeded " + Bukkit.getOnlinePlayers().size() + " online player(s)");

        nexus.listeners().register(this, new PlayerDataListener(currencyService, this::debug));
        nexus.listeners().register(this, new AFKListener(afkManager, this::debug));

        nexus.commands().register(this,
                AFKZonePlusCommands.reloadCommand(nexus, () -> lang, mainConfiguration::getFormat, this::reload)
        );
        nexus.commands().register(this,
                AFKZonePlusCommands.currencyCommand(nexus, currencyService, () -> lang, mainConfiguration::getFormat, mainConfiguration.getCurrencyId())
        );
        debug("Registered listeners and commands");

        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            getLogger().info("Hooked into PlaceholderAPI!");
            placeholder = new AFKZonePlusPlaceholder(currencyService);
            placeholder.register();
            debug("PlaceholderAPI expansion registered");
        }
    }

    /**
     * Disables the plugin: unregisters its own listeners, commands and PlaceholderAPI
     * expansion, cancels all reward tasks, and saves online players' data. Only this
     * plugin's listeners and commands are removed, so a PlugMan-style unload/reload leaves
     * no stale or duplicate handlers and does not touch other plugins.
     */
    @Override
    public void onDisable() {
        debug("Disabling AFKZonePlus");

        if (nexus != null) {
            nexus.commands().unregister(this);
            nexus.listeners().unregister(this);
        }

        if (placeholder != null) {
            placeholder.unregister();
        }

        if (afkManager != null) {
            afkManager.stopAll();
        }

        if (currencyService != null) {
            debug("Saving data for " + Bukkit.getOnlinePlayers().size() + " online player(s)");
            Bukkit.getOnlinePlayers().forEach(player -> currencyService.save(player.getUniqueId()).join());
        }
    }

    /**
     * Reloads configuration and language bundles, then re-applies AFK settings to the
     * running manager (which restarts tasks for eligible online players). The manager
     * instance is preserved so the registered listener keeps a valid reference, and the
     * commands read the new lang/format through suppliers.
     */
    public void reload() {
        getLogger().info("Reloading AFKZonePlus...");
        mainConfiguration.reload();
        lang = mainConfiguration.loadLang();
        afkManager.reload(mainConfiguration.afkSettings(), lang);
        debug("Reload complete");
    }

    /**
     * Logs a message at INFO level when debug mode is enabled, no-op otherwise. Centralised
     * here so every component reports through {@code this::debug}: the gate is read live from
     * config, so toggling {@code debug} and running {@code /afkzoneplus reload} takes effect
     * immediately. Safe to call before the configuration has loaded (treated as disabled).
     *
     * @param message the debug message
     */
    public void debug(String message) {
        if (mainConfiguration != null && mainConfiguration.isDebug()) {
            getLogger().info("[debug] " + message);
        }
    }
}
