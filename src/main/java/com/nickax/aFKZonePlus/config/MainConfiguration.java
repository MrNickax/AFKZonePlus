package com.nickax.aFKZonePlus.config;

import com.nickax.aFKZonePlus.afk.AFKSettings;
import com.nickax.nexus.api.config.Config;
import com.nickax.nexus.api.data.DataStoreBuilder;
import com.nickax.nexus.api.data.MongoSettings;
import com.nickax.nexus.api.data.RedisSettings;
import com.nickax.nexus.api.data.SqlSettings;
import com.nickax.nexus.api.data.WritePolicy;
import com.nickax.nexus.api.lang.Lang;
import com.nickax.nexus.api.lang.LangBuilder;
import com.nickax.nexus.api.text.TextFormat;
import com.nickax.nexus.bukkit.BukkitNexus;
import org.bukkit.Sound;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.stream.Stream;

/**
 * Typed accessors over the plugin's {@code config.yml}, loaded through Nexus, plus the
 * loader that turns the {@code lang/} files into a Nexus {@link Lang}. The file lives in
 * the plugin's own data folder; Nexus creates it from the bundled defaults on first run.
 */
public class MainConfiguration {

    private final JavaPlugin plugin;
    private final BukkitNexus nexus;
    private final Consumer<String> debug;

    private Config config;

    /**
     * Constructs the configuration handler.
     *
     * @param plugin the owning plugin (data folder + bundled defaults)
     * @param nexus  the Nexus hub providing the config and lang services
     * @param debug  the centralized debug sink (no-op when debug mode is off)
     */
    public MainConfiguration(JavaPlugin plugin, BukkitNexus nexus, Consumer<String> debug) {
        this.plugin = plugin;
        this.nexus = nexus;
        this.debug = debug;
    }

    /**
     * Loads {@code config.yml}, creating it from the bundled defaults if absent.
     */
    public void load() {
        Path file = plugin.getDataFolder().toPath().resolve("config.yml");
        config = nexus.configs().load(file, plugin.getResource("config.yml"));
    }

    /**
     * Reloads {@code config.yml} from disk, discarding unsaved changes.
     */
    public void reload() {
        config.reload();
    }

    /**
     * Builds a {@link Lang} from every {@code lang/<id>.yml} file, saving the bundled
     * {@code en} and {@code es} defaults on first run. Each file becomes a locale bundle
     * keyed by its file name (without {@code .yml}); the default locale is
     * {@code language.default}.
     *
     * @return the built lang
     */
    public Lang loadLang() {
        saveDefaultLang("en");
        saveDefaultLang("es");

        Path langDir = plugin.getDataFolder().toPath().resolve("lang");
        LangBuilder builder = nexus.lang().builder().defaultLocale(getDefaultLanguage());

        try (Stream<Path> files = Files.list(langDir)) {
            files.filter(path -> path.getFileName().toString().endsWith(".yml")).forEach(path -> {
                String locale = path.getFileName().toString().replaceFirst("\\.yml$", "");
                Config bundle = nexus.configs().load(path, null);

                Map<String, String> messages = new HashMap<>();
                for (String key : bundle.keys()) {
                    messages.put(key, bundle.getString(key, ""));
                }

                builder.bundle(locale, messages);
            });
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Failed to list language files", e);
        }

        return builder.build();
    }

    /**
     * Saves a bundled {@code lang/<locale>.yml} resource into the data folder if it is
     * not already present.
     *
     * @param locale the locale id whose file should be saved
     */
    private void saveDefaultLang(String locale) {
        Path target = plugin.getDataFolder().toPath().resolve("lang").resolve(locale + ".yml");
        if (Files.notExists(target) && plugin.getResource("lang/" + locale + ".yml") != null) {
            plugin.saveResource("lang/" + locale + ".yml", false);
        }
    }

    /**
     * Configures the data-store builder's cache and backend from the {@code storage}
     * section, reading only the connection sub-section that the chosen backend/cache
     * actually needs.
     *
     * @param builder the data-store builder to configure
     */
    public void applyStorage(DataStoreBuilder<?, ?> builder) {
        String cache = config.getString("storage.cache", "memory").toLowerCase(Locale.ROOT);
        if (cache.equals("redis")) {
            builder.redisCache(redisSettings());
        } else {
            builder.memoryCache();
        }

        String backend = config.getString("storage.backend", "file").toLowerCase(Locale.ROOT);
        switch (backend) {
            case "mongo" -> builder.mongoBackend(mongoSettings());
            case "sql" -> builder.sqlBackend(sqlSettings());
            default -> builder.fileBackend();
        }

        debug.accept("Storage configured: cache=" + cache + " backend=" + backend);
    }

