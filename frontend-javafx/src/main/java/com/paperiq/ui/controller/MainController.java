package com.paperiq.ui.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;

import java.io.IOException;
import java.util.Objects;

public class MainController {
    @FXML private BorderPane root;
    @FXML private StackPane contentPane;

    @FXML
    private void initialize() {
        loadView("/fxml/DashboardView.fxml");
    }

    @FXML
    private void handleDashboard(ActionEvent event) {
        loadView("/fxml/DashboardView.fxml");
    }

    @FXML
    private void handleNewAnalysis(ActionEvent event) {
        loadView("/fxml/PlaceholderView.fxml", "New Analysis");
    }

    @FXML
    private void handleUpload(ActionEvent event) {
        loadView("/fxml/PlaceholderView.fxml", "Upload Question Paper");
    }

    @FXML
    private void handleResults(ActionEvent event) {
        loadView("/fxml/PlaceholderView.fxml", "Analysis Results");
    }

    @FXML
    private void handleQuestionBank(ActionEvent event) {
        loadView("/fxml/PlaceholderView.fxml", "Question Bank");
    }

    @FXML
    private void handleHistory(ActionEvent event) {
        loadView("/fxml/PlaceholderView.fxml", "Analysis History");
    }

    @FXML
    private void handleReports(ActionEvent event) {
        loadView("/fxml/PlaceholderView.fxml", "Reports");
    }

    @FXML
    private void handleSettings(ActionEvent event) {
        loadView("/fxml/PlaceholderView.fxml", "Settings");
    }

    @FXML
    private void handleExit(ActionEvent event) {
        System.exit(0);
    }

    private void loadView(String fxmlPath) {
        loadView(fxmlPath, null);
    }

    private void loadView(String fxmlPath, String title) {
        try {
            FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(getClass().getResource(fxmlPath)));
            Parent view = loader.load();
            if (title != null) {
                Node titleNode = view.lookup("#titleLabel");
                if (titleNode != null && titleNode instanceof javafx.scene.control.Label label) {
                    label.setText(title);
                }
            }
            contentPane.getChildren().setAll(view);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load screen: " + fxmlPath, e);
        }
    }
}
