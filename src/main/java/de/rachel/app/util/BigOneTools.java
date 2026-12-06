package de.rachel.app.util;

import java.sql.Connection;
import java.sql.SQLException;

import de.rachel.app.DBTools;

public class BigOneTools {

  BigOneTools() {}

  public double roundScale2(double d) {
    // "%.02f".formatted(zahl)
    return Math.round(d * 100) / 100.;
  }

  static public int extractId(String event) {
    return Integer.valueOf(event.substring(event.indexOf('(') + 1, event.indexOf(')')));
  }

  static public int extractEreigId(String event) {
    return Integer.valueOf(event.substring(event.indexOf('(') + 1, event.indexOf(')')));
  }

  static public boolean isJointAccount(String iban, Connection dbConnection) {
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
      e.printStackTrace();
      System.exit(1);
    }

    return isJointAccount;
  }

  static public String datum_wandeln(String text, int iArt) {
    // Art 0
    // diese Funktion konvertiert ein Datum im Format TT.MM.JJJJ
    // in das fuer die SQL DB notwendige Datumsformat JJJJ-MM-TT
    // Art 1
    // genau umgekehrt
    String strTag, strMonat, strJahr, strErg = "";
    if (iArt == 0) {
      strTag = text.substring(0, 2);
      strMonat = text.substring(3, 5);
      strJahr = text.substring(6);
      strErg = strJahr + "-" + strMonat + "-" + strTag;
    }
    if (iArt == 1) {
      strTag = text.substring(8);
      strMonat = text.substring(5, 7);
      strJahr = text.substring(0, 4);
      strErg = strTag + "." + strMonat + "." + strJahr;
    }
    return strErg;
  }

  static public String getIbanFormatted(String UnformattedIban) {
    // format the IBAN String with Spaces after every 4th Character
    String sIbanFormatted = "";
    int iIbanCharacters = 0;
    int iCounter = 0;

    for (iIbanCharacters = 0; iIbanCharacters < UnformattedIban.length(); iIbanCharacters++) {
      if (iCounter == 4) {
        sIbanFormatted = sIbanFormatted + " ";
        iCounter = 0;
      }
      sIbanFormatted = sIbanFormatted + UnformattedIban.charAt(iIbanCharacters);
      iCounter++;
    }

    return sIbanFormatted;
  }
}
