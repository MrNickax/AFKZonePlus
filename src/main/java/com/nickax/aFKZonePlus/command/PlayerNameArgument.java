package com.nickax.aFKZonePlus.command;

import com.nickax.nexus.api.command.ArgumentType;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Argument that parses to the raw player-name string but suggests online player names,
 * so the executor can resolve the player itself and report configured messages.
 */
public final class PlayerNameArgument implements ArgumentType<String> {

    /**
     * {@inheritDoc}
     */
    @Override
    public @NotNull String parse(@NotNull String input) {
        return input;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public @NotNull List<String> suggest(@NotNull String input) {
        String prefix = input.toLowerCase();
        return Bukkit.getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(name -> name.toLowerCase().startsWith(prefix))
                .toList();
    }
}
