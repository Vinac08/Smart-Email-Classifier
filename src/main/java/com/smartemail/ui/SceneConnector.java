package com.smartemail.ui;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public final class SceneConnector {

    private final Stage stage;
    private final Scene landingScene;
    private final Scene mainScene;

    public SceneConnector(Stage stage, Parent landingRoot, Parent mainRoot, String cssResourcePath) {
        this.stage = stage;

        landingScene = new Scene(landingRoot, 1200, 720);
        mainScene = new Scene(mainRoot, 1200, 720);

        var css = SceneConnector.class.getResource(cssResourcePath);
        if (css != null) {
            landingScene.getStylesheets().add(css.toExternalForm());
            mainScene.getStylesheets().add(css.toExternalForm());
        }
    }

    public void showLanding() {
        stage.setScene(landingScene);
    }

    public void showMain() {
        stage.setScene(mainScene);
    }
}
