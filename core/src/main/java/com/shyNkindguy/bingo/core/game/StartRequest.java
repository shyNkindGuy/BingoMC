package com.shyNkindguy.bingo.core.game;

import com.shyNkindguy.bingo.core.catalog.Catalog;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

// Resuelve los argumentos de `/bingo start [perfil] [cartilla] [semilla]` en cualquier orden, sin permitir dos
// perfiles, dos cartillas ni dos semillas, y arma las sugerencias para Tab.
public final class StartRequest {

    public sealed interface Outcome {
        record Ready(String profile, String cardName, Long seed, GameSettings settings) implements Outcome {
        }

        record UnknownOption(String token) implements Outcome {
        }

        record DuplicateOption(String kind) implements Outcome {
        }
    }

    private StartRequest() {
    }

    // `args` es el arreglo completo del comando `/bingo` (`args[0]` = "start").
    public static Outcome resolve(Catalog catalog, GameConfig config, String[] args) {
        String profile = null;
        String cardOverride = null;
        Long seedOverride = null;

        for (int i = 1; i < args.length; i++) {
            String token = args[i];
            String lower = token.toLowerCase(Locale.ROOT);
            Optional<GameSettings> matchedProfile = config.profile(lower);
            if (matchedProfile.isPresent()) {
                if (profile != null) return new Outcome.DuplicateOption("perfil");
                profile = lower;
            } else if (catalog.cards().containsKey(token)) {
                if (cardOverride != null) return new Outcome.DuplicateOption("cartilla");
                cardOverride = token;
            } else if (catalog.cards().containsKey(lower)) {
                if (cardOverride != null) return new Outcome.DuplicateOption("cartilla");
                cardOverride = lower;
            } else {
                Long parsedSeed = parseSeed(token);
                if (parsedSeed != null) {
                    if (seedOverride != null) return new Outcome.DuplicateOption("semilla");
                    seedOverride = parsedSeed;
                } else {
                    return new Outcome.UnknownOption(token);
                }
            }
        }

        GameSettings chosen = profile != null ? config.profile(profile).orElseThrow() : config.base();
        String cardName = cardOverride != null ? cardOverride
                : chosen.card() != null ? chosen.card() : catalog.defaultCard();
        Long seed = seedOverride != null ? seedOverride : chosen.seed();
        return new Outcome.Ready(profile, cardName, seed, chosen.withCard(cardName));
    }

    // Sugerencias al pulsar Tab en `/bingo start ...` (`args[0]` = "start").
    public static List<String> suggestions(Catalog catalog, GameConfig config, String[] args) {
        if (args.length == 2) {
            List<String> all = new ArrayList<>(config.profiles().keySet());
            all.addAll(catalog.cards().keySet());
            return matching(all, args[1]);
        }
        if (args.length == 3) {
            String first = args[1].toLowerCase(Locale.ROOT);
            if (config.profile(first).isPresent()) {
                return matching(new ArrayList<>(catalog.cards().keySet()), args[2]);
            }
            if (catalog.cards().containsKey(args[1]) || catalog.cards().containsKey(first)) {
                return matching(new ArrayList<>(config.profiles().keySet()), args[2]);
            }
        }
        return List.of();
    }

    private static List<String> matching(List<String> options, String typed) {
        String prefix = typed.toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }

    private static Long parseSeed(String text) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
