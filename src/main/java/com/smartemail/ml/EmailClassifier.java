package com.smartemail.ml;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class EmailClassifier {

    private static final int TOP_WORDS = 6;

    private final ModelIO.SavedModel model;
    private final String[] indexToWord;

    private final NaiveBayesClassifier nb;
    private final boolean useEnsemble;

    private static final double SPAM_THRESHOLD = 0.38;
    private static final double SPAM_KEYWORD_BOOST_1 = 0.12;
    private static final double SPAM_KEYWORD_BOOST_2PLUS = 0.20;

    public EmailClassifier(ModelIO.SavedModel model) {
        this.model = model;

        this.indexToWord = new String[model.vocabulary.size()];
        for (Map.Entry<String, Integer> e : model.vocabulary.entrySet()) {
            indexToWord[e.getValue()] = e.getKey();
        }

        this.useEnsemble = model.logProbWordGivenSpam != null && model.logProbWordGivenHam != null;
        this.nb = useEnsemble ? new NaiveBayesClassifier(model) : null;
    }


    public ClassificationResult classify(String text) {
        double pSpam = probabilitySpam(text);
        boolean spam = pSpam >= SPAM_THRESHOLD;

        String label = spam ? "SPAM" : "HAM";
        double confidence = spam ? pSpam : (1.0 - pSpam);

        return new ClassificationResult(label, clamp01(confidence), clamp01(pSpam));
    }

    public ClassificationDetails classifyWithDetails(String text) {
        ClassificationResult base = classify(text);

        List<String> signals = getRelevantSignals(text, base);

        String explanation = getHumanExplanation(base, signals);

        return new ClassificationDetails(
                base.label,
                base.confidence,
                base.spamProbability,
                signals,
                explanation
        );
    }


    private double probabilitySpam(String text) {
        double pSpam = 0.5;

        try {
            if (model.weights != null && model.idf != null) {
                double[] x = vectorize(text);
                double pLr = sigmoid(score(x));
                pSpam = pLr;

                if (useEnsemble && nb != null) {
                    double pNb = nb.probabilitySpam(text);
                    pSpam = (pLr + pNb) / 2.0;
                }
            } else if (useEnsemble && nb != null) {
                pSpam = nb.probabilitySpam(text);
            }
        } catch (Exception ignored) {}

        List<String> spamWords = SpamKeywords.findInMessage(text);
        if (!spamWords.isEmpty()) {
            double boost = spamWords.size() >= 2 ? SPAM_KEYWORD_BOOST_2PLUS : SPAM_KEYWORD_BOOST_1;
            pSpam = Math.min(1.0, pSpam + boost);
        }

        return clamp01(pSpam);
    }

    private double[] vectorize(String text) {
        int V = model.vocabulary.size();
        List<String> tokens = TextVectorizer.tokenize(text);
        double[] vec = new double[V];

        for (String t : tokens) {
            Integer i = model.vocabulary.get(t);
            if (i != null) vec[i] += 1.0;
        }

        double norm = 0;
        for (int j = 0; j < V; j++) {
            double raw = vec[j];
            double tf = raw > 0 ? 1.0 + Math.log(1.0 + raw) : 0.0;
            vec[j] = tf * model.idf[j];
            norm += vec[j] * vec[j];
        }

        if (norm > 0) {
            norm = Math.sqrt(norm);
            for (int j = 0; j < V; j++) vec[j] /= norm;
        }
        return vec;
    }

    private double score(double[] x) {
        double s = model.intercept;
        for (int i = 0; i < model.weights.length; i++) s += model.weights[i] * x[i];
        return s;
    }

    private static double sigmoid(double z) {
        if (z > 20) return 1.0;
        if (z < -20) return 0.0;
        return 1.0 / (1.0 + Math.exp(-z));
    }


    private List<String> getRelevantSignals(String text, ClassificationResult base) {
        boolean isSpam = "SPAM".equalsIgnoreCase(base.label);

        List<String> signals = new ArrayList<>();

        List<String> keywordHits = SpamKeywords.findInMessage(text);

        if (isSpam) {
            if (!keywordHits.isEmpty()) {
                signals.add("Spam keywords found: " + String.join(", ", limit(keywordHits, TOP_WORDS)));
            }

            List<String> spamLean = topModelWords(text, true, TOP_WORDS);
            if (!spamLean.isEmpty()) {
                signals.add("Related spam-like words: " + String.join(", ", spamLean));
            }

            int ex = countChar(text, '!');
            if (ex >= 3) signals.add("Aggressive tone: many exclamation marks.");
            if (containsLinkHint(text)) signals.add("Contains link-like text (URL/domain).");
            if (containsMoneyHint(text)) signals.add("Mentions money/discount/prize cues.");

            if (signals.isEmpty()) {
                signals.add("No obvious spam keywords, but the overall pattern still looks spam-like.");
            }
        } else {
            List<String> hamLean = topModelWords(text, false, TOP_WORDS);
            if (!hamLean.isEmpty()) {
                signals.add("Looks normal because of words like: " + String.join(", ", hamLean));
            } else {
                signals.add("No strong spam signals detected; message looks normal overall.");
            }
        }

        return signals;
    }

    private List<String> topModelWords(String text, boolean spamSide, int limit) {
        List<String> out = new ArrayList<>();
        if (model.weights == null || model.idf == null) return out;

        try {
            double[] x = vectorize(text);
            List<Map.Entry<String, Double>> contrib = new ArrayList<>();

            for (int i = 0; i < model.weights.length; i++) {
                if (Math.abs(x[i]) < 1e-9) continue;
                double c = model.weights[i] * x[i];
                contrib.add(new AbstractMap.SimpleEntry<>(indexToWord[i], c));
            }

            if (spamSide) {
                contrib.sort(Comparator.comparingDouble(e -> -e.getValue())); // high positive first
                for (var e : contrib) {
                    if (e.getValue() <= 0) break;
                    if (out.size() >= limit) break;
                    if (e.getKey() != null && !e.getKey().isBlank()) out.add(e.getKey());
                }
            } else {
                contrib.sort(Comparator.comparingDouble(Map.Entry::getValue)); // most negative first
                for (var e : contrib) {
                    if (e.getValue() >= 0) break;
                    if (out.size() >= limit) break;
                    if (e.getKey() != null && !e.getKey().isBlank()) out.add(e.getKey());
                }
            }

        } catch (Exception ignored) {}

        return out;
    }

    private String getHumanExplanation(ClassificationResult base, List<String> signals) {
        StringBuilder sb = new StringBuilder();

        if ("SPAM".equalsIgnoreCase(base.label)) {
            sb.append("Marked as spam.\n\n");
        } else {
            sb.append("Marked as ham (normal message).\n\n");
        }

        sb.append("Confidence: ").append(String.format("%.1f%%", base.confidence * 100)).append("\n\n");
        sb.append("Main reasons:\n");
        for (String s : signals) sb.append("• ").append(s).append("\n");

        if ("SPAM".equalsIgnoreCase(base.label)) {
            sb.append("\nTip: If you weren’t expecting this, don’t click links or share any personal info.");
        }
        return sb.toString();
    }

    public String getExplanation(String text, ClassificationResult result) {
        return getHumanExplanation(result, getRelevantSignals(text, result));
    }

    private static List<String> limit(List<String> list, int n) {
        if (list.size() <= n) return list;
        return list.subList(0, n);
    }

    private static int countChar(String s, char c) {
        if (s == null) return 0;
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static boolean containsLinkHint(String s) {
        if (s == null) return false;
        String x = s.toLowerCase();
        return x.contains("http://") || x.contains("https://") || x.contains("www.")
                || x.contains(".com") || x.contains(".net") || x.contains(".io") || x.contains(".org");
    }

    private static boolean containsMoneyHint(String s) {
        if (s == null) return false;
        String x = s.toLowerCase();
        return x.contains("$") || x.contains("€") || x.contains("%")
                || x.contains("prize") || x.contains("cash") || x.contains("money")
                || x.contains("discount") || x.contains("off");
    }

    private static double clamp01(double v) {
        if (Double.isNaN(v)) return 0.5;
        return Math.max(0.0, Math.min(1.0, v));
    }


    public static final class ClassificationResult {
        public final String label;
        public final double confidence;
        public final double spamProbability;

        public ClassificationResult(String label, double confidence, double spamProbability) {
            this.label = label;
            this.confidence = confidence;
            this.spamProbability = spamProbability;
        }
    }

    public static final class ClassificationDetails {
        public final String label;
        public final double confidence;
        public final double spamProbability;
        public final List<String> topSignals;
        public final String explanation;

        public ClassificationDetails(String label, double confidence, double spamProbability,
                                     List<String> topSignals, String explanation) {
            this.label = label;
            this.confidence = confidence;
            this.spamProbability = spamProbability;
            this.topSignals = topSignals;
            this.explanation = explanation;
        }
    }
}
