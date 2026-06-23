package com.nickax.aFKZonePlus.listener;

import com.nickax.aFKZonePlus.afk.AFKManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.function.Consumer;

/**
 * Starts and stops AFK reward tasks as players join, change worlds, and quit.
 */
public class AFKListener implements Listener {

    private final AFKManager afkManager;
    private final Consumer<String> debug;

    /**
     * Constructs the listener.
     *
     * @param afkManager the AFK manager
     * @param debug      the centralized debug sink (no-op when debug mode is off)
     */
    public AFKListener(AFKManager afkManager, Consumer<String> debug) {
        this.afkManager = afkManager;
        this.debug = debug;
    }

    /**
     * Starts a task for an eligible joining player.
     *
     * @param event the join event
     */
    @EventHandler
    private void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        boolean eligible = afkManager.isEligible(player);
        debug.accept("join " + player.getName() + " world=" + player.getWorld().getName() + " eligible=" + eligible);

        if (eligible) {
            afkManager.startTask(player);
        }
    }

    /**
     * Starts or stops the task when a player changes worlds, based on eligibility.
     *
     * @param event the world change event
     */
    @EventHandler
    private void onPlayerChangedWorld(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        boolean eligible = afkManager.isEligible(player);
        debug.accept("worldChange " + player.getName() + " world=" + player.getWorld().getName() + " eligible=" + eligible);

        if (eligible) {
            afkManager.startTask(player);
        } else {
            afkManager.stopTask(player.getUniqueId());
        }
    }

    /**
     * Stops the task for a quitting player.
     *
     * @param event the quit event
     */
    @EventHandler
    private void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        debug.accept("quit " + player.getName());
        afkManager.stopTask(player.getUniqueId());
    }
}
