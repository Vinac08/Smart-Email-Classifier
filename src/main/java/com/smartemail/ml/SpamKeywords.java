package com.smartemail.ml;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public final class SpamKeywords {

    private static final Set<String> SPAM_WORDS = Set.of(
            "free", "winner", "win", "won", "prize", "cash", "urgent", "congratulations",
            "selected", "claim", "guarantee", "guaranteed", "click", "offer", "deal", "discount",
            "limited", "txt", "text", "reply", "stop", "unsubscribe", "lucky",
            "million", "dollar", "pounds", "expires", "rush", "draw", "raffle",
            "lottery", "bonus", "reward", "profit", "viagra", "pharmacy", "loan",
            "credit", "refinance", "invest", "bitcoin", "crypto", "inheritance",
            "nigerian", "wire", "transfer", "password", "verify", "account", "suspend",
            "www", "http", "https", "opportunity", "opportunities", "special", "offers",
            "success", "signed", "thousands", "below"
    );

    public static List<String> findInMessage(String text) {
        List<String> tokens = TextVectorizer.tokenize(text);
        return tokens.stream()
                .filter(SPAM_WORDS::contains)
                .distinct()
                .collect(Collectors.toList());
    }
}
