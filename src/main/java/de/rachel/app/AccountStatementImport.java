package de.rachel.app;

import java.io.File;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import de.rachel.app.datamodels.AccountStatementImportRow;
import de.rachel.app.util.InputFormatters;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;

import org.controlsfx.control.SearchableComboBox;

public class AccountStatementImport {
  private Connection dbConnection = null;
  private ObservableList<AccountStatementImportRow> accountStatementImportData = FXCollections.observableArrayList();

  @FXML private TableView<AccountStatementImportRow> tableAccountStatementImport;
  @FXML private TableColumn<AccountStatementImportRow, LocalDate> colValueDate;
  @FXML private TableColumn<AccountStatementImportRow, String> colCdtDbtIndicator;
  @FXML private TableColumn<AccountStatementImportRow, Double> colAmount;
  @FXML private TableColumn<AccountStatementImportRow, String> colComment;
  @FXML private TableColumn<AccountStatementImportRow, String> colCdtDbtName;
  @FXML private TableColumn<AccountStatementImportRow, LocalDate> colBillingMonth;
  @FXML private TableColumn<AccountStatementImportRow, String> colBookingEvent;
  @FXML private Label iban;
  @FXML private Button openAccountStatementButton;
  @FXML private Button importDataButton;
  @FXML private DatePicker dateFrom;
  @FXML private DatePicker dateTo;
  private SearchableComboBox<String> bookingEventComboBox;
  private ObservableList<String> bookingEvents = FXCollections.observableArrayList();
  private TableCell<AccountStatementImportRow, String> activeEditingCell;
  private boolean syncingComboBoxValue = false;
  private record ExistTransactionsInTimerangeRow(LocalDate valueDate, String cdtDbtInd, Double amount) {};

