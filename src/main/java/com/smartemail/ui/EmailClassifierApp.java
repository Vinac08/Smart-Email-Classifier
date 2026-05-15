package com.smartemail.ui;

import com.smartemail.ml.EmailClassifier;
import com.smartemail.ml.ModelIO;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class EmailClassifierApp extends Application {

    private static final String MODEL_PATH = "models/email_model.bin";
    private static final String CSS_PATH = "/styles/app.css";

    private SceneConnector connector;
    private EmailClassifier classifier;

    private TextField fromField;
    private TextField subjectField;
    private TextArea bodyArea;

    // Buttons
    private Button classifyBtn;

    // Outputs
    private Label badgeLabel;
    private Label confidenceLabel;
    private ProgressBar confidenceBar;
    private ListView<String> signalsList;
    private TextArea explanationArea;

    @Override
    public void start(Stage stage) {
        classifier = loadModelSafely();

        Parent mainRoot = buildMainRoot();

        final SceneConnector[] ref = new SceneConnector[1];
        LandingPage landing = new LandingPage(() -> ref[0].showMain());
        Parent landingRoot = landing.build();

        ref[0] = new SceneConnector(stage, landingRoot, mainRoot, CSS_PATH);
        connector = ref[0];

        stage.setTitle("Smart Email Classifier");
        connector.showLanding();
        stage.show();

        setResultUI(null);
        updateClassifyButtonState();
    }

    private Parent buildMainRoot() {
        SplitPane root = new SplitPane();
        root.getItems().addAll(buildLeftPanel(), buildRightPanel());
        root.setDividerPositions(0.50);
        return root;
    }

    private Pane buildLeftPanel() {
        VBox left = new VBox(12);
        left.getStyleClass().add("panel");
        left.setPadding(new Insets(22));

        HBox header = new HBox(10);
        header.setAlignment(Pos.CENTER_LEFT);

        Button backBtn = new Button("← Back");
        backBtn.getStyleClass().addAll("btn", "btn-ghost");
        backBtn.setOnAction(e -> connector.showLanding());

        Label title = new Label("Smart Email Classifier");
        title.getStyleClass().add("title");

        header.getChildren().addAll(backBtn, title);

        Label subtitle = new Label(
                "Paste an email and classify it as Spam or Ham.\n" +
                "You will also see why the model decided that."
        );
        subtitle.getStyleClass().add("subtitle");

        // -------- Sender --------
        Label senderLabel = new Label("Sender");
        senderLabel.getStyleClass().add("sectionLabel");

        fromField = new TextField();
        fromField.setPromptText("Email address of the sender");
        fromField.getStyleClass().add("input");

        // -------- Subject --------
        Label subjectLabel = new Label("Subject");
        subjectLabel.getStyleClass().add("sectionLabel");

        subjectField = new TextField();
        subjectField.setPromptText("e.g., Urgent: Verify your account");
        subjectField.getStyleClass().add("input");

        // -------- Email --------
        Label bodyLabel = new Label("Email");
        bodyLabel.getStyleClass().add("sectionLabel");

        bodyArea = new TextArea();
        bodyArea.setPromptText("Paste the full email message here");
        bodyArea.setWrapText(true);
        bodyArea.setPrefRowCount(16);
        bodyArea.getStyleClass().add("textarea");

        fromField.textProperty().addListener((obs, o, n) -> updateClassifyButtonState());
        subjectField.textProperty().addListener((obs, o, n) -> updateClassifyButtonState());
        bodyArea.textProperty().addListener((obs, o, n) -> updateClassifyButtonState());

        HBox actions = new HBox(10);
        actions.setAlignment(Pos.CENTER_LEFT);

        classifyBtn = new Button("Classify");
        classifyBtn.getStyleClass().addAll("btn", "btn-primary");
        classifyBtn.setDefaultButton(true);
        classifyBtn.setOnAction(e -> onClassify());

        Button clearBtn = new Button("Clear");
        clearBtn.getStyleClass().addAll("btn", "btn-ghost");
        clearBtn.setOnAction(e -> onClear());

        actions.getChildren().addAll(classifyBtn, clearBtn);

        Label tip = new Label("Tip: The more complete the email content, the more accurate the result.");
        tip.getStyleClass().add("tip");
        tip.setWrapText(true);

        left.getChildren().addAll(
                header,
                subtitle,
                senderLabel,
                fromField,
                subjectLabel,
                subjectField,
                bodyLabel,
                bodyArea,
                actions,
                tip
        );

        return left;
    }

    private Pane buildRightPanel() {
        VBox right = new VBox(14);
        right.getStyleClass().add("panel");
        right.setPadding(new Insets(22));

        Label resultTitle = new Label("Result");
        resultTitle.getStyleClass().add("sectionTitle");

        VBox card = new VBox(12);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(16));

        HBox topRow = new HBox(10);
        topRow.setAlignment(Pos.CENTER_LEFT);

        badgeLabel = new Label("—");
        badgeLabel.getStyleClass().add("badge");

        confidenceLabel = new Label("Confidence: —");
        confidenceLabel.getStyleClass().add("muted");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button copyBtn = new Button("Copy");
        copyBtn.getStyleClass().addAll("btn", "btn-ghost");
        copyBtn.setOnAction(e -> onCopy());

        topRow.getChildren().addAll(badgeLabel, confidenceLabel, spacer, copyBtn);

        confidenceBar = new ProgressBar(0);
        confidenceBar.getStyleClass().add("progress");
        confidenceBar.setMaxWidth(Double.MAX_VALUE);

        Label signalsTitle = new Label("Top signals");
        signalsTitle.getStyleClass().add("sectionLabel");

        signalsList = new ListView<>();
        signalsList.getStyleClass().add("list");
        signalsList.setPrefHeight(150);

        Label whyTitle = new Label("Why this result?");
        whyTitle.getStyleClass().add("sectionLabel");

        explanationArea = new TextArea();
        explanationArea.setEditable(false);
        explanationArea.setWrapText(true);
        explanationArea.setPrefRowCount(10);
        explanationArea.getStyleClass().add("textarea");

        card.getChildren().addAll(
                topRow,
                confidenceBar,
                signalsTitle,
                signalsList,
                whyTitle,
                explanationArea
        );

        right.getChildren().addAll(resultTitle, card);
        return right;
    }


    private void updateClassifyButtonState() {
        boolean hasInput =
                !safe(fromField.getText()).isBlank() ||
                !safe(subjectField.getText()).isBlank() ||
                !safe(bodyArea.getText()).isBlank();

        classifyBtn.setDisable(!hasInput);
    }


    private void onClassify() {
        if (classifier == null) {
            showError("Model not loaded",
                    "Run training to generate the model file, then restart the app.");
            return;
        }

        String combined = buildCombinedEmail(
                safe(fromField.getText()),
                safe(subjectField.getText()),
                safe(bodyArea.getText())
        );

        EmailClassifier.ClassificationDetails details;
        try {
            details = classifier.classifyWithDetails(combined);
        } catch (Exception ex) {
            showError("Classification failed", ex.getMessage());
            return;
        }

        setResultUI(details);
    }

    private void onClear() {
        fromField.clear();
        subjectField.clear();
        bodyArea.clear();
        setResultUI(null);
        updateClassifyButtonState();
    }

    private void onCopy() {
        ClipboardContent content = new ClipboardContent();
        content.putString(
                "Result: " + badgeLabel.getText() + "\n" +
                confidenceLabel.getText() + "\n\n" +
                explanationArea.getText()
        );
        Clipboard.getSystemClipboard().setContent(content);
        showInfo("Copied", "Result copied to clipboard.");
    }


    private void setResultUI(EmailClassifier.ClassificationDetails details) {
        if (details == null) {
            badgeLabel.setText("—");
            badgeLabel.getStyleClass().removeAll("badge-spam", "badge-ham");
            confidenceLabel.setText("Confidence: —");
            confidenceBar.setProgress(0);
            signalsList.getItems().setAll("No classification yet.");
            explanationArea.clear();
            return;
        }

        badgeLabel.setText(details.label.toUpperCase());
        badgeLabel.getStyleClass().removeAll("badge-spam", "badge-ham");
        badgeLabel.getStyleClass().add(
                "SPAM".equalsIgnoreCase(details.label) ? "badge-spam" : "badge-ham"
        );

        double conf = clamp01(details.confidence);
        confidenceBar.setProgress(conf);
        confidenceLabel.setText("Confidence: " + String.format("%.1f%%", conf * 100));

        List<String> signals =
                "SPAM".equalsIgnoreCase(details.label)
                        ? keepSpamOnly(details.topSignals)
                        : details.topSignals;

        signalsList.getItems().setAll(
                (signals == null || signals.isEmpty())
                        ? List.of("No strong signals found.")
                        : signals
        );

        explanationArea.setText(details.explanation);
    }


    private EmailClassifier loadModelSafely() {
        try {
            File f = new File(MODEL_PATH);
            if (!f.exists()) return null;
            return new EmailClassifier(ModelIO.load(Path.of(MODEL_PATH)));
        } catch (Exception e) {
            return null;
        }
    }

    private static String buildCombinedEmail(String from, String subject, String body) {
        return (from.isBlank() ? "" : "from: " + from + "\n")
             + (subject.isBlank() ? "" : "subject: " + subject + "\n")
             + body;
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private static double clamp01(double x) {
        return Math.max(0, Math.min(1, x));
    }

    private static List<String> keepSpamOnly(List<String> signals) {
        if (signals == null) return List.of();
        List<String> out = new ArrayList<>();
        for (String s : signals) {
            String t = s.toLowerCase();
            if (t.contains("urgent") || t.contains("verify") || t.contains("account")
                    || t.contains("click") || t.contains("password")
                    || t.contains("bank") || t.contains("payment")) {
                out.add(s);
            }
        }
        return out.isEmpty() ? signals : out;
    }

    private void showInfo(String title, String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION, msg, ButtonType.OK);
        a.setTitle(title);
        a.setHeaderText(title);
        a.showAndWait();
    }

    private void showError(String title, String msg) {
        Alert a = new Alert(Alert.AlertType.ERROR, msg, ButtonType.OK);
        a.setTitle(title);
        a.setHeaderText(title);
        a.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
