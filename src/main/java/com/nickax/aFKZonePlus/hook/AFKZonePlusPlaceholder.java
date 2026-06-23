package com.nickax.aFKZonePlus.hook;

import com.nickax.aFKZonePlus.currency.CurrencyService;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * PlaceholderAPI expansion exposing the AFK currency balance as {@code %afkzoneplus_balance%}.
 */
public class AFKZonePlusPlaceholder extends PlaceholderExpansion {

    private final CurrencyService currency;

    /**
     * Constructs the expansion.
     *
     * @param currency the currency service
     */
    public AFKZonePlusPlaceholder(CurrencyService currency) {
        this.currency = currency;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public @NotNull String getIdentifier() {
        return "afkzoneplus";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public @NotNull String getAuthor() {
        return "Nickax";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public @NotNull String getVersion() {
        return "1.0.0";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean persist() {
        return true;
    }

    /**
     * Resolves {@code balance} to the player's currency from the synchronous mirror.
     *
     * @param player the player
     * @param params the placeholder parameter
     * @return the value, or {@code null} for unknown parameters or a null player
     */
    @Override
    public @Nullable String onPlaceholderRequest(Player player, @NotNull String params) {
        if (player == null) {
            return null;
        }

        if (params.equalsIgnoreCase("balance")) {
            try {
                return String.valueOf(currency.get(player.getUniqueId()).get(25, TimeUnit.MILLISECONDS));
            } catch (ExecutionException | InterruptedException | TimeoutException e) {
                return String.valueOf(0);
            }
        }

        return null;
    }
}
