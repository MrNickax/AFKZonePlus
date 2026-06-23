package com.nickax.aFKZonePlus.currency;

import com.nickax.aFKZonePlus.data.PlayerData;
import com.nickax.nexus.api.data.DataStore;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Owns the AFK currency {@link DataStore} and keeps a synchronous balance mirror for
 * online players so the PlaceholderAPI expansion can read a value without awaiting a
 * future. The mirror is updated on load and on every mutation, and cleared on evict.
 */
public class CurrencyService {

    private final DataStore<UUID, PlayerData> store;
    private final Consumer<String> debug;

    /**
     * Creates the service over a data store.
     *
     * @param store the currency data store
     * @param debug the centralized debug sink (no-op when debug mode is off)
     */
    public CurrencyService(DataStore<UUID, PlayerData> store, Consumer<String> debug) {
        this.store = store;
        this.debug = debug;
    }

    /**
     * Loads (or creates) the player's data into the store cache and seeds the mirror.
     *
     * @param uuid the player id
     * @return a future completing when loaded
     */
    public CompletableFuture<PlayerData> load(UUID uuid) {
        debug.accept("currency load " + uuid);
        return store.getOrCreate(uuid, PlayerData::new);
    }

    /**
     * Persists the player's data (per the store's write policy) and removes the mirror entry.
     *
     * @param uuid the player id
     * @return a future completing when saved
     */
    public CompletableFuture<Void> save(UUID uuid) {
        debug.accept("currency save " + uuid);
        return store.find(uuid).thenCompose(found -> found
                .map(data -> store.save(uuid, data))
                .orElseGet(() -> CompletableFuture.completedFuture(null)));
    }

    /**
     * Returns the stored balance asynchronously (0 if absent).
     *
     * @param uuid the player id
     * @return a future of the balance
     */
    public CompletableFuture<Integer> get(UUID uuid) {
        return store.find(uuid).thenApply(found -> found.map(PlayerData::getCurrency).orElse(0));
    }

    /**
     * Returns whether the player has at least {@code amount}.
     *
     * @param uuid   the player id
     * @param amount the amount to test
     * @return a future of the result
     */
    public CompletableFuture<Boolean> has(UUID uuid, int amount) {
        return get(uuid).thenApply(balance -> balance >= amount);
    }

    /**
     * Adds currency to the player and updates the mirror.
     *
     * @param uuid   the player id
     * @param amount the amount to add
     * @return a future of the new balance
     */
    public CompletableFuture<Integer> add(UUID uuid, int amount) {
        debug.accept("currency add " + uuid + " +" + amount);
        return mutate(uuid, data -> data.addCurrency(amount));
    }

    /**
     * Removes currency from the player (clamped at zero) and updates the mirror.
     *
     * @param uuid   the player id
     * @param amount the amount to remove
     * @return a future of the new balance
     */
    public CompletableFuture<Integer> take(UUID uuid, int amount) {
        debug.accept("currency take " + uuid + " -" + amount);
        return mutate(uuid, data -> data.removeCurrency(amount));
    }

    /**
     * Applies a mutation to the player's data under the store lock, ensuring the entry
     * exists first, and refreshes the mirror with the result.
     *
     * @param uuid     the player id
     * @param mutation the mutation to apply
     * @return a future of the new balance
     */
    private CompletableFuture<Integer> mutate(UUID uuid, Consumer<PlayerData> mutation) {
        return store.getOrCreate(uuid, PlayerData::new)
                .thenCompose(ignored -> store.update(uuid, data -> {
                    mutation.accept(data);
                    return data;
                })).thenApply(PlayerData::getCurrency);
    }
}
