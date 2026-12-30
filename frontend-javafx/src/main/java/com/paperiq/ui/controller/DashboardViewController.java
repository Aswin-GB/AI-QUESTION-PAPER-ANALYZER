package com.paperiq.ui.controller;

import com.paperiq.ui.model.DashboardSummary;
import com.paperiq.ui.service.DashboardService;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DashboardViewController {
    private final DashboardService service = new DashboardService();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @FXML private Label totalPapersLabel;
    @FXML private Label totalQuestionsLabel;
    @FXML private Label easyLabel;
    @FXML private Label mediumLabel;
    @FXML private Label hardLabel;
    @FXML private PieChart difficultyChart;
    @FXML private BarChart<String, Number> comparisonChart;
    @FXML private ListView<String> recentHistoryList;

    @FXML
    private void initialize() {
        loadDashboard();
    }

    private void loadDashboard() {
        executor.submit(() -> {
            try {
                DashboardSummary dashboard = service.fetchDashboard();
                Platform.runLater(() -> populateDashboard(dashboard));
            } catch (IOException | InterruptedException ex) {
                Platform.runLater(() -> {
                    totalPapersLabel.setText("0");
                    totalQuestionsLabel.setText("0");
                    easyLabel.setText("0");
                    mediumLabel.setText("0");
                    hardLabel.setText("0");
                    recentHistoryList.setItems(FXCollections.observableArrayList("Backend unavailable. Start Spring Boot on port 8080."));
                });
            }
        });
    }

    private void populateDashboard(DashboardSummary dashboard) {
        totalPapersLabel.setText(String.valueOf(dashboard.totalPapers()));
        totalQuestionsLabel.setText(String.valueOf(dashboard.totalQuestions()));
        easyLabel.setText(String.valueOf(dashboard.easy()));
        mediumLabel.setText(String.valueOf(dashboard.medium()));
        hardLabel.setText(String.valueOf(dashboard.hard()));

        ObservableList<PieChart.Data> pieData = FXCollections.observableArrayList(
                new PieChart.Data("Easy", dashboard.easy()),
                new PieChart.Data("Medium", dashboard.medium()),
                new PieChart.Data("Hard", dashboard.hard())
        );
        difficultyChart.setData(pieData);

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Question count");
        series.getData().add(new XYChart.Data<>("Easy", dashboard.easy()));
        series.getData().add(new XYChart.Data<>("Medium", dashboard.medium()));
        series.getData().add(new XYChart.Data<>("Hard", dashboard.hard()));
        comparisonChart.getData().setAll(series);

        ObservableList<String> items = FXCollections.observableArrayList();
        if (dashboard.recentAnalyses().isEmpty()) {
            items.add("No analysis records yet. Upload a paper to begin.");
        } else {
            dashboard.recentAnalyses().forEach(item -> items.add(item.paperName() + " • " + item.totalQuestions() + " questions"));
        }
        recentHistoryList.setItems(items);
    }
}
