package com.smartemail.ml;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Trainer {

    private static final int EPOCHS = 200;
    private static final double LR = 0.05;
    private static final double L2 = 0.01;
    private static final double NB_ALPHA = 1.0;
    private static final String DEFAULT_DATA_PATH = "data/raw/SMSSpamCollection";
    private static final String DEFAULT_MODEL_PATH = ModelIO.DEFAULT_MODEL_PATH;

    public static void trainAndSave() throws IOException {
        trainAndSave(Paths.get(DEFAULT_DATA_PATH), Paths.get(DEFAULT_MODEL_PATH));
    }

    public static void trainAndSave(Path dataPath, Path modelPath) throws IOException {
        List<DatasetLoader.LabeledMessage> data = DatasetLoader.load(dataPath);
        if (data.isEmpty()) throw new IOException("No data loaded from " + dataPath);

        long nSpam = data.stream().filter(m -> m.spam).count();
        long nHam = data.size() - nSpam;
        double spamWeight = nHam > 0 ? (double) nHam / Math.max(1, nSpam) : 1.0;
        double[] sampleWeight = new double[data.size()];
        for (int i = 0; i < data.size(); i++) {
            sampleWeight[i] = data.get(i).spam ? spamWeight : 1.0;
        }

        TextVectorizer vec = new TextVectorizer();
        vec.fit(data);

        int N = data.size();
        int D = vec.getDimension();
        double[][] X = new double[N][D];
        double[] y = new double[N];
        for (int i = 0; i < N; i++) {
            X[i] = vec.transform(data.get(i).text);
            y[i] = data.get(i).spam ? 1.0 : 0.0;
        }

        double[] w = new double[D];
        double b = 0.0;

        for (int ep = 0; ep < EPOCHS; ep++) {
            double[] gradW = new double[D];
            double gradB = 0.0;
            double sumW = 0.0;
            for (int i = 0; i < N; i++) {
                double z = b;
                for (int j = 0; j < D; j++) z += w[j] * X[i][j];
                double p = sigmoid(z);
                double err = (p - y[i]) * sampleWeight[i];
                sumW += sampleWeight[i];
                gradB += err;
                for (int j = 0; j < D; j++) gradW[j] += err * X[i][j];
            }
            if (sumW <= 0) sumW = 1.0;
            b -= LR * (gradB / sumW);
            for (int j = 0; j < D; j++) {
                w[j] -= LR * (gradW[j] / sumW + L2 * w[j]);
            }
        }

        ModelIO.SavedModel saved = new ModelIO.SavedModel();
        saved.vocabulary = new HashMap<>(vec.getVocabulary());
        saved.idf = vec.getIdf().clone();
        saved.weights = w;
        saved.intercept = b;

        trainNaiveBayes(data, vec, saved);

        ModelIO.save(saved, modelPath);

        EmailClassifier ensemble = new EmailClassifier(saved);
        double acc = Metrics.accuracy(ensemble, data);
        System.out.printf("Training done. Accuracy: %.2f%%. Model saved to %s%n", acc * 100, modelPath);
    }

    private static void trainNaiveBayes(List<DatasetLoader.LabeledMessage> data,
                                        TextVectorizer vec, ModelIO.SavedModel saved) {
        int V = vec.getDimension();
        Map<String, Integer> vocab = vec.getVocabulary();

        double[] countSpam = new double[V];
        double[] countHam = new double[V];
        double totalSpam = 0;
        double totalHam = 0;

        for (DatasetLoader.LabeledMessage m : data) {
            List<String> tokens = TextVectorizer.tokenize(m.text);
            for (String t : tokens) {
                Integer i = vocab.get(t);
                if (i == null) continue;
                if (m.spam) {
                    countSpam[i]++;
                    totalSpam++;
                } else {
                    countHam[i]++;
                    totalHam++;
                }
            }
        }

        int numSpam = (int) data.stream().filter(m -> m.spam).count();
        int numHam = data.size() - numSpam;
        saved.logPriorSpam = Math.log((numSpam + 1.0) / (data.size() + 2.0));
        saved.logPriorHam = Math.log((numHam + 1.0) / (data.size() + 2.0));

        double alpha = NB_ALPHA;
        saved.logProbWordGivenSpam = new double[V];
        saved.logProbWordGivenHam = new double[V];
        for (int j = 0; j < V; j++) {
            saved.logProbWordGivenSpam[j] = Math.log((countSpam[j] + alpha) / (totalSpam + alpha * V));
            saved.logProbWordGivenHam[j] = Math.log((countHam[j] + alpha) / (totalHam + alpha * V));
        }
    }

    private static double sigmoid(double z) {
        if (z >= 0) {
            double e = Math.exp(-z);
            return 1.0 / (1.0 + e);
        }
        double e = Math.exp(z);
        return e / (1.0 + e);
    }
}
