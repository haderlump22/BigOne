package de.rachel.app.datamodels;

import java.time.LocalDate;

import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

public class AccountStatementImportRow {
  private final ObjectProperty<LocalDate> valueDate = new SimpleObjectProperty<>();
  private final StringProperty cdtDbtIndicator = new SimpleStringProperty();
  private final DoubleProperty amount = new SimpleDoubleProperty();
  private final StringProperty comment = new SimpleStringProperty();
  private final StringProperty cdtDbtName = new SimpleStringProperty();
  private final ObjectProperty<LocalDate> billingMonth = new SimpleObjectProperty<>();
  private final StringProperty bookingEvent = new SimpleStringProperty();

  public AccountStatementImportRow(LocalDate valueDate, String cdtDbtIndicator, Double amount, String comment, String cdtDbtName,
      LocalDate billingMonth, String bookingEvent) {
    this.valueDate.set(valueDate);
    this.cdtDbtIndicator.set(cdtDbtIndicator);
    this.amount.set(amount);
    this.comment.set(comment);
    this.cdtDbtName.set(cdtDbtName);
    this.billingMonth.set(billingMonth);
    this.bookingEvent.set(bookingEvent);
  }

  public LocalDate getvalueDate() {return valueDate.get();}
  public ObjectProperty<LocalDate>  valueDateProperty() {return valueDate;}

  public String getCdtDbtIndicator() {return cdtDbtIndicator.get();}
  public StringProperty cdtDbtIndicatorProperty() {return cdtDbtIndicator;}

  public Double getAmount() {return amount.get();}
  public DoubleProperty amountProperty() {return amount;}

  public String getComment() {return comment.get();}
  public StringProperty commentProperty() {return comment;}
  public void setComment(String comment) {this.comment.set(comment);}

  public String getCdtDbtName() {return cdtDbtName.get();}
  public StringProperty cdtDbtNameProperty() {return cdtDbtName;}

  public LocalDate getBillingMonth() {return billingMonth.get();}
  public ObjectProperty<LocalDate> billingMonthProperty() {return billingMonth;}
  public void setBillingMonth(LocalDate billingMonth) {this.billingMonth.set(billingMonth);}

  public String getBookingEvent() {return bookingEvent.get();}
  public StringProperty bookingEventProperty() {return bookingEvent;}
  public void setBookingEvent(String bookingEvent) {this.bookingEvent.set(bookingEvent);}
}