  @FXML
  public void initialize() {
    ContextMenu sharedContextMenu = createContextMenu(tableAccountStatementImport, null);
    tableAccountStatementImport.setContextMenu(sharedContextMenu);

    tableAccountStatementImport.setRowFactory(tableView -> {
      TableRow<AccountStatementImportRow> tableRow = new TableRow<>();
      ContextMenu tableRowMenu = createContextMenu(tableView, tableRow);

      tableRow.contextMenuProperty().bind(
          javafx.beans.binding.Bindings.when(tableRow.emptyProperty())
              .then(sharedContextMenu)
              .otherwise(tableRowMenu));

      return tableRow;
    });

    bookingEventComboBox = new SearchableComboBox<String>(bookingEvents);
    bookingEventComboBox.setStyle("-fx-font-size: 9px;");
    bookingEventComboBox.valueProperty().addListener((observable, oldValue, newValue) -> {
        if (syncingComboBoxValue || newValue == null) {
            return;
        }
        if (activeEditingCell != null && activeEditingCell.isEditing()) {
            TableCell<AccountStatementImportRow, String> cell = activeEditingCell;
            activeEditingCell = null;
            cell.commitEdit(newValue);
        }
    });

    colValueDate.setCellValueFactory(cellData -> cellData.getValue().valueDateProperty());
    colValueDate.setCellFactory(column -> new TableCell<>() {
      @Override
      protected void updateItem(LocalDate item, boolean empty) {
        super.updateItem(item, empty);

        setText(null);
        setGraphic(null);
        setStyle("");

        if (empty || item == null) {
          return;
        }

        setText(InputFormatters.GERMAN_DATE_CONVERTER.toString(item));

        AccountStatementImportRow row = getTableRow() != null ? getTableRow().getItem() : null;
        boolean markRed = row != null && row.getDublicateStatus();

        if (markRed) {
          setStyle("-fx-background-color: #f8d7da; -fx-text-fill: #842029;");
        }
      }
    });

    colCdtDbtIndicator.setCellValueFactory(cellData -> cellData.getValue().cdtDbtIndicatorProperty());
    colAmount.setCellValueFactory(cellData -> cellData.getValue().amountProperty().asObject());
    colAmount.setCellFactory(column -> new TextFieldTableCell<>(InputFormatters.GERMAN_DOUBLE_CONVERTER) {
      @Override
      public void updateItem(Double item, boolean empty) {
        super.updateItem(item, empty);
        setAlignment(Pos.CENTER_RIGHT);
      }
    });

    colComment.setCellValueFactory(cellData -> cellData.getValue().commentProperty());
    colComment.setCellFactory(column -> new TableCell<>() {
      private TextField textField;
      private boolean committing = false;
      private boolean cancelledByEscape = false;

      @Override
      public void startEdit() {
        if (!isEditable() || !getTableView().isEditable()) {
          return;
        }
        super.startEdit();
        if (textField == null) {
          createTextField();
        }
        cancelledByEscape = false;
        committing = false;
        String current = getItem() == null ? "" : getItem();
        textField.setText(current);
        setText(null);
        setGraphic(textField);
        textField.requestFocus();
        textField.selectAll();
      }

      @Override
      public void cancelEdit() {
        if (isEditing() && !cancelledByEscape && !committing && textField != null) {
          String currentText = textField.getText();
          String originalText = getItem() == null ? "" : getItem();
          if (!currentText.equals(originalText)) {
            commitEdit(currentText);
            return;
          }
        }
        super.cancelEdit();
        setText(getItem());
        setGraphic(null);
      }

      @Override
      public void commitEdit(String newValue) {
        if (committing) {
          return;
        }
        committing = true;
        super.commitEdit(newValue);
        setText(newValue);
        setGraphic(null);
        committing = false;
      }

      @Override
      protected void updateItem(String item, boolean empty) {
        super.updateItem(item, empty);

        if (empty) {
          setText(null);
          setGraphic(null);
          setStyle("");
          return;
        }

        if (isEditing()) {
          setText(null);
          setGraphic(textField);
          setStyle("");
        } else {
          setText(item);
          if (item.length() > 500) {
            setStyle("-fx-background-color: #a19e9e;");
          } else {
            setStyle("");
          }
          setGraphic(null);
        }
      }

      private void createTextField() {
        textField = new TextField();

        textField.setOnAction(event -> {
          commitEdit(textField.getText());
          event.consume();
        });

        textField.setOnKeyPressed(event -> {
          if (event.getCode() == javafx.scene.input.KeyCode.ESCAPE) {
            cancelledByEscape = true;
            cancelEdit();
            event.consume();
          }
        });

        textField.focusedProperty().addListener((obs, wasFocused, isNowFocused) -> {
          if (wasFocused && !isNowFocused && !cancelledByEscape && !committing) {
            String currentText = textField.getText();
            String originalText = getItem() == null ? "" : getItem();
            if (!currentText.equals(originalText)) {
              commitEdit(currentText);
            }
          }
        });
      }
    });
    colComment.setOnEditCommit(event -> {
      event.getRowValue().setComment(event.getNewValue());
    });

    colCdtDbtName.setCellValueFactory(cellData -> cellData.getValue().cdtDbtNameProperty());

    colBillingMonth.setCellValueFactory(cellData -> cellData.getValue().billingMonthProperty());
    colBillingMonth.setCellFactory(col -> new TextFieldTableCell<>(InputFormatters.GERMAN_DATE_CONVERTER) {
      @Override
      public void startEdit() {
        super.startEdit();

        if (isEditing() && getGraphic() instanceof TextField dateEditTextField) {
          dateEditTextField.setTextFormatter(new TextFormatter<>(InputFormatters.DATE_MASK_FILTER));
        }
      }
    });
    colBillingMonth.setOnEditCommit(event -> {
      LocalDate newValue = event.getNewValue();

      if (newValue == null) {
        event.getTableView().refresh();
        return;
      }

      event.getRowValue().setBillingMonth(newValue);
    });

    colBookingEvent.setCellValueFactory(cellData -> cellData.getValue().bookingEventProperty());
    colBookingEvent.setCellFactory(col -> new TableCell<>() {
      @Override
      public void startEdit() {
        if (!isEditable() || !getTableView().isEditable() || !getTableColumn().isEditable()) {
          return;
        }
        super.startEdit();

        if (!isEmpty()) {
          activeEditingCell = this;
          syncingComboBoxValue = true;
          try {
            bookingEventComboBox.setValue(getItem());
          } finally {
            syncingComboBoxValue = false;
          }
          setText(null);
          setGraphic(bookingEventComboBox);
          bookingEventComboBox.requestFocus();
        }
      }

      @Override
      public void cancelEdit() {
        if (activeEditingCell == this) {
          activeEditingCell = null;
        }
        super.cancelEdit();
        setText(formatItem(getItem()));
        setGraphic(null);
      }

      @Override
      public void commitEdit(String newValue) {
        if (activeEditingCell == this) {
          activeEditingCell = null;
        }
        super.commitEdit(newValue);
        setText(formatItem(newValue));
        setGraphic(null);
      }

      @Override
      protected void updateItem(String item, boolean empty) {
        super.updateItem(item, empty);

        if (empty || item == null) {
          setText(null);
          setGraphic(null);
        } else if (isEditing()) {
          bookingEventComboBox.setValue(item);
          setText(null);
          setGraphic(bookingEventComboBox);
        } else {
          setText(formatItem(item));
          setGraphic(null);
        }
      }

      private String formatItem(String item) {
        return item == null ? "" : item;
      }
    });
    colBookingEvent.setOnEditCommit(event -> {
      String newValue = event.getNewValue();

      if (newValue == null) {
        event.getTableView().refresh();
        return;
      }

      event.getRowValue().setBookingEvent(newValue);
    });

    tableAccountStatementImport.setItems(accountStatementImportData);

    dateFrom.valueProperty().addListener((observable, oldDate, newDate) -> {
      // newDate kann null sein (z. B. wenn das Eingabefeld geleert wurde)
      if (newDate != null) {
        dateTo.setDisable(false);
      }
    });

    dateTo.valueProperty().addListener((observable, oldDate, newDate) -> {
      // newDate kann null sein (z. B. wenn das Eingabefeld geleert wurde)
      if (newDate != null) {
        if (newDate.isAfter(dateFrom.getValue())) {
          filterAccountStatementImportData(dateFrom.getValue(), dateTo.getValue());
          if (accountStatementImportData.size() < 1) {
            importDataButton.setDisable(true);
            dateFrom.setValue(null);
            dateFrom.setDisable(true);
            dateTo.setValue(null);
            dateTo.setDisable(true);
          }
        } else {
          dateFrom.setValue(null);
          dateTo.setValue(null);
          dateTo.setDisable(true);
        }
      }
    });
  }

