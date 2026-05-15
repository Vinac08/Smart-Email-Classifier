package com.smartemail.ml;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public final class ModelIO {

    public static final String DEFAULT_MODEL_PATH = "models/email_model.bin";

    public static final class SavedModel implements Serializable {
        private static final long serialVersionUID = 2L;

        public Map<String, Integer> vocabulary;
        public double[] idf;
        public double[] weights;
        public double intercept;

        public double logPriorSpam;
        public double logPriorHam;

        public double[] logProbWordGivenSpam;
        public double[] logProbWordGivenHam;

        public SavedModel() {
            this.vocabulary = new HashMap<>();
            this.idf = new double[0];
            this.weights = new double[0];
            this.intercept = 0.0;
            this.logProbWordGivenSpam = null;
            this.logProbWordGivenHam = null;
        }
    }

    public static void save(SavedModel model, Path path) throws IOException {
        Path parent = path.getParent();
        if (parent != null && Files.notExists(parent)) {
            Files.createDirectories(parent);
        }
        try (ObjectOutputStream oos = new ObjectOutputStream(Files.newOutputStream(path))) {
            oos.writeObject(model);
        }
    }

    @SuppressWarnings("unchecked")
    public static SavedModel load(Path path) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(Files.newInputStream(path))) {
            return (SavedModel) ois.readObject();
        }
    }
}
