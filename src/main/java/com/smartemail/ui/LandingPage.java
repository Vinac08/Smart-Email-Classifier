package com.smartemail.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
public final class LandingPage {

    private final Runnable onStart;

    public LandingPage(Runnable onStart) {
        this.onStart = onStart;
    }

    public Parent build() {
        StackPane root = new StackPane();
        root.getStyleClass().add("landing-root");

        VBox content = new VBox(16);
        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(40));
        content.setMaxWidth(760);
        content.getStyleClass().add("landing-center");

        Label title = new Label("Phishing Email Detector");
        title.getStyleClass().add("landing-headline");
        title.setWrapText(true);

        Label subtitle = new Label("Spot risky emails quickly with a simple, privacy-respecting tool.");
        subtitle.getStyleClass().add("landing-section-body");
        subtitle.setWrapText(true);

        VBox card = new VBox(14);
        card.getStyleClass().add("landing-card");
        card.setPadding(new Insets(18));

        card.getChildren().addAll(
                section("What is Phishing?",
                        "Phishing is a scam where attackers pretend to be a trusted person or brand to trick you into sharing sensitive information. " +
                                "These messages often create urgency (\"your account will be suspended\") and include suspicious links or attachments."),

                section("Why this tool?",
                        "• Quick signals to help you decide fast\n" +
                                "• Clear explanations (not robotic)\n" +
                                "• Privacy-first: we analyze what you paste and don’t store it"),

                section("How it works",
                        "1) Paste the email (From + Subject + Body)\n" +
                                "2) Click Classify\n" +
                                "3) Review confidence + top signals and decide what to do next"),

                section("Privacy",
                        "We only use what you paste to generate the current analysis. We don’t store your emails after you close the app.")
        );
        HBox ctas = new HBox(10);
        ctas.setAlignment(Pos.CENTER);

        Button startBtn = new Button("Try it now");
        startBtn.getStyleClass().addAll("btn", "btn-primary");
        startBtn.setOnAction(e -> onStart.run());

        Button secondaryBtn = new Button("Open classifier");
        secondaryBtn.getStyleClass().addAll("btn", "btn-ghost");
        secondaryBtn.setOnAction(e -> onStart.run());

        ctas.getChildren().addAll(startBtn, secondaryBtn);

        content.getChildren().addAll(title, subtitle, card, ctas);

        root.getChildren().add(content);
        StackPane.setAlignment(content, Pos.CENTER);

        return root;
    }

    private VBox section(String title, String body) {
        VBox box = new VBox(6);

        Label t = new Label(title);
        t.getStyleClass().add("landing-section-title");

        Label b = new Label(body);
        b.getStyleClass().add("landing-section-body");
        b.setWrapText(true);

        box.getChildren().addAll(t, b);
        return box;
    }
}
