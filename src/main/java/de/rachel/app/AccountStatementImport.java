package de.rachel.app;

import java.io.File;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;

import de.rachel.app.datamodels.AccountStatementImportRow;
import de.rachel.app.util.InputFormatters;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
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

  @FXML
  public void initialize() {
    // todo combobox has to fill when accountstatement is load
    // and we know what iban we use
    bookingEventComboBox = new SearchableComboBox<String>();

    colValueDate.setCellValueFactory(cellData -> cellData.getValue().valueDateProperty());
    colCdtDbtIndicator.setCellValueFactory(cellData -> cellData.getValue().cdtDbtIndicatorProperty());
    colAmount.setCellValueFactory(cellData -> cellData.getValue().amountProperty().asObject());

    colComment.setCellValueFactory(cellData -> cellData.getValue().commentProperty());
    colComment.setCellFactory(TextFieldTableCell.forTableColumn());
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

      // Instanz-Initialisierungsblock dieser anonymen TableCell-Klasse:
      // Läuft einmal pro neu erzeugter TableCell, sobald das Feld comboBox steht.
      {
        // Auswahl übernehmen, sobald ein Eintrag gewählt wird
        bookingEventComboBox.valueProperty().addListener((observable, oldValue, newValue) -> {
          if (isEditing() && newValue != null) {
            commitEdit(newValue);
          }
        });
      }

      @Override
      public void startEdit() {
        if (!isEditable() || !getTableView().isEditable() || !getTableColumn().isEditable()) {
          return;
        }
        super.startEdit();

        bookingEventComboBox.setValue(getItem());
        setText(null);
        setGraphic(bookingEventComboBox);
        bookingEventComboBox.requestFocus();
      }

      @Override
      public void cancelEdit() {
        super.cancelEdit();
        setText(formatItem(getItem()));
        setGraphic(null);
      }

      @Override
      public void commitEdit(String newValue) {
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

  private ObservableList<String> getBookingEvents() {
    DBTools getter = new DBTools(dbConnection);
    ObservableList<String> bookingEvents = FXCollections.observableArrayList();

    String extractIban = iban.getText().substring(5).replace(" ", "");

    if (!extractIban.isEmpty()) {
      if (isJointAccount(extractIban)) {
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
    }

    return bookingEvents;
  }

  private boolean isJointAccount(String iban) {
    DBTools getter = new DBTools(dbConnection);
    boolean isJointAccount = false;

    getter.select("""
        SELECT bemerkung
        FROM konten
        WHERE iban = '%s'
        """.formatted(iban));

    try {
      getter.first();
      isJointAccount = getter.getString("bemerkung").equals("Haushaltskonto");
    } catch (SQLException e) {
      System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
          + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
      System.exit(1);
    }

    return isJointAccount;
  }

  @FXML
  private void openAccountStatement(ActionEvent event) {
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
          accountStatementImportData.setAll(accountStatement.getBuchungen());
          iban.setText("IBAN: " + accountStatement.getIbanFormatted());
          importDataButton.setDisable(false);
          dateFrom.setDisable(false);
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
}
