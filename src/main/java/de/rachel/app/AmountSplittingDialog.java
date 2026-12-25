package de.rachel.app;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

import de.rachel.app.records.SplittingRow;
import de.rachel.app.util.BigOneTools;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import org.controlsfx.control.SearchableComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.Tooltip;
import javafx.stage.Stage;

public class AmountSplittingDialog {
  private Stage ownStage = null;
  private Double amountToSplit = 0.0;
  private Double amountRestToSplit = 0.0;
  private List<SplittingRow> splittingData = new ArrayList<>();

  @FXML
  private CheckBox liquiRelevant;

  @FXML
  private TextField amount;

  @FXML
  private SearchableComboBox<String> event;

  @FXML
  private Button save;

  @FXML
  private Button nextSplitValue;

  @FXML
  private Label openToSplit;

  @FXML
  private Label transactionInfo;

  @FXML
  public void initialize() {
    UnaryOperator<TextFormatter.Change> decimalMaskFilter = change -> {
      String newText = change.getControlNewText();

      if (change.isDeleted()) {
        return change;
      }

      // Erlaube leeres Feld oder reine Ziffern mit maximal einem Komma/Punkt
      if (newText.matches("^\\d*[.,]?\\d*$")) {
        try {
          // Konvertiere das Komma für Java in einen Punkt, falls vorhanden
          String parseable = newText.replace(",", ".");

          // Wenn nur ein Punkt/Komma dasteht (z.B. "." oder ","), erlauben
          if (parseable.equals(".") || parseable.isEmpty()) {
            return change;
          }

          // pharsen testen
          Double.parseDouble(parseable);

          return change;
        } catch (NumberFormatException e) {
          // Falls das Parsen fehlschlägt, Änderung verwerfen
        }
      }

      return null;
    };

    amount.setTextFormatter(new TextFormatter<>(decimalMaskFilter));
    amount.setPromptText("0,00");
  }

  @FXML
  private void addNextSplitValue(ActionEvent actionEvent) {
    splittingData.add(new SplittingRow(
      Double.valueOf(amount.getText().replace(',', '.')),
      BigOneTools.extractId(event.getSelectionModel().getSelectedItem()),
      liquiRelevant.isSelected()));

    amountRestToSplit = amountRestToSplit - Double.valueOf(amount.getText().replace(',', '.'));

    if (amountRestToSplit == 0.0) {
      nextSplitValue.setDisable(true);
      save.setDisable(false);
      openToSplit.setText("noch " + amountRestToSplit.toString().replace('.', ',') + " EUR");
    } else {
      amount.setText(null);
      event.getSelectionModel().selectFirst();
      openToSplit.setText("noch " + amountRestToSplit.toString().replace('.', ',') + " EUR");
    }
  }

  @FXML
  private void saveSplitting(ActionEvent actionEvent) {
    ownStage.close();
  }

  void setOwnStage(Stage ownStage) {
    this.ownStage = ownStage;
  }

  void setAmountToSplit(Double amountToSplit) {
    this.amountToSplit = amountToSplit;
    this.amountRestToSplit = amountToSplit;
    ownStage.setTitle("Aufteilung: " + this.amountToSplit.toString().replace('.', ','));
    openToSplit.setText("noch " + amountRestToSplit.toString().replace('.', ',') + " EUR");
  }

  void setComment(String comment) {
    transactionInfo.setTooltip(new Tooltip(comment));
  }

  List<SplittingRow> getSplittingData() {
    return splittingData;
  }

  void setEvents(ObservableList<String> eventList) {
    event.getItems().clear();
    event.getItems().addAll(eventList);
  }
}
