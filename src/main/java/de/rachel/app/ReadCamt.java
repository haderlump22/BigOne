package de.rachel.app;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.Comparator;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.xml.sax.SAXException;

import de.rachel.app.datamodels.AccountStatementImportRow;
import de.rachel.app.util.BigOneTools;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;

import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Einlesen von
 *
 * - SEPA Dateien des Formats (SEPA CAMT.053) Bank To Customer Statement =
 * Kontoauszug
 * - Kontoauszug Diba im CSV Format
 */
public class ReadCamt {
    private Document KontoAuszug;
    private String sIBAN = "";
    private String AccountOwner = "";
    private String[] NodeToFind = { "ValDt", "CdtDbtInd", "Amt", "Ustrd", "Cdtr", "Dbtr", "UltmtCdtr", "UltmtDbtr" };
    private boolean isJointAccount = false;
    private int accountId = 0;
    private Connection dbConnection = null;
    private FileInputStream fis;
    private ObservableList<AccountStatementImportRow> buchungen = FXCollections.observableArrayList();
    private LocalDate valueDate, billingMonth;
    private String cdtDbtInd, cdtDbtName, comment, bookingEvent;
    private Double amount;

    ReadCamt(File accountStatementFile, Connection dbConnection) {
        this.dbConnection = dbConnection;
        List<String> csvContent;

        // decide what FileType must be read
        if (accountStatementFile.getName().endsWith("ZIP") || accountStatementFile.getName().endsWith("zip")) {
            // extract Zip File and read each xml file to one Array
            try {
                fis = new FileInputStream(accountStatementFile);
                BufferedInputStream bfis = new BufferedInputStream(fis);
                ZipInputStream zipis = new ZipInputStream(bfis);
                String filecontent;
                ZipEntry zipentry;

                try {
                    while ((zipentry = zipis.getNextEntry()) != null) {
                        filecontent = "";
                        if (!zipentry.isDirectory() && zipentry.getName().toLowerCase().endsWith("xml")) {

                            filecontent = new String(zipis.readAllBytes(), StandardCharsets.UTF_8);

                            KontoAuszug = parseXMLfromString(filecontent);

                            if (KontoAuszug != null) {
                                // set IBAN from EBICs File
                                sIBAN = findSubs(KontoAuszug.getElementsByTagName("Acct").item(0), "IBAN", "").trim();

                                // when we know the IBAN we get the Information its an JointAccount or not
                                isJointAccount = BigOneTools.isJointAccount(sIBAN, dbConnection);

                                // write Entrys from EBICs File in to Array
                                NodeList rows = KontoAuszug.getElementsByTagName("Ntry");

                                for (int i = 0; i < rows.getLength(); i++) {
                                    fillVariablesWithNodeSubs(rows.item(i));
                                    buchungen.add(new AccountStatementImportRow(valueDate, cdtDbtInd, cdtDbtName, amount, comment, billingMonth, bookingEvent));
                                }
                            }
                        }
                    }
                } catch (IOException e) {
                    e.printStackTrace();
                }

                try {
                    bfis.close();
                    zipis.close();
                    fis.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }

            } catch (FileNotFoundException e) {
                e.printStackTrace();
            }
        } else if (accountStatementFile.getName().endsWith("xml") || accountStatementFile.getName().endsWith("XML")) {
            KontoAuszug = parseXML(accountStatementFile);

            if (KontoAuszug != null) {
                // set IBAN from EBICs File
                sIBAN = findSubs(KontoAuszug.getElementsByTagName("Acct").item(0), "IBAN", "").trim();

                // when we know the IBAN we get the Information its an JointAccount or not
                isJointAccount = BigOneTools.isJointAccount(sIBAN, dbConnection);

                // write Entrys from EBICs File in to Array
                NodeList rows = KontoAuszug.getElementsByTagName("Ntry");

                for (int i = 0; i < rows.getLength(); i++) {
                    fillVariablesWithNodeSubs(rows.item(i));
                    buchungen.add(new AccountStatementImportRow(valueDate, cdtDbtInd, cdtDbtName, amount, comment, billingMonth, bookingEvent));
                }
            }
        } else {
            // the other possibility is csv
            csvContent = readCsv(accountStatementFile);

            // chech witch Bank is the Account from
            // 0 nothing is found
            // 1 ING DIBA
            // 2 Postbank csv
            int iBank = checkBank(csvContent);

            switch (iBank) {
                case 0:
                  Alert bankNotKnown = new Alert(AlertType.ERROR);

                  bankNotKnown.setTitle("Fehler");
                  bankNotKnown.setHeaderText("Die CSV konnte keiner bekannten Bank zugordnet werden...");
                  bankNotKnown.showAndWait();

                  System.exit(0);
                  break;
                case 1:
                    // read the DIBA Content in this Object like the CAMT Data above
                    readDibaData(csvContent);
                    break;
                case 2:
                    // read the DIBA Content in this Object like the CAMT Data above
                    readPostbankData(csvContent);
                    break;
                default:
                    break;
            }
        }

        // after all is read we sorting from new to old transactions
        if (buchungen.size() > 0) {
          sortingAccountStatementTransactions();
        }
        // and can find the accountId from the DB Table
        accountId = findAccountId(sIBAN);
    }

