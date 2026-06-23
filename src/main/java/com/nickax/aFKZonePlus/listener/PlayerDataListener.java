package com.nickax.aFKZonePlus.listener;

import com.nickax.aFKZonePlus.currency.CurrencyService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.function.Consumer;

/**
 * Loads a player's currency data on join and saves it on quit.
 */
public class PlayerDataListener implements Listener {

    private final CurrencyService currency;
    private final Consumer<String> debug;

    /**
     * Constructs the listener.
     *
     * @param currency the currency service
     * @param debug    the centralized debug sink (no-op when debug mode is off)
     */
    public PlayerDataListener(CurrencyService currency, Consumer<String> debug) {
        this.currency = currency;
        this.debug = debug;
    }

    /**
     * Loads the joining player's data into the currency store and mirror.
     *
     * @param event the join event
     */
    @EventHandler
    private void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        debug.accept("dataJoin " + player.getName());
        currency.load(player.getUniqueId());
    }

    /**
     * Saves and evicts the quitting player's data.
     *
     * @param event the quit event
     */
    @EventHandler
    private void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        debug.accept("dataQuit " + player.getName());
        currency.save(player.getUniqueId());
    }
}
