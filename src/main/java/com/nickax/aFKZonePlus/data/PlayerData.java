package com.nickax.aFKZonePlus.data;

/**
 * Per-player persisted data: the AFK currency balance. Serialized by Nexus' Gson codec.
 */
public class PlayerData {

    private int currency = 0;

    /**
     * Returns the current currency balance.
     *
     * @return the balance
     */
    public int getCurrency() {
        return currency;
    }

    /**
     * Returns whether the balance is at least {@code amount}.
     *
     * @param amount the amount to test
     * @return {@code true} if the balance is at least {@code amount}
     */
    public boolean hasCurrency(int amount) {
        return currency >= amount;
    }

    /**
     * Adds {@code amount} to the balance.
     *
     * @param amount the amount to add
     */
    public void addCurrency(int amount) {
        this.currency += amount;
    }

    /**
     * Removes {@code amount} from the balance, clamping at zero so it never goes negative.
     *
     * @param amount the amount to remove
     */
    public void removeCurrency(int amount) {
        this.currency = Math.max(0, this.currency - amount);
    }
}