    private void fillVariablesWithNodeSubs(Node actualItem) {
        valueDate = LocalDate.parse(findSubs(actualItem, NodeToFind[0], "").trim());
        cdtDbtInd = findSubs(actualItem, NodeToFind[1], "").trim().equals("CRDT") ? "h"
                : "s";
        cdtDbtName = findSubs(actualItem, NodeToFind[1], "").trim().equals("CRDT")
                ? findSubs(actualItem, NodeToFind[5], "").trim()
                : findSubs(actualItem, NodeToFind[4], "").trim() + "/"
                        + findSubs(actualItem, NodeToFind[6], "").trim();
        amount = Double.valueOf(findSubs(actualItem, NodeToFind[2], "").trim());

        comment = findSubs(actualItem, NodeToFind[3], "").trim() + " (" + (
                    findSubs(actualItem, NodeToFind[1], "").trim().equals("CRDT")
                        ? findSubs(actualItem, NodeToFind[5], "").trim()
                        : findSubs(actualItem, NodeToFind[4], "").trim() + "/" + findSubs(actualItem, NodeToFind[6], "").trim()) + ")";

        billingMonth = LocalDate.parse((findSubs(actualItem, NodeToFind[0], "").trim()).substring(0, 8) + "01");
        bookingEvent = getPossibleEventId(comment);
    }
    private Document parseXML(File accountStatementFile) {
        DocumentBuilder DocBuilder = getDocBuilder();

        try {
            return DocBuilder.parse(accountStatementFile);
        } catch (SAXException e) {
            e.printStackTrace();
            return null;
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    private Document parseXMLfromString(String fileContent) {
        DocumentBuilder DocBuilder = getDocBuilder();

        try {
            return DocBuilder.parse(new ByteArrayInputStream(fileContent.getBytes()));
        } catch (SAXException e) {
            e.printStackTrace();
            return null;
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    private DocumentBuilder getDocBuilder() {
        DocumentBuilderFactory DocBuilderFactory = DocumentBuilderFactory.newInstance();
        ;

        try {
            return DocBuilderFactory.newDocumentBuilder();
        } catch (ParserConfigurationException e1) {
            e1.printStackTrace();
            return null;
        }
    }

    public int getAccountStatementTransactionCount() {
        return buchungen.size();
    }

    public String getIBAN() {
        return sIBAN;
    }

    public boolean isJointAccount() {
        return isJointAccount;
    }

    public int getAccountId() {
        return accountId;
    }

    public String getIbanFormatted() {
        // format the IBAN String with Spaces after every 4th Character
        String sIbanFormatted = "";
        int iIbanCharacters = 0;
        int iCounter = 0;

        for (iIbanCharacters = 0; iIbanCharacters < this.getIBAN().length(); iIbanCharacters++) {
            if (iCounter == 4) {
                sIbanFormatted = sIbanFormatted + " ";
                iCounter = 0;
            }
            sIbanFormatted = sIbanFormatted + this.getIBAN().charAt(iIbanCharacters);
            iCounter++;
        }

        return sIbanFormatted;
    }

    public String getAccountOwner() {
        return this.AccountOwner;
    }

    private String findSubs(Node listItem, String NodeName, String ValueToFind) {
        NodeList Subs = listItem.getChildNodes();

        for (int i = 0; i < Subs.getLength(); i++) {
            Node Item = Subs.item(i);

            if (Item.getNodeName().equals(NodeName)) {
                if (NodeName.equals("Cdtr") || NodeName.equals("Dbtr")) {
                    // der Kreditor steht im Nm Tag unter Cdtr, bzw. der Debitor unter Dbtr, aber
                    // nicht immer an gleicher Stelle
                    // deshalb wird das Item Nm gesucht und dessen Textcontent zur�ckgeben
                    for (int b = 0; b < Item.getChildNodes().getLength(); b++) {
                        if (Item.getChildNodes().item(b).getNodeName().equals("Nm"))
                            ValueToFind = Item.getChildNodes().item(b).getTextContent();
                    }
                } else {
                    ValueToFind = ValueToFind.trim() + " " + Item.getTextContent().trim();
                }

                // Ustrd (Verwednungszweck) kommt mehrfach hintereinander vor
                // deshalb wird bei diesem Node nicht abgebrochen
                // bei allen anderen endet das Auslesen an dieser Stelle
                if (!NodeName.equals("Ustrd"))
                    break;
            } else {
                if (Item.hasChildNodes()) {
                    ValueToFind = findSubs(Item, NodeName, ValueToFind);
                }
            }
        }
        return ValueToFind;
    }

    private List<String> readCsv(File accountStatementFile) {

      try {
        return readLinesWithCharset(accountStatementFile.toPath(), StandardCharsets.UTF_8);
      } catch (UncheckedIOException e) {
        // Typischerweise MalformedInputException bei Nicht-UTF-8-Dateien
        try {
          return readLinesWithCharset(accountStatementFile.toPath(), Charset.forName("windows-1252"));
        } catch (IOException | UncheckedIOException ex) {
          ex.printStackTrace();
          return List.of();
        }
      } catch (IOException e) {
        e.printStackTrace();
        return List.of();
      }
    }

    private List<String> readLinesWithCharset(Path path, Charset charset) throws IOException {
      try (Stream<String> stream = Files.lines(path, charset)) {
        return stream
            .map(String::trim)
            //.filter(line -> !line.isEmpty())
            .toList();
      }
    }

    private void readDibaData(List<String> csvContent) {
        int iHeaderRow;
        String HeaderRowStartsWith;

        // search IBAN in the DibaCsvContent
        sIBAN = searchIban(csvContent).replaceAll(" ", "");
        AccountOwner = searchAccountOwner(csvContent);

        // when we know the IBAN we get the Information its an JointAccount or not
        isJointAccount = BigOneTools.isJointAccount(sIBAN, dbConnection);

        // check how many usable Datarows are in the csv
        // the length of the csvContent Array minus the not usable Rows one to that line
        // that
        // begins with defined Regexstring
        HeaderRowStartsWith = "^Buchung;Wertstellungsdatum.*";
        iHeaderRow = findHeaderRow(HeaderRowStartsWith, csvContent);

        // only if the Line where we start to Read Data, was found, we go on
        if (iHeaderRow > 0) {

            // the Diba Data begin in the row after the Header
            for (int rowIndex = iHeaderRow + 1; rowIndex < csvContent.size(); rowIndex++) {
                valueDate = LocalDate.parse(csvContent.get(rowIndex).split(";")[1], DateTimeFormatter.ofPattern("d.M.yyyy"));
                cdtDbtInd = !(csvContent.get(rowIndex).split(";")[8].startsWith("-")) ? "h" : "s";
                cdtDbtName = csvContent.get(rowIndex).split(";")[2];
                amount = (csvContent.get(rowIndex).split(";")[8].startsWith("-")
                        ? Double.valueOf(
                                csvContent.get(rowIndex).split(";")[8].replace("-", "").replace(".", "").replaceAll(",", "."))
                        : Double.valueOf(csvContent.get(rowIndex).split(";")[8].replace(".", "").replaceAll(",", ".")));

                comment = csvContent.get(rowIndex).split(";")[4] + " (" + csvContent.get(rowIndex).split(";")[2] + ")";

                billingMonth = valueDate.minusDays(valueDate.getDayOfMonth() - 1);
                bookingEvent = getPossibleEventId(comment);

                buchungen.add(new AccountStatementImportRow(valueDate, cdtDbtInd, cdtDbtName, amount, comment, billingMonth, bookingEvent));
            }
        } else {
            System.err.println("FEHLER!!! In CSV Datei keine Zeile gefunden die dem Regex \"" + HeaderRowStartsWith
                    + "\" entspricht!");
        }
    }

    private void readPostbankData(List<String> csvContent) {
        int iHeaderRow;

        // IBAN is in Line 3 in the csvContent
        sIBAN = csvContent.get(2).split(";")[2];

        // when we know the IBAN we get the Information its an JointAccount or not
        isJointAccount = BigOneTools.isJointAccount(sIBAN, dbConnection);

        // AccountOwner ar not present in Postbank CSV
        this.AccountOwner = "";

        // Headerrow is in Line 8
        iHeaderRow = 7;

        // the Diba Data begin in the row after the Header, end ends 1 line bevor the
        // last
        for (int rowIndex = iHeaderRow + 1; rowIndex < (csvContent.size() - 1); rowIndex++) {
            // to reduce the code we define some Values here                                                                        // gelesen
            valueDate = LocalDate.parse(csvContent.get(rowIndex).split(";")[1], DateTimeFormatter.ofPattern("d.M.yyyy"));
            cdtDbtInd = !(csvContent.get(rowIndex).split(";")[11].startsWith("-")) ? "h" : "s";
            cdtDbtName = csvContent.get(rowIndex).split(";")[3];
            amount = (csvContent.get(rowIndex).split(";")[11].startsWith("-")
                    ? Double.valueOf(
                            csvContent.get(rowIndex).split(";")[11].replace("-", "").replace(".", "").replaceAll(",", "."))
                    : Double.valueOf(csvContent.get(rowIndex).split(";")[11].replace(".", "").replaceAll(",", ".")));

            comment = csvContent.get(rowIndex).split(";")[4] + " (" + csvContent.get(rowIndex).split(";")[3] + ")";

            billingMonth = valueDate.minusDays(valueDate.getDayOfMonth() - 1);
            bookingEvent = getPossibleEventId(comment);

            buchungen.add(new AccountStatementImportRow(valueDate, cdtDbtInd, cdtDbtName, amount, comment, billingMonth, bookingEvent));
        }
    }

  private int findHeaderRow(String HeaderRowStartsWith, List<String> csvContent) {
    for (int rowIndex = 0; rowIndex < csvContent.size(); rowIndex++) {
      // only if the String isn't empty
      if (!csvContent.get(rowIndex).isEmpty()) {
        if (csvContent.get(rowIndex).matches(HeaderRowStartsWith)) {
          return rowIndex;
        }
      }
    }
    return 0;
  }

  private String searchIban(List<String> csvContent) {
    /**
     * search in the whole Array at a german IBAN
    */
    for (int rowIndex = 0; rowIndex < csvContent.size(); rowIndex++) {
      if (!csvContent.get(rowIndex).isEmpty()) {
        String[] rowParts = csvContent.get(rowIndex).split(";");

        for (int rowFieldIndex = 0; rowFieldIndex < rowParts.length; rowFieldIndex++) {
          if (rowParts[rowFieldIndex].matches("^DE\\d{2}\\s?([0-9]{4}\\s?){4}[0-9]{2}$")) {
            return rowParts[rowFieldIndex];
          }
        }
      }
    }
    return null;
  }

  private String searchAccountOwner(List<String> csvContent) {
    /**
     * search in the whole Array at the Line that begin with "Kunde"
     */
    for (int rowIndex = 0; rowIndex < csvContent.size(); rowIndex++) {
      // only if the String isn't empty
      if (!csvContent.get(rowIndex).isEmpty()) {
        String[] rowParts = csvContent.get(rowIndex).split(";");

        if (rowParts[0].equals("Kunde")) {
          return rowParts[1];
        }
      }
    }

    return "";
  }

    private int checkBank(List<String> csvContent) {
        String[] rowParts;
        // in the CSV Data we can check from witch Bank they are

        // in line 5 we find the info for the ING
        rowParts = csvContent.get(4).split(";");
        if (rowParts[0].equals("Bank") && rowParts[1].equals("ING")) {
            return 1;
        }

        // or in line 3 we find the info for the Postbank
        rowParts = csvContent.get(2).split(";");
        if (rowParts[0].equals("Postbank Giro plus")) {
            return 2;
        }

        return 0;
    }

    private int findAccountId(String iban) {
        DBTools getter = new DBTools(dbConnection);
        int accountId = 0;

        getter.select("""
                SELECT konten_id
                FROM konten
                WHERE iban = '%s'
                """.formatted(iban));

        try {
            getter.first();
            accountId = getter.getInt("konten_id");
        } catch (SQLException e) {
            System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
                    + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
            System.exit(1);
        }

        return accountId;
    }

    ObservableList<AccountStatementImportRow> getBuchungen() {
        return buchungen;
    }

    private String getPossibleEventId(String bookingComment) {
        DBTools getter = new DBTools(dbConnection);
        String foundBookingEvent = "";

        if (isJointAccount) {
            getter.select("""
                SELECT ha_kategorie.kategoriebezeichnung || ' (' || ha_kategorie_regex.ha_kategorie_id || ')' ereignisKurzform
                FROM ha_kategorie_regex, ha_kategorie
                WHERE '%s' ~* regex_value
                AND ha_kategorie.ha_kategorie_id = ha_kategorie_regex.ha_kategorie_id
                GROUP BY ha_kategorie.kategoriebezeichnung, ha_kategorie_regex.ha_kategorie_id
                """.formatted(bookingComment));
        } else {
            getter.select("""
                SELECT kontenereignisse.ereigniss_krzbez || ' (' || kontenereignisse_regex.ereigniss_id || ')' ereignisKurzform
                FROM kontenereignisse_regex, kontenereignisse
                WHERE '%s' ~* regex_value
                AND kontenereignisse.ereigniss_id = kontenereignisse_regex.ereigniss_id
                GROUP BY kontenereignisse.ereigniss_krzbez, kontenereignisse_regex.ereigniss_id
                """.formatted(bookingComment));
        }

        try {
            if (getter.getRowCount() == 0 || getter.getRowCount() > 1) {
                foundBookingEvent = isJointAccount ? "Haushalt (13)" : "HaushGeld (46)";
            } else {
                getter.first();
                foundBookingEvent = getter.getString("ereignisKurzform");
            }

        } catch (SQLException e) {
            System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
                    + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
            System.exit(1);
        }

        return foundBookingEvent;
    }

  private void sortingAccountStatementTransactions() {
        // sorting the intern ArrayList from new to old
    this.buchungen.sort(new Comparator<AccountStatementImportRow>() {
      @Override
      public int compare(AccountStatementImportRow rowOne, AccountStatementImportRow rowNext) {
        if (rowOne.getvalueDate().isAfter(rowNext.getvalueDate())) {
          return -1;
        } else {
          return 1;
        }
      }
    });
  }

  public LocalDate getOldesValueDate() {
    return buchungen.get(buchungen.size() - 1).getvalueDate();
  }

  public LocalDate getYoungestValueDate() {
    return buchungen.get(0).getvalueDate();
  }
}