    /**
     * Reads the {@code storage.redis} sub-section into connection settings.
     *
     * @return the Redis settings
     */
    private RedisSettings redisSettings() {
        String password = config.getString("storage.redis.password", "");
        return new RedisSettings(
                config.getString("storage.redis.host", "localhost"),
                config.getInt("storage.redis.port", 6379),
                password.isEmpty() ? null : password,
                config.getInt("storage.redis.database", 0));
    }

    /**
     * Reads the {@code storage.mongo} sub-section into connection settings.
     *
     * @return the Mongo settings
     */
    private MongoSettings mongoSettings() {
        return new MongoSettings(
                config.getString("storage.mongo.connection-string", "mongodb://localhost:27017"),
                config.getString("storage.mongo.database", "afkzoneplus"));
    }

    /**
     * Reads the {@code storage.sql} sub-section into connection settings.
     *
     * @return the SQL settings
     */
    private SqlSettings sqlSettings() {
        String password = config.getString("storage.sql.password", "");
        return new SqlSettings(
                config.getString("storage.sql.jdbc-url", "jdbc:mysql://localhost:3306/afkzoneplus"),
                config.getString("storage.sql.username", "root"),
                password.isEmpty() ? null : password,
                config.getInt("storage.sql.pool-size", 10));
    }

    /**
     * Returns the write policy: write-behind with the configured interval when enabled,
     * otherwise write-through.
     *
     * @return the write policy
     */
    public WritePolicy getWritePolicy() {
        if (config.getBoolean("data.write-behind.enabled")) {
            return WritePolicy.writeBehind(Duration.ofSeconds(config.getLong("data.write-behind.interval", 300)));
        }
        return WritePolicy.writeThrough();
    }

    /**
     * Builds an immutable AFK settings snapshot from the current config.
     *
     * @return the settings snapshot
     */
    public AFKSettings afkSettings() {
        return new AFKSettings(getWorldList(), getVipPermission(), getRewardInterval(), getRewardAmount(), getFormat(), isSoundEnabled(), isSoundEnabled() ? getSound() : null, getSoundVolume(), getSoundPitch());
    }

    /**
     * Returns whether verbose debug logging is enabled.
     *
     * @return {@code true} if debug logging is enabled
     */
    public boolean isDebug() {
        return config.getBoolean("debug");
    }

    /**
     * Returns the default language id used when a player's client language has no bundle.
     *
     * @return the default language id
     */
    public String getDefaultLanguage() {
        return config.getString("language.default", "en");
    }

    /**
     * Returns the configured text format, defaulting to MINI_MESSAGE on an invalid value.
     *
     * @return the text format
     */
    public TextFormat getFormat() {
        String mode = config.getString("behavior.message-formatter-mode", "MINI_MESSAGE");
        try {
            return TextFormat.valueOf(mode.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Invalid message-formatter-mode '" + mode + "'. Defaulting to MINI_MESSAGE.");
            return TextFormat.MINI_MESSAGE;
        }
    }

    /**
     * Returns the list of AFK world names.
     *
     * @return the enabled world names
     */
    public List<String> getWorldList() {
        return config.getStringList("afk-zone.world-list");
    }

    /**
     * Returns the permission that lets a player accrue currency outside AFK worlds.
     *
     * @return the VIP permission node
     */
    public String getVipPermission() {
        return config.getString("afk-zone.vip-permission", "afkzoneplus.vip");
    }

    /**
     * Returns the seconds between rewards.
     *
     * @return the reward interval in seconds
     */
    public int getRewardInterval() {
        return config.getInt("reward.interval", 60);
    }

    /**
     * Returns the currency granted per reward.
     *
     * @return the reward amount
     */
    public int getRewardAmount() {
        return config.getInt("reward.amount", 1);
    }

    /**
     * Returns the currency id, also used as the currency command name.
     *
     * @return the currency id
     */
    public String getCurrencyId() {
        return config.getString("currency.id", "rune");
    }

    /**
     * Returns whether the reward sound is enabled.
     *
     * @return {@code true} if the sound is enabled
     */
    public boolean isSoundEnabled() {
        return config.getBoolean("sound.enabled");
    }

    /**
     * Returns the reward sound, defaulting to {@code BLOCK_NOTE_BLOCK_BASS} on an invalid name.
     *
     * @return the reward sound
     */
    public Sound getSound() {
        String name = config.getString("sound.name", "BLOCK_NOTE_BLOCK_BASS");
        try {
            return Sound.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Invalid sound name '" + name + "'. Defaulting to BLOCK_NOTE_BLOCK_BASS.");
            return Sound.BLOCK_NOTE_BLOCK_BASS;
        }
    }

    /**
     * Returns the reward sound volume.
     *
     * @return the volume
     */
    public float getSoundVolume() {
        return (float) config.getDouble("sound.volume", 1.0);
    }

    /**
     * Returns the reward sound pitch.
     *
     * @return the pitch
     */
    public float getSoundPitch() {
        return (float) config.getDouble("sound.pitch", 1.0);
    }
}
