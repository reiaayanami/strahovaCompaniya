package org.example.javafxproject;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.util.stream.Collectors;

public class MainController {

    @FXML private TableView<Contract>              contractsTable;
    @FXML private TableColumn<Contract, Integer>   colId;
    @FXML private TableColumn<Contract, LocalDate> colDate;
    @FXML private TableColumn<Contract, Double>    colAmount;
    @FXML private TableColumn<Contract, Double>    colRate;
    @FXML private TableColumn<Contract, String>    colBranch;
    @FXML private TableColumn<Contract, String>    colType;
    @FXML private TableColumn<Contract, Double>    colPremium;

    @FXML private DatePicker              datePicker;
    @FXML private TextField               txtAmount;
    @FXML private TextField               txtRate;
    @FXML private ComboBox<Branch>        comboBranch;
    @FXML private ComboBox<InsuranceType> comboType;
    @FXML private Label                   lblPremium;

    @FXML private TextField        searchField;
    @FXML private ComboBox<String> filterCombo;

    @FXML private PieChart                     pieChart;
    @FXML private BarChart<String, Number>     barChart;

    @FXML private Label statusLabel;

    private final ContractDAO dao = new ContractDAO();
    private ObservableList<Contract> allContracts;
    private FilteredList<Contract>   filteredContracts;

