package com.smartemail.ml;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class NaiveBayesClassifier {

    private final ModelIO.SavedModel model;
    private final String[] indexToWord;

    public NaiveBayesClassifier(ModelIO.SavedModel model) {
        this.model = model;
        this.indexToWord = new String[model.vocabulary.size()];
        for (Map.Entry<String, Integer> e : model.vocabulary.entrySet()) {
            indexToWord[e.getValue()] = e.getKey();
        }
    }

    public double probabilitySpam(String text) {
        List<String> tokens = TextVectorizer.tokenize(text);
        if (tokens.isEmpty()) return 0.5;

        double logPSpam = model.logPriorSpam;
        double logPHam = model.logPriorHam;
        for (String t : tokens) {
            Integer i = model.vocabulary.get(t);
            if (i == null) continue;
            logPSpam += model.logProbWordGivenSpam[i];
            logPHam += model.logProbWordGivenHam[i];
        }

        double max = Math.max(logPSpam, logPHam);
        double expSpam = Math.exp(logPSpam - max);
        double expHam = Math.exp(logPHam - max);
        return expSpam / (expSpam + expHam);
    }

    public List<WordContribution> topSpamLikeWords(String text, int k) {
        return topWordsByContribution(text, k, true);
    }

    public List<WordContribution> topHamLikeWords(String text, int k) {
        return topWordsByContribution(text, k, false);
    }

    private List<WordContribution> topWordsByContribution(String text, int k, boolean spamLike) {
        Set<String> seen = new HashSet<>(TextVectorizer.tokenize(text));
        List<WordContribution> out = new ArrayList<>();
        for (int i = 0; i < indexToWord.length; i++) {
            if (!seen.contains(indexToWord[i])) continue;
            double c = model.logProbWordGivenSpam[i] - model.logProbWordGivenHam[i];
            if (!spamLike) c = -c;
            if (c <= 0) continue;
            out.add(new WordContribution(indexToWord[i], c));
        }
        out.sort(Comparator.comparingDouble((WordContribution wc) -> wc.contribution).reversed());
        return out.stream().limit(k).collect(Collectors.toList());
    }

    public static final class WordContribution {
        public final String word;
        public final double contribution;

        public WordContribution(String word, double contribution) {
            this.word = word;
            this.contribution = contribution;
        }
    }
}
