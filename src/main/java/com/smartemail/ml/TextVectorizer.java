package com.smartemail.ml;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public final class TextVectorizer {

    private static final Pattern TOKENIZER = Pattern.compile("[^a-z0-9]+");
    private static final int MIN_TOKEN_LEN = 2;

    private final Map<String, Integer> vocabulary = new LinkedHashMap<>();
    private double[] idf = new double[0];
    private int docCount;

    public static List<String> tokenize(String text) {
        String lower = text.toLowerCase().trim();
        if (lower.isEmpty()) return List.of();
        List<String> out = new ArrayList<>();
        for (String s : TOKENIZER.split(lower)) {
            if (s != null && s.length() >= MIN_TOKEN_LEN) out.add(s);
        }
        return out;
    }

    public void fit(List<DatasetLoader.LabeledMessage> corpus) {
        vocabulary.clear();
        Map<String, Integer> df = new LinkedHashMap<>();
        docCount = corpus.size();
        for (DatasetLoader.LabeledMessage m : corpus) {
            List<String> tokens = tokenize(m.text);
            for (String t : tokens) df.merge(t, 1, Integer::sum);
        }
        int idx = 0;
        for (String w : df.keySet()) {
            vocabulary.put(w, idx++);
        }
        int V = vocabulary.size();
        idf = new double[V];
        for (Map.Entry<String, Integer> e : vocabulary.entrySet()) {
            int d = df.getOrDefault(e.getKey(), 0);
            idf[e.getValue()] = Math.log((docCount + 1.0) / (d + 1.0)) + 1.0;
        }
    }

    public double[] transform(String text) {
        int V = vocabulary.size();
        double[] vec = new double[V];
        List<String> tokens = tokenize(text);
        if (tokens.isEmpty()) return vec;
        for (String t : tokens) {
            Integer i = vocabulary.get(t);
            if (i != null) vec[i] += 1.0;
        }
        double norm = 0;
        for (int j = 0; j < V; j++) {
            double raw = vec[j];
            double tf = raw > 0 ? 1.0 + Math.log(1.0 + raw) : 0.0;
            vec[j] = tf * idf[j];
            norm += vec[j] * vec[j];
        }
        if (norm > 0) {
            norm = Math.sqrt(norm);
            for (int j = 0; j < V; j++) vec[j] /= norm;
        }
        return vec;
    }

    public Map<String, Integer> getVocabulary() { return vocabulary; }
    public double[] getIdf() { return idf; }
    public int getDimension() { return vocabulary.size(); }
}