    @FXML
    public void initialize() {
        colId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colDate.setCellValueFactory(new PropertyValueFactory<>("date"));
        colBranch.setCellValueFactory(new PropertyValueFactory<>("branchName"));
        colType.setCellValueFactory(new PropertyValueFactory<>("typeName"));
        colAmount.setCellValueFactory(new PropertyValueFactory<>("amount"));
        colRate.setCellValueFactory(new PropertyValueFactory<>("rate"));
        colPremium.setCellValueFactory(new PropertyValueFactory<>("premium"));

        colAmount.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                setText(empty || val == null ? null : String.format("%.2f", val));
            }
        });
        colRate.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                setText(empty || val == null ? null : String.format("%.2f", val));
            }
        });
        colPremium.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                setText(empty || val == null ? null : String.format("%.2f", val));
            }
        });

        allContracts = dao.getAllContracts();
        filteredContracts = new FilteredList<>(allContracts, p -> true);
        contractsTable.setItems(filteredContracts);

        comboBranch.setItems(dao.getBranches());
        comboType.setItems(dao.getTypes());

        ObservableList<String> branchNames = FXCollections.observableArrayList("Всі філії");
        dao.getBranches().forEach(b -> branchNames.add(b.getName()));
        filterCombo.setItems(branchNames);
        filterCombo.setValue("Всі філії");

        txtAmount.textProperty().addListener((obs, old, val) -> recalcPremium());
        txtRate.textProperty().addListener((obs, old, val)   -> recalcPremium());

        txtAmount.textProperty().addListener((obs, old, val) -> {
            if (!val.matches("\\d*\\.?\\d*")) txtAmount.setText(old);
        });
        txtRate.textProperty().addListener((obs, old, val) -> {
            if (!val.matches("\\d*\\.?\\d*")) txtRate.setText(old);
        });

        searchField.textProperty().addListener((obs, old, val) -> applyFilter());

        updateStatus();
        refreshCharts();
    }

    private void recalcPremium() {
        try {
            double amount  = Double.parseDouble(txtAmount.getText().trim());
            double rate    = Double.parseDouble(txtRate.getText().trim());
            double premium = Math.round((amount * rate / 100.0) * 100.0) / 100.0;
            lblPremium.setText(String.format("%.2f ₴", premium));
        } catch (NumberFormatException e) {
            lblPremium.setText("0.00 ₴");
        }
    }

    @FXML
    public void handleSaveContract() {
        LocalDate date     = datePicker.getValue();
        Branch branch      = comboBranch.getValue();
        InsuranceType type = comboType.getValue();
        String amountStr   = txtAmount.getText().trim();
        String rateStr     = txtRate.getText().trim();

        if (date == null || branch == null || type == null
                || amountStr.isEmpty() || rateStr.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Помилка", "Заповніть усі поля!");
            return;
        }
        if (date.isAfter(LocalDate.now())) {
            showAlert(Alert.AlertType.ERROR, "Помилка", "Дата не може бути з майбутнього!");
            return;
        }
        double amount = Double.parseDouble(amountStr);
        double rate   = Double.parseDouble(rateStr);
        if (amount <= 0 || rate <= 0) {
            showAlert(Alert.AlertType.ERROR, "Помилка", "Сума та ставка мають бути більше нуля!");
            return;
        }

        boolean ok = dao.addContract(date, amount, rate, branch.getId(), type.getId());
        if (ok) {
            allContracts.setAll(dao.getAllContracts());
            clearForm();
            refreshCharts();
            updateStatus();
            showAlert(Alert.AlertType.INFORMATION, "Успіх", "Договір успішно збережено!");
        } else {
            showAlert(Alert.AlertType.ERROR, "Помилка", "Не вдалося зберегти договір.");
        }
    }

    private void clearForm() {
        datePicker.setValue(null);
        txtAmount.clear();
        txtRate.clear();
        comboBranch.setValue(null);
        comboType.setValue(null);
        lblPremium.setText("0.00 ₴");
    }

    @FXML
    public void applyFilter() {
        String search = searchField.getText().toLowerCase().trim();
        String branch = filterCombo.getValue();

        filteredContracts.setPredicate(c -> {
            boolean matchSearch = search.isEmpty()
                    || String.valueOf(c.getId()).contains(search)
                    || c.getBranchName().toLowerCase().contains(search)
                    || c.getTypeName().toLowerCase().contains(search);
            boolean matchBranch = branch == null || branch.equals("Всі філії")
                    || c.getBranchName().equals(branch);
            return matchSearch && matchBranch;
        });
        updateStatus();
    }

    @FXML public void showAllContracts() {
        searchField.clear();
        filterCombo.setValue("Всі філії");
        filteredContracts.setPredicate(p -> true);
        updateStatus();
    }

    @FXML public void showActiveContracts() {
        filteredContracts.setPredicate(c -> !c.getDate().isBefore(LocalDate.now().minusYears(1)));
        updateStatus();
    }

    @FXML public void showExpiredContracts() {
        filteredContracts.setPredicate(c -> c.getDate().isBefore(LocalDate.now().minusYears(1)));
        updateStatus();
    }

    @FXML public void showInsuranceTypes() {
        String types = dao.getTypes().stream()
                .map(InsuranceType::getTypeName)
                .collect(Collectors.joining("\n• ", "• ", ""));
        showAlert(Alert.AlertType.INFORMATION, "Типи страхування", types);
    }

    @FXML public void showReports() {
        refreshCharts();
        showAlert(Alert.AlertType.INFORMATION, "Звіти", "Графіки оновлено! Перейдіть на вкладку «Аналітика».");
    }

    @FXML
    public void exportToTxt() {
        if (filteredContracts.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Експорт", "Немає даних для експорту!");
            return;
        }
        File file = new File("contracts_export.txt");
        try (PrintWriter writer = new PrintWriter(file)) {
            writer.println("ЗВІТ: СПИСОК ДОГОВОРІВ СТРАХУВАННЯ");
            writer.println("Дата експорту: " + LocalDate.now());
            writer.println("=".repeat(90));
            writer.printf("%-5s | %-12s | %-22s | %-25s | %-10s | %-8s | %-10s%n",
                    "№", "Дата", "Філія", "Вид страхування", "Сума (₴)", "Ставка", "Премія (₴)");
            writer.println("-".repeat(90));
            for (Contract c : filteredContracts) {
                writer.printf("%-5d | %-12s | %-22s | %-25s | %-10.2f | %-8.2f | %-10.2f%n",
                        c.getId(), c.getDate(), c.getBranchName(), c.getTypeName(),
                        c.getAmount(), c.getRate(), c.getPremium());
            }
            showAlert(Alert.AlertType.INFORMATION, "Експорт",
                    "Файл збережено:\n" + file.getAbsolutePath());
        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR, "Помилка", "Не вдалося зберегти файл.");
        }
    }

    private void refreshCharts() {
        if (pieChart != null) {
            ObservableList<PieChart.Data> pieData = FXCollections.observableArrayList();
            allContracts.stream()
                    .collect(Collectors.groupingBy(Contract::getTypeName, Collectors.counting()))
                    .forEach((type, count) -> pieData.add(new PieChart.Data(type, count)));
            pieChart.setData(pieData);
        }

        if (barChart != null) {
            barChart.getData().clear();
            XYChart.Series<String, Number> series = new XYChart.Series<>();
            series.setName("Страхова сума");
            dao.getStatisticsByBranch().forEach(row ->
                    series.getData().add(
                            new XYChart.Data<>(row[0], Double.parseDouble(row[1]))));
            barChart.getData().add(series);
        }
    }

    private void updateStatus() {
        if (statusLabel != null)
            statusLabel.setText("Договорів: " + filteredContracts.size());
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}