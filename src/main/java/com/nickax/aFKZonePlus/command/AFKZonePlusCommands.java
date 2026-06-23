package com.nickax.aFKZonePlus.command;

import com.nickax.aFKZonePlus.currency.CurrencyService;
import com.nickax.nexus.api.command.Arguments;
import com.nickax.nexus.api.command.Command;
import com.nickax.nexus.api.command.CommandContext;
import com.nickax.nexus.api.lang.Lang;
import com.nickax.nexus.api.lang.Placeholder;
import com.nickax.nexus.api.text.TextFormat;
import com.nickax.nexus.bukkit.BukkitNexus;
import com.nickax.nexus.bukkit.command.BukkitSender;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.function.Supplier;

/**
 * Builds the AFKZonePlus commands on the Nexus command engine. Permissions are checked
 * inside executors so the configured, localized messages are used for every outcome.
 * Feedback is rendered through the Nexus {@link Lang} bundles with the configured
 * {@link TextFormat}; both are read through suppliers so a {@code /reload} that rebuilds
 * the lang and format takes effect without re-registering the commands.
 */
public final class AFKZonePlusCommands {

    /** Singleton player-name argument shared across all command builders. */
    private static final PlayerNameArgument PLAYER_NAME = new PlayerNameArgument();

    /**
     * Private constructor — utility class, not instantiable.
     */
    private AFKZonePlusCommands() {
    }

    /**
     * Builds the {@code /<currencyId>} command tree (balance/add/take). The root shows a
     * localized help message listing the subcommands.
     *
     * @param nexus      the Nexus hub
     * @param currency   the currency service
     * @param lang       supplier of the current localized message bundles
     * @param format     supplier of the current markup dialect
     * @param currencyId the currency id (command name)
     * @return the built command
     */
    public static Command currencyCommand(BukkitNexus nexus, CurrencyService currency, Supplier<Lang> lang, Supplier<TextFormat> format, String currencyId) {
        Command balance = Command.named("balance")
                .optionalArgument("player", PLAYER_NAME)
                .executes(ctx -> handleBalance(nexus, currency, lang, format, ctx))
                .build();

        Command add = Command.named("add")
                .argument("player", PLAYER_NAME)
                .argument("amount", Arguments.integer(1, Integer.MAX_VALUE))
                .executes(ctx -> handleAdd(nexus, currency, lang, format, ctx))
                .build();

        Command take = Command.named("take")
                .argument("player", PLAYER_NAME)
                .argument("amount", Arguments.integer(1, Integer.MAX_VALUE))
                .executes(ctx -> handleTake(nexus, currency, lang, format, ctx))
                .build();

        return Command.named(currencyId)
                .subcommand(balance)
                .subcommand(add)
                .subcommand(take)
                .executes(ctx -> nexus.messages().send(bukkit(ctx), lang.get(), format.get(), "help", Placeholder.of("currency", currencyId)))
                .build();
    }

    /**
     * Builds the {@code /afkzoneplus reload} command.
     *
     * @param nexus    the Nexus hub
     * @param lang     supplier of the current localized message bundles
     * @param format   supplier of the current markup dialect
     * @param onReload the reload action to run when permitted
     * @return the built command
     */
    public static Command reloadCommand(BukkitNexus nexus, Supplier<Lang> lang, Supplier<TextFormat> format, Runnable onReload) {
        Command reload = Command.named("reload")
                .executes(ctx -> {
                    CommandSender sender = bukkit(ctx);
                    if (!sender.hasPermission("afkzoneplus.reload")) {
                        nexus.messages().send(sender, lang.get(), format.get(), "no-permission");
                        return;
                    }
                    onReload.run();
                    nexus.messages().send(sender, lang.get(), format.get(), "reload");
                })
                .build();
        return Command.named("afkzoneplus").subcommand(reload).build();
    }

