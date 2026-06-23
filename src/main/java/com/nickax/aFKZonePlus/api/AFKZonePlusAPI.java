package com.nickax.aFKZonePlus.api;

import com.nickax.aFKZonePlus.currency.CurrencyService;
import org.bukkit.entity.Player;

import java.util.concurrent.CompletableFuture;

/**
 * Static entry point for other plugins to read and modify AFK currency.
 * Initialised by AFKZonePlus on enable.
 */
public final class AFKZonePlusAPI {

    private static CurrencyService currency;

    private AFKZonePlusAPI() {
    }

    /**
     * Initialises the API. Called by AFKZonePlus on enable.
     *
     * @param currencyService the currency service
     */
    public static void init(CurrencyService currencyService) {
        currency = currencyService;
    }

    /**
     * Returns a player's currency balance.
     *
     * @param player the player
     * @return a future of the balance
     */
    public static CompletableFuture<Integer> getCurrency(Player player) {
        return currency.get(player.getUniqueId());
    }

    /**
     * Returns whether a player has at least {@code amount}.
     *
     * @param player the player
     * @param amount the amount
     * @return a future of the result
     */
    public static CompletableFuture<Boolean> hasCurrency(Player player, int amount) {
        return currency.has(player.getUniqueId(), amount);
    }

    /**
     * Adds currency to a player.
     *
     * @param player the player
     * @param amount the amount
     * @return a future of the new balance
     */
    public static CompletableFuture<Integer> addCurrency(Player player, int amount) {
        return currency.add(player.getUniqueId(), amount);
    }

    /**
     * Removes currency from a player.
     *
     * @param player the player
     * @param amount the amount
     * @return a future of the new balance
     */
    public static CompletableFuture<Integer> removeCurrency(Player player, int amount) {
        return currency.take(player.getUniqueId(), amount);
    }
}
