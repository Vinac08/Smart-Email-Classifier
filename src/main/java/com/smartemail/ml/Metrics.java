package com.smartemail.ml;

import java.util.List;

public final class Metrics {

    private Metrics() {}

    public static double accuracy(EmailClassifier classifier,
                                  List<DatasetLoader.LabeledMessage> data) {

        int correct = 0;

        for (DatasetLoader.LabeledMessage m : data) {
            EmailClassifier.ClassificationDetails result =
                    classifier.classifyWithDetails(m.text);

            boolean predictedSpam = "SPAM".equalsIgnoreCase(result.label);
            boolean actualSpam = m.spam;

            if (predictedSpam == actualSpam) {
                correct++;
            }
        }

        return data.isEmpty() ? 0.0 : (double) correct / data.size();
    }
}
