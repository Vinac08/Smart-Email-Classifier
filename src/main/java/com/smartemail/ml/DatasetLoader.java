package com.smartemail.ml;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class DatasetLoader {

    private static final String HAM = "ham";
    private static final String SPAM = "spam";

    /**
     * @param path path to SMSSpamCollection
     * @return list of (isSpam, text)
     */
    public static List<LabeledMessage> load(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        List<LabeledMessage> out = new ArrayList<>(lines.size());
        for (String line : lines) {
            int tab = line.indexOf('\t');
            if (tab < 0) continue;
            String label = line.substring(0, tab).trim().toLowerCase();
            String text = line.substring(tab + 1).trim();
            if (text.isEmpty()) continue;
            boolean isSpam = SPAM.equals(label);
            if (!isSpam && !HAM.equals(label)) continue;
            out.add(new LabeledMessage(isSpam, text));
        }
        return out;
    }

    public static final class LabeledMessage {
        public final boolean spam;
        public final String text;

        public LabeledMessage(boolean spam, String text) {
            this.spam = spam;
            this.text = text;
        }
    }
}