    /**
     * Shows the balance of the sender, or of another player with the right permission.
     *
     * @param nexus    the Nexus hub
     * @param currency the currency service
     * @param lang     supplier of the current localized message bundles
     * @param format   supplier of the current markup dialect
     * @param ctx      the command context
     */
    private static void handleBalance(BukkitNexus nexus, CurrencyService currency, Supplier<Lang> lang, Supplier<TextFormat> format, CommandContext ctx) {
        CommandSender sender = bukkit(ctx);

        if (ctx.has("player")) {
            if (!sender.hasPermission("afkzoneplus.currency.balance.others")) {
                nexus.messages().send(sender, lang.get(), format.get(), "no-permission");
                return;
            }
            Player target = resolve(nexus, lang, format, sender, ctx.getString("player"));
            if (target == null) {
                return;
            }
            currency.get(target.getUniqueId()).thenAccept(balance -> nexus.messages().send(sender, lang.get(), format.get(),
                    "currency-balance-other",
                    Placeholder.of("player_name", target.getName()),
                    Placeholder.of("balance", balance)));
            return;
        }

        if (!(sender instanceof Player self)) {
            nexus.messages().send(sender, lang.get(), format.get(), "unknown-player");
            return;
        }

        currency.get(self.getUniqueId()).thenAccept(balance ->
                nexus.messages().send(sender, lang.get(), format.get(), "currency-balance-self", Placeholder.of("balance", balance))
        );
    }

    /**
     * Adds currency to a target player, messaging both the target and the performer.
     *
     * @param nexus    the Nexus hub
     * @param currency the currency service
     * @param lang     supplier of the current localized message bundles
     * @param format   supplier of the current markup dialect
     * @param ctx      the command context
     */
    private static void handleAdd(BukkitNexus nexus, CurrencyService currency, Supplier<Lang> lang, Supplier<TextFormat> format, CommandContext ctx) {
        CommandSender sender = bukkit(ctx);

        if (!sender.hasPermission("afkzoneplus.currency.add")) {
            nexus.messages().send(sender, lang.get(), format.get(), "no-permission");
            return;
        }

        Player target = resolve(nexus, lang, format, sender, ctx.getString("player"));
        if (target == null) {
            return;
        }

        int amount = ctx.getInt("amount");
        currency.add(target.getUniqueId(), amount).thenRun(() -> {
            nexus.messages().send(target, lang.get(), format.get(), "currency-added", Placeholder.of("amount", amount));
            if (!target.equals(sender)) {
                nexus.messages().send(sender, lang.get(), format.get(), "currency-added-other",
                        Placeholder.of("amount", amount), Placeholder.of("player_name", target.getName()));
            }
        });
    }

    /**
     * Takes currency from a target player, messaging both the target and the performer.
     *
     * @param nexus    the Nexus hub
     * @param currency the currency service
     * @param lang     supplier of the current localized message bundles
     * @param format   supplier of the current markup dialect
     * @param ctx      the command context
     */
    private static void handleTake(BukkitNexus nexus, CurrencyService currency, Supplier<Lang> lang, Supplier<TextFormat> format, CommandContext ctx) {
        CommandSender sender = bukkit(ctx);
        if (!sender.hasPermission("afkzoneplus.currency.take")) {
            nexus.messages().send(sender, lang.get(), format.get(), "no-permission");
            return;
        }

        Player target = resolve(nexus, lang, format, sender, ctx.getString("player"));
        if (target == null) {
            return;
        }

        int amount = ctx.getInt("amount");
        currency.take(target.getUniqueId(), amount).thenRun(() -> {
            nexus.messages().send(target, lang.get(), format.get(), "currency-taken", Placeholder.of("amount", amount));
            if (!target.equals(sender)) {
                nexus.messages().send(sender, lang.get(), format.get(), "currency-taken-other",
                        Placeholder.of("amount", amount), Placeholder.of("player_name", target.getName()));
            }
        });
    }

    /**
     * Resolves an online player by exact name, or sends the unknown-player message and returns null.
     *
     * @param nexus  the Nexus hub
     * @param lang   supplier of the current localized message bundles
     * @param format supplier of the current markup dialect
     * @param sender the command sender to notify
     * @param name   the player name to look up
     * @return the resolved player, or {@code null} if not found
     */
    private static Player resolve(BukkitNexus nexus, Supplier<Lang> lang, Supplier<TextFormat> format, CommandSender sender, String name) {
        Player target = Bukkit.getPlayerExact(name);

        if (target == null) {
            nexus.messages().send(sender, lang.get(), format.get(), "unknown-player");
        }

        return target;
    }

    /**
     * Returns the underlying Bukkit sender for a Nexus command context.
     *
     * @param ctx the command context
     * @return the Bukkit command sender
     */
    private static CommandSender bukkit(CommandContext ctx) {
        return ((BukkitSender) ctx.sender()).bukkit();
    }
}