  AccountStatementImport(Connection dbConnection) {
    this.dbConnection = dbConnection;
  }

  private ObservableList<String> getBookingEvents(boolean isJointAccount) {
    DBTools getter = new DBTools(dbConnection);
    ObservableList<String> bookingEvents = FXCollections.observableArrayList();

    if (isJointAccount) {
      getter.select("""
          SELECT ha_kategorie_id id, kategoriebezeichnung bez
          FROM ha_kategorie
          ORDER BY 2
          """);
    } else {
      getter.select("""
          SELECT ereigniss_id id, ereigniss_krzbez bez
          FROM kontenereignisse
          WHERE gueltig = TRUE
          ORDER BY 2
          """);
    }

    try {
      getter.beforeFirst();

      while (getter.next()) {
        bookingEvents.add(getter.getString("bez") + " (" + getter.getInt("id") + ")");
      }

    } catch (Exception e) {
      System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
          + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
    }

    return bookingEvents;
  }

  @FXML
  private void openAccountStatement(ActionEvent event) {
    List<ExistTransactionsInTimerangeRow> existTransactions = new ArrayList<>();

    if (event.getSource() instanceof Button sourceNode && sourceNode.getScene() != null) {
      Window window = sourceNode.getScene().getWindow();
      if (window instanceof Stage stage) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Datei auswählen");
        fileChooser.setInitialDirectory(new File(System.getProperty("user.home")));
        fileChooser.getExtensionFilters().addAll(
          new FileChooser.ExtensionFilter("Kontoauszüge", "*.csv", "*.CSV", "*.zip", "*.ZIP", "*.xml", "*.XML")
        );

        File selectedFile = fileChooser.showOpenDialog(stage);

        ReadCamt accountStatement = new ReadCamt(selectedFile, dbConnection);

        if (accountStatement.getAccountStatementTransactionCount() > 0) {
          // once we know whether account ist joint or not, we can fill the combobox with the correct events
          bookingEvents.setAll(getBookingEvents(accountStatement.isJointAccount()));

          if (existTransactions.size() > 0 ) existTransactions.clear();
          existTransactions.addAll(getExistTransacitonsInRange(accountStatement.getOldesValueDate(), accountStatement.getYoungestValueDate(), accountStatement.getAccountId()));

          accountStatementImportData.setAll(accountStatement.getBuchungen());
          markExistTransactions(existTransactions);
          iban.setText("IBAN: " + accountStatement.getIbanFormatted());
          importDataButton.setDisable(false);
          dateFrom.setDisable(false);
        } else {
          importDataButton.setDisable(true);
          dateFrom.setValue(null);
          dateTo.setValue(null);
        }

      }
    }
  }

  @FXML
  private void importAccountStatementData(ActionEvent event) {

  }

  private void filterAccountStatementImportData(LocalDate from, LocalDate to) {
    // remove all ListElements that are not in the Timerange

    for (int iRow = 0; iRow < accountStatementImportData.size(); iRow++) {
      // if is not in the timerange, remove it
      if (accountStatementImportData.get(iRow).getvalueDate().isBefore(from) || accountStatementImportData.get(iRow).getvalueDate().isAfter(to)) {
        accountStatementImportData.remove(iRow);
        // because we delete one Row in the array and the row after move to the actual
        // index, wie must go on on the same index,
        iRow--;
      }
    }
  }

  private List<ExistTransactionsInTimerangeRow> getExistTransacitonsInRange(LocalDate from, LocalDate to, int accountId) {
    /**
     * We need to check every transaction from the imported bank statement against
     *  potential duplicates that have already been processed. Since we do not want
     *  to perform a database query for every single transaction, we retrieve the
     * previously imported entries—covering the same minimum and maximum time range
     * as the bank statement—from the database and compare them in memory.
     */
    DBTools getter = new DBTools(dbConnection);
    List<ExistTransactionsInTimerangeRow> existTransactions = new ArrayList<>();

    getter.select("""
        SELECT datum, soll_haben, betrag
        FROM transaktionen
        WHERE konten_id = %d
        AND datum BETWEEN '%s' AND '%s'
        ORDER BY 1,2
        """.formatted(accountId, from, to));


    try {
      getter.beforeFirst();

      while (getter.next()) {
        existTransactions.add(new ExistTransactionsInTimerangeRow(LocalDate.parse(getter.getString("datum"), DateTimeFormatter.ISO_LOCAL_DATE), getter.getString("soll_haben"), getter.getDouble("betrag")));
      }

    } catch (Exception e) {
      System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
          + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
    }

    return existTransactions;
  }

  private void markExistTransactions(List<ExistTransactionsInTimerangeRow> existTransactions) {
    for (AccountStatementImportRow accountStatement : accountStatementImportData) {
      for (ExistTransactionsInTimerangeRow existTransaction : existTransactions ) {
        if (accountStatement.getvalueDate().isEqual(existTransaction.valueDate())  && accountStatement.getCdtDbtIndicator().equals(existTransaction.cdtDbtInd())) {
          accountStatement.setDublicateStaus(true);
          break;
        }
      }
    }
  }

  private ContextMenu createContextMenu(TableView<AccountStatementImportRow> table, TableRow<AccountStatementImportRow> tableRow) {
    ContextMenu menu = new ContextMenu();

    // --- Zeilenbezogene Einträge ---
    MenuItem deleteItem = new MenuItem("Zeile löschen");
    MenuItem nullLiqui = new MenuItem("aktuellen Liqui=>NULL");

    deleteItem.setOnAction(event -> {
      AccountStatementImportRow item = resolveRowItem(table, tableRow);
      if (item != null) {
        table.getItems().remove(item);
      }
    });


    nullLiqui.setOnAction(event -> {
      AccountStatementImportRow item = resolveRowItem(table, tableRow);
      if (item != null) {
        tableRow.getItem().setBillingMonth(null);
      }
    });

    if (tableRow != null) {
      nullLiqui.disableProperty().bind(tableRow.emptyProperty());
      deleteItem.disableProperty().bind(tableRow.emptyProperty());
    } else {
      nullLiqui.setDisable(true);
      deleteItem.setDisable(true);
    }

    // --- Tabellenbezogene (globale) Einträge ---
    MenuItem nullAllLiqui = new MenuItem("alle Liqui=>NULL");

    nullAllLiqui.setOnAction(event -> {
      for (int actualRow = 0; actualRow < accountStatementImportData.size(); actualRow++) {
        accountStatementImportData.get(actualRow).setBillingMonth(null);
      }
    });


    menu.getItems().addAll(
        deleteItem,
        nullLiqui,
        new SeparatorMenuItem(),
        nullAllLiqui);

    return menu;
  }

  private AccountStatementImportRow resolveRowItem(TableView<AccountStatementImportRow> table, TableRow<AccountStatementImportRow> tableRow) {
    if (tableRow != null && !tableRow.isEmpty() && tableRow.getItem() != null) {
      return tableRow.getItem();
    }
    return table.getSelectionModel().getSelectedItem();
  }
}
