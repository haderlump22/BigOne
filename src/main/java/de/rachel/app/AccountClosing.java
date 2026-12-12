package de.rachel.app;

import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.sql.Connection;
import java.sql.SQLException;
import java.text.DecimalFormat;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.regex.Pattern;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFormattedTextField;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.border.TitledBorder;
import javax.swing.text.MaskFormatter;
import javax.swing.text.NumberFormatter;

import de.rachel.app.records.MonthlyFixedCostsRow;
import de.rachel.app.util.BigOneTools;

public class AccountClosing {
    private JFrame liquiwindow;
    private JPanel pnlAbrMonat, pnlRestwert, pnlEinahmenAufteilung;
    private JFormattedTextField txtAbrMonat, txtNutzBetr;
    private JTextArea txtHinweis, txtHinweisAufteilung;
    private JComboBox<String> cmbPerson;
    private JCheckBox chkAufteilung;
    private JLabel lblPerson, lblBuchtext;
    private DefaultListModel<String> lstModelAllIncome, lstModelIncomePerPerson;
    private DefaultComboBoxModel<String> cmbModelPerson;
    private JList<String> lstAllIncome, lstIncomPerPerson;
    private JScrollPane spAllIncome, spIncomePerPerson;
    private JButton btnAdd, btnRemove, btnCalcPercentualPortion;
    private Font fontTxtFields, fontCmbBoxes, fontLists;
    private List<MonthlyFixedCostsRow> monthlyFixedCosts = new ArrayList<>();
    private Connection cn = null;
    private Integer bankAccountId;

    AccountClosing(Connection LoginCN) {
        cn = LoginCN;
        liquiwindow = new JFrame("Monatsabschluss");
        liquiwindow.setSize(800, 580);
        liquiwindow.setLocation(200, 200);
        liquiwindow.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        liquiwindow.setLayout(null);
        liquiwindow.setResizable(false);

        // the Bank Account ID is the one form that Bank Account that is standard and not "Haushaltskonto"
        DBTools getBankAccount = new DBTools(cn);

        getBankAccount.select("""
                        SELECT konten_id
                        FROM konten
                        WHERE standard = true
                        AND bemerkung <> 'Haushaltskonto'
                        """);

        try {
            getBankAccount.first();
            bankAccountId = getBankAccount.getInt("konten_id");
        } catch (SQLException e) {
            // TODO Auto-generated catch block
            e.printStackTrace();
            System.err.println("ID des Standardgirokontos konnte nicht ermittelt werden. ABBRUCH");
            System.exit(1);
        }

        // schriftenfestlegungen
        fontTxtFields = new Font("Arial", Font.PLAIN, 16);
        fontCmbBoxes = new Font("Arial", Font.PLAIN, 16);
        fontLists = new Font("Arial", Font.PLAIN, 10);

        pnlAbrMonat = new JPanel();
        pnlAbrMonat.setLayout(null);
        pnlAbrMonat.setBounds(30, 30, 150, 60);
        pnlAbrMonat.setBorder(new TitledBorder("Abrechnungsmonat"));
        // inhalt fuer Panel AbrMonat erstellen
        try {
            txtAbrMonat = new JFormattedTextField(new MaskFormatter("01-##-20##"));
        } catch (ParseException e1) {
            e1.printStackTrace();
        }
        txtAbrMonat.setBounds(20, 25, 110, 25);
        txtAbrMonat.setHorizontalAlignment(JFormattedTextField.RIGHT);
        txtAbrMonat.setFont(fontTxtFields);
        txtAbrMonat.addKeyListener(new KeyListener() {
            @Override
            public void keyTyped(KeyEvent ke) {
            }

            @Override
            public void keyReleased(KeyEvent ke) {
                if (ke.getKeyCode() == KeyEvent.VK_ENTER
                        && Pattern.matches("\\d{2}.\\d{2}.[1-9]{1}\\d{3}", txtAbrMonat.getText())) {
                    txtHinweis.setText(""); // clear txtHinweis Field
                    lstModelAllIncome.clear(); // clear form old values from the previos call
                    cmbModelPerson.removeAllElements(); // clear befor put new elements in to it
                    calculate_profit(BigOneTools.datum_wandeln(txtAbrMonat.getText(), 0));
                    putPersonNameToCmbPerson();
                    putIncomeToListAllIncome(BigOneTools.datum_wandeln(txtAbrMonat.getText(), 0));

                    // check if the actual liquimonth is already fix and it is so, then set the
                    // buttons, who put and remove
                    // incomes to and from persons, inactive
                    if (is_liqui_fix(BigOneTools.datum_wandeln(txtAbrMonat.getText(), 0))) {
                        btnAdd.setEnabled(false);
                        btnRemove.setEnabled(false);
                    } else {
                        btnAdd.setEnabled(true);
                        btnRemove.setEnabled(true);
                    }
                }
            }

            @Override
            public void keyPressed(KeyEvent ke) {
            }
        });
        // inhalte fuer das Panel AbrMonat auf selbiges legen
        pnlAbrMonat.add(txtAbrMonat);

        pnlRestwert = new JPanel();
        pnlRestwert.setLayout(null);
        pnlRestwert.setBounds(30, 115, 150, 60);
        pnlRestwert.setBorder(new TitledBorder("Monatsrestwert"));
        // inhalt fuer Panel Restwert erstellen
        txtNutzBetr = new JFormattedTextField(new NumberFormatter(new DecimalFormat("#,##0.00")));
        txtNutzBetr.setBounds(20, 25, 110, 25);
        txtNutzBetr.setHorizontalAlignment(JFormattedTextField.RIGHT);
        txtNutzBetr.setFont(fontTxtFields);
        txtNutzBetr.setText("0,00");
        txtNutzBetr.addFocusListener(new FocusListener() {
            public void focusLost(FocusEvent fe) {

            }

            public void focusGained(FocusEvent fe) {
                txtNutzBetr.selectAll();
            }
        });
        // inhalte fuer das Panel AbrMonat auf selbiges legen
        pnlRestwert.add(txtNutzBetr);

        // Textfeld fuer Hinweise zum errechneten Betrag
        txtHinweis = new JTextArea();
        txtHinweis.setBounds(195, 30, 260, 205);
        txtHinweis.setBorder(BorderFactory.createEtchedBorder());
        txtHinweis.setEditable(false); // infos sollen nur vom Programm gesetzt werden

        // Bereich fuer die Einnahmenaufteilung anlegen
        pnlEinahmenAufteilung = new JPanel();
        pnlEinahmenAufteilung.setLayout(null);
        pnlEinahmenAufteilung.setBounds(30, 240, 640, 300);
        pnlEinahmenAufteilung.setBorder(new TitledBorder("Einnahmenaufteilung"));
        // elemente fuer die Einnahmenaufteilung anlegen
        lblPerson = new JLabel("Person");
        lblPerson.setBounds(20, 25, 110, 25);

        cmbModelPerson = new DefaultComboBoxModel<String>();
        cmbPerson = new JComboBox<String>(cmbModelPerson);
        cmbPerson.setBounds(130, 25, 170, 25);
        cmbPerson.setFont(fontCmbBoxes);
        cmbPerson.addItemListener(new ItemListener() {
            public void itemStateChanged(ItemEvent e) {
                if (e.getStateChange() == 1) {
                    // clear the List IncomePerPerson when Person is changed (to another or to
                    // nothing)
                    lstModelIncomePerPerson.clear();

                    if (cmbPerson.getSelectedIndex() > 0) {
                        // extract personen_id from selected Value
                        String selectedValue = cmbPerson.getSelectedItem().toString();
                        Integer personen_id = Integer.valueOf(
                                selectedValue.substring(selectedValue.indexOf("(") + 1, selectedValue.indexOf(")")));

                        // fill lstIncomePerPerson
                        getIncomeForSelectedPerson(personen_id, BigOneTools.datum_wandeln(txtAbrMonat.getText(), 0));
                    }
                }
            }
        });

        // Scrollliste der gesammten Einnahmen
        lstModelAllIncome = new DefaultListModel<String>();

        lstAllIncome = new JList<String>(lstModelAllIncome);
        lstAllIncome.setFont(fontLists);
        lstAllIncome.addMouseListener(new MouseListener() {
            @Override
            public void mouseReleased(MouseEvent e) {
            }

            @Override
            public void mousePressed(MouseEvent e) {
            }

            @Override
            public void mouseExited(MouseEvent e) {
            }

            @Override
            public void mouseEntered(MouseEvent e) {
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                // first deselect Elements of the other list (lstIncomPerPerson)
                lstIncomPerPerson.clearSelection();

                // do someone only when elements exist
                if (lstModelAllIncome.getSize() > 0) {
                    String elementValue = lstModelAllIncome.getElementAt(lstAllIncome.getSelectedIndex());
                    String postingText = getBuchText(
                            elementValue.substring(elementValue.indexOf("(") + 1, elementValue.indexOf(")")));

                    lblBuchtext.setText("Buchungstext: " + postingText);
                    lblBuchtext.setToolTipText(postingText);

                    // chek if a splitted part of the transaktions_id of the selectet Value is
                    // already put to a
                    // person, if it is so, the checkbox split must checked and protect against
                    // unchecked
                    if (existSplittedPartInIpp(
                            elementValue.substring(elementValue.indexOf("(") + 1, elementValue.indexOf(")")))) {
                        chkAufteilung.setSelected(true);
                        chkAufteilung.setEnabled(false);
                    } else {
                        chkAufteilung.setSelected(false);
                        chkAufteilung.setEnabled(true);
                    }
                }
            }
        });

        spAllIncome = new JScrollPane(lstAllIncome);
        spAllIncome.setBounds(20, 65, 100, 205);

        // scrollliste der einnahmen pro Person
        lstModelIncomePerPerson = new DefaultListModel<String>();

        lstIncomPerPerson = new JList<String>(lstModelIncomePerPerson);
        lstIncomPerPerson.setFont(fontLists);
        lstIncomPerPerson.addMouseListener(new MouseListener() {
            @Override
            public void mouseReleased(MouseEvent e) {
            }

            @Override
            public void mousePressed(MouseEvent e) {
            }

            @Override
            public void mouseExited(MouseEvent e) {
            }

            @Override
            public void mouseEntered(MouseEvent e) {
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                // first deselect Elements of the other list (lstAllIncom)
                lstAllIncome.clearSelection();

                // do someone only when elements exist
                if (lstModelIncomePerPerson.getSize() > 0) {
                    String elementValue = lstModelIncomePerPerson.getElementAt(lstIncomPerPerson.getSelectedIndex());
                    String postingText = getBuchText(
                            elementValue.substring(elementValue.indexOf("(") + 1, elementValue.indexOf(")")));

                    lblBuchtext.setText("Buchungstext: " + postingText);
                    lblBuchtext.setToolTipText(postingText);

                    // chek if a splitted part of the transaktions_id of the selectet Value is
                    // already put to a
                    // person, if it is so, the checkbox split must checked and protect against
                    // unchecked
                    if (existSplittedPartInIpp(
                            elementValue.substring(elementValue.indexOf("(") + 1, elementValue.indexOf(")")))) {
                        chkAufteilung.setSelected(true);
                        chkAufteilung.setEnabled(false);
                    } else {
                        chkAufteilung.setSelected(false);
                        chkAufteilung.setEnabled(true);
                    }
                }

            }
        });

        spIncomePerPerson = new JScrollPane(lstIncomPerPerson);
        spIncomePerPerson.setBounds(220, 65, 100, 205);

        // checkbox fuer die Aufteilungskennzeichnung
        chkAufteilung = new JCheckBox("Split", false);
        chkAufteilung.setBounds(145, 70, 60, 30);

        // Buttons fuer das hinzufuegen und entfernen der Betraege zu den Personen
        btnAdd = new JButton(">>");
        btnAdd.setBounds(145, 130, 60, 20);
        btnAdd.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent ae) {
                Integer AllIncomeSelectedIndex;
                Integer PersonSelectedIndex;

                // note important selected Index
                AllIncomeSelectedIndex = lstAllIncome.getSelectedIndex();
                PersonSelectedIndex = cmbPerson.getSelectedIndex();

                // move the selected field from lstAllIncome to lstIncomePerPerson
                if (AllIncomeSelectedIndex >= 0 && PersonSelectedIndex >= 1) {
                    // note some selected Values
                    String selectedValue = cmbPerson.getSelectedItem().toString();
                    Integer personen_id = Integer.valueOf(
                            selectedValue.substring(selectedValue.indexOf("(") + 1, selectedValue.indexOf(")")));

                    // get Selected Value from the AllIncomeList
                    String selectedAmountWithKey = lstModelAllIncome.getElementAt(AllIncomeSelectedIndex);

                    // extract transaktions_id from the selected Amountvalue
                    Integer transaktions_id = Integer.valueOf(selectedAmountWithKey
                            .substring(selectedAmountWithKey.indexOf("(") + 1, selectedAmountWithKey.indexOf(")")));
                    String sAmount = selectedAmountWithKey.substring(0, selectedAmountWithKey.indexOf(" ("));

                    // check if Amount have to split and get the Person_id who get the splited
                    // Amount
                    if (chkAufteilung.isSelected()) {
                        String AmountPart = JOptionPane
                                .showInputDialog("Bitte den Teilbetrag von " + sAmount + " eingeben:", sAmount);
                        AmountPart = AmountPart.replace(",", ".");
                        if (AmountPart.matches("^[0-9]+(\\.[0-9]{1,2})?$")) {
                            lstModelIncomePerPerson.insertElementAt(AmountPart + " (" + transaktions_id + ")",
                                    lstModelIncomePerPerson.getSize());

                            // remove old Amount Value from List AllIncome
                            lstModelAllIncome.remove(AllIncomeSelectedIndex);

                            // calculate the diffrence between Old Amount and the AmountPart
                            Float AmountAllIncomeNew = Float.valueOf(sAmount) - Float.valueOf(AmountPart);

                            // put difference in the List AllIncome if it greater then zero
                            if (AmountAllIncomeNew > 0)
                                lstModelAllIncome.insertElementAt(
                                        AmountAllIncomeNew.toString() + " (" + transaktions_id + ")",
                                        lstModelAllIncome.getSize());

                            // put AmountPart in the IPP Table
                            pushAmountToTableIPP(AmountPart, transaktions_id, personen_id, "true");
                        } else {
                            JOptionPane.showMessageDialog(liquiwindow,
                                    "Eingabe ist kein gültiger Zahlwert! Der Gesamtbetrag wird genommen.");
                            lstModelIncomePerPerson.insertElementAt(selectedAmountWithKey,
                                    lstModelIncomePerPerson.getSize());
                            lstModelAllIncome.remove(AllIncomeSelectedIndex);
                            pushAmountToTableIPP(sAmount, transaktions_id, personen_id, "false");
                        }
                    } else {
                        lstModelIncomePerPerson.insertElementAt(selectedAmountWithKey,
                                lstModelIncomePerPerson.getSize());
                        lstModelAllIncome.remove(AllIncomeSelectedIndex);
                        pushAmountToTableIPP(sAmount, transaktions_id, personen_id, "false");
                    }
                }
            }
        });

        btnRemove = new JButton("<<");
        btnRemove.setBounds(145, 175, 60, 20);
        btnRemove.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent ae) {
                Integer IncomePerPersonSelectedIndex;
                Integer PersonSelectedIndex;
                Boolean transaktions_id_is_in_elements = false;
                int eID = 0; // counter for the elements in the Enumeration to find an element with the same
                             // transaktions_id

                // note important selected Indexes
                IncomePerPersonSelectedIndex = lstIncomPerPerson.getSelectedIndex();
                PersonSelectedIndex = cmbPerson.getSelectedIndex();

                // move the selected field from lstIncomePerPerson to lstAllIncome
                if (IncomePerPersonSelectedIndex >= 0 && PersonSelectedIndex >= 1) {
                    String selectedPersonAmountWithKey = lstModelIncomePerPerson
                            .getElementAt(IncomePerPersonSelectedIndex);

                    // note the transaktions_id from the selectet Value at the right site
                    String transaktions_id_right_site = selectedPersonAmountWithKey.substring(
                            selectedPersonAmountWithKey.indexOf("(") + 1, selectedPersonAmountWithKey.indexOf(")"));

                    // check if the transaktions_id from the element that remove from the
                    // IncomPerPerson List at the right site, is alredy in the list AllIncome at the
                    // left Site. If it is so, then we must add the amount of the elements at the
                    // left side to the right
                    // where the transaktions_id is the same
                    Enumeration<String> e = lstModelAllIncome.elements();

                    while (e.hasMoreElements() && !transaktions_id_is_in_elements) {
                        // note the actual Elemant in the Enumeration
                        String actualElement = e.nextElement().toString();

                        // note the transaktions_id from the actual element at the left site
                        String transaktions_id_left_site = actualElement.substring(actualElement.indexOf("(") + 1,
                                actualElement.indexOf(")"));

                        if (transaktions_id_right_site.equals(transaktions_id_left_site)) {
                            // we need not look further and set transaktions_id_is_in_elements to true
                            // that will break the while loop
                            transaktions_id_is_in_elements = true;
                        } else {
                            transaktions_id_is_in_elements = false;
                            eID++;
                        }
                    }

                    if (transaktions_id_is_in_elements) {
                        // if found an element with the same id in the left field, add the amount of the
                        // removed
                        // element at the right site, to the amount of the found element and put the
                        // result
                        // at the end of the listAllIncome

                        // note the two Amounts that have to add
                        String AmountFromRightSite = selectedPersonAmountWithKey.substring(0,
                                selectedPersonAmountWithKey.indexOf(" ("));
                        String AmountFromLeftSite = lstModelAllIncome.getElementAt(eID).substring(0,
                                lstModelAllIncome.getElementAt(eID).indexOf(" ("));
                        Float newAmount = Float.valueOf(AmountFromRightSite) + Float.valueOf(AmountFromLeftSite);

                        // remove the element at the right and the left site
                        lstModelIncomePerPerson.remove(IncomePerPersonSelectedIndex);
                        lstModelAllIncome.remove(eID);

                        // put the new build Element to the left site
                        lstModelAllIncome.insertElementAt(newAmount + " (" + transaktions_id_right_site + ")",
                                lstModelAllIncome.getSize());
                    } else {
                        // if not found, only put the removed Elemnt to the end of the List at the left
                        // site
                        lstModelAllIncome.insertElementAt(selectedPersonAmountWithKey, lstModelAllIncome.getSize());
                        lstModelIncomePerPerson.remove(IncomePerPersonSelectedIndex);
                    }

                    // delete the moved Amount in the Table ipp for the selected Person
                    String selectedValue = cmbPerson.getSelectedItem().toString();
                    Integer personen_id = Integer.valueOf(
                            selectedValue.substring(selectedValue.indexOf("(") + 1, selectedValue.indexOf(")")));
                    deleteAmountFromTableIPP(selectedPersonAmountWithKey, personen_id);
                }
            }
        });

        lblBuchtext = new JLabel("Buchungstext: ");
        lblBuchtext.setBounds(20, 275, 600, 20);

        btnCalcPercentualPortion = new JButton("Anteilberechnung");
        btnCalcPercentualPortion.setBounds(330, 65, 160, 20);
        btnCalcPercentualPortion.addActionListener(new ActionListener() {

            @Override
            public void actionPerformed(ActionEvent arg0) {
                int personCount;
                double[] PersonAmount;
                double TotalPersonAmount = 0;

                // clear the infotextfield
                txtHinweisAufteilung.setText("");

                // note the amount of person in the cmb box person
                // the first entry is not a person
                personCount = cmbModelPerson.getSize() - 1;

                // sum up the acounts of each person if there are one
                if (personCount > 0) {
                    PersonAmount = new double[personCount];
                    double dResidualValue = Double.valueOf(txtNutzBetr.getText().replace(",", "."));

                    for (int PersonCounter = 1; PersonCounter <= personCount; PersonCounter++) {
                        String selectedValue = cmbPerson.getItemAt(PersonCounter).toString();
                        Integer personen_id = Integer.valueOf(
                                selectedValue.substring(selectedValue.indexOf("(") + 1, selectedValue.indexOf(")")));

                        PersonAmount[PersonCounter - 1] = getPersonAcountSumPerLiqui(personen_id,
                                BigOneTools.datum_wandeln(txtAbrMonat.getText(), 0));
                        TotalPersonAmount = roundScale2(TotalPersonAmount + PersonAmount[PersonCounter - 1]);

                    }

                    // hint the total sum of all person
                    txtHinweisAufteilung.append("Gesammtsumme:\n");
                    txtHinweisAufteilung.append(Double.toString(TotalPersonAmount).replace(".", ",") + "\n");

                    // calc the proportion of the sums in percent, to the total Sum of all persons
                    txtHinweisAufteilung
                            .append("Sparbetrag: " + Double.toString(dResidualValue).replace(".", ",") + "\n");
                    for (int PersonCounter = 0; PersonCounter < PersonAmount.length; PersonCounter++) {
                        String tmpPersonName = cmbPerson.getItemAt(PersonCounter + 1).toString();
                        String PersonName = tmpPersonName.substring(0, tmpPersonName.indexOf(" "));
                        double percent = roundScale2((PersonAmount[PersonCounter] * 100) / TotalPersonAmount);
                        double dValue = roundScale2((percent * dResidualValue) / 100);
                        txtHinweisAufteilung.append(PersonName + ": "
                                + Double.toString(percent).replace(".", ",") + "% / "
                                + Double.toString(dValue).replace(".", ",") + "\n");
                    }
                }
            }
        });

        // Textfeld fuer Hinweise zum errechneten Betrag
        txtHinweisAufteilung = new JTextArea();
        txtHinweisAufteilung.setBounds(330, 90, 220, 180);
        txtHinweisAufteilung.setBorder(BorderFactory.createEtchedBorder());
        txtHinweisAufteilung.setEditable(false); // infos sollen nur vom Programm gesetzt werden

        // zuweisen der Elemente fuer das Panel Einnahmenaufteilung
        pnlEinahmenAufteilung.add(lblPerson);
        pnlEinahmenAufteilung.add(cmbPerson);
        pnlEinahmenAufteilung.add(spAllIncome);
        pnlEinahmenAufteilung.add(spIncomePerPerson);
        pnlEinahmenAufteilung.add(chkAufteilung);
        pnlEinahmenAufteilung.add(btnAdd);
        pnlEinahmenAufteilung.add(btnRemove);
        pnlEinahmenAufteilung.add(lblBuchtext);
        pnlEinahmenAufteilung.add(btnCalcPercentualPortion);
        pnlEinahmenAufteilung.add(txtHinweisAufteilung);

        liquiwindow.add(pnlAbrMonat);
        liquiwindow.add(pnlRestwert);
        liquiwindow.add(txtHinweis);
        liquiwindow.add(pnlEinahmenAufteilung);

        liquiwindow.setVisible(true);

    }

    protected void deleteAmountFromTableIPP(String selectedPersonAmountWithKey, Integer personen_id) {
        // IPP = IncomePerPerson
        DBTools setter = new DBTools(cn);

        // extract transaktions_id from the selected Amountvalue
        Integer transaktions_id = Integer.valueOf(selectedPersonAmountWithKey
                .substring(selectedPersonAmountWithKey.indexOf("(") + 1, selectedPersonAmountWithKey.indexOf(")")));

        // delete Amount in the Table IPP for the Person how is identified over the
        // personen_id
        setter.update("""
                DELETE FROM income_per_person
                WHERE personen_id = %d
                AND transaktions_id = %d
                """.formatted(personen_id, transaktions_id));

    }

    protected void pushAmountToTableIPP(String Amount, Integer transaktions_id, Integer personen_id, String split) {
        // IPP = IncomePerPerson
        DBTools setter = new DBTools(cn);

        // push Amount in the Table IPP for the Person how is identified over the
        // personen_id
        setter.insert("""
                INSERT INTO income_per_person
                (personen_id, transaktions_id, betrag, split)
                VALUES
                (%d, %d, %s, '%s')
                """.formatted(personen_id, transaktions_id, Amount, split));
    }

    protected void getIncomeForSelectedPerson(Integer personen_id, String sAbrMonat) {
        // get all Income for the Person that is identified by the Personen_id
        DBTools getter = new DBTools(cn);

        getter.select("""
                SELECT income_per_person.betrag, income_per_person.transaktions_id
                FROM income_per_person, transaktionen t
                WHERE personen_id = %d
                AND income_per_person.transaktions_id = t.transaktions_id
                AND t.liqui_monat = '%s'
                """.formatted(personen_id, sAbrMonat));

        try {
            getter.beforeFirst();

            while (getter.next()) {
                lstModelIncomePerPerson
                        .addElement(getter.getString("betrag") + " (" + getter.getInt("transaktions_id") + ")");
            }
        } catch (Exception e) {
            System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
                    + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
        }
    }

    protected void putPersonNameToCmbPerson() {
        // put all persons to the cmbmodel cmbModelPerson
        DBTools getter = new DBTools(cn);

        // set First Value (select invitation) to cmbPerson
        cmbModelPerson.addElement("---bitte wählen---");

        getter.select("""
                SELECT name, vorname, personen_id
                FROM personen
                WHERE gueltig = TRUE
                """);

        try {
            getter.beforeFirst();

            while (getter.next()) {
                cmbModelPerson.addElement(getter.getString("vorname") + " " + getter.getString("name") + " ("
                        + getter.getString("personen_id") + ")");
            }
        } catch (Exception e) {
            System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
                    + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
        }
    }

    private void putIncomeToListAllIncome(String sAbrMonat) {
        // put all incomes that not put to a person to the listmodel lstModelAllIncome
        // incomes that partially split, are not determined here
        DBTools getter = new DBTools(cn);

        getter.select("""
                SELECT t.betrag, t.transaktions_id
                FROM transaktionen t
                LEFT JOIN income_per_person ON t.transaktions_id = income_per_person.transaktions_id
                WHERE income_per_person.transaktions_id IS NULL
                AND t.soll_haben = 'h'
                AND t.konten_id = %s
                AND t.liqui_monat = '%s'
                """.formatted(bankAccountId, sAbrMonat));

        try {
            getter.beforeFirst();

            while (getter.next()) {
                lstModelAllIncome.addElement(
                        getter.getDouble("betrag") + " (" + getter.getInt("transaktions_id") + ")");
            }
        } catch (Exception e) {
            System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
                    + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
        }

        // now find Balance from incomes that partially split

        // first get transaktion_id's in actual liqui_monat that have asisngned splited
        // value in ipp
        DBTools ids_getter = new DBTools(cn);
        ids_getter.select("""
                SELECT income_per_person.transaktions_id
                FROM transaktionen t, income_per_person
                WHERE t.soll_haben = 'h'
                AND t.liqui_monat = '%s'
                AND t.konten_id = %s
                AND income_per_person.transaktions_id = t.transaktions_id
                AND income_per_person.split = TRUE
                GROUP BY income_per_person.transaktions_id
                """.formatted(sAbrMonat, bankAccountId));

        // get the the sum of partially assigned ammount for each received
        // transaktion_id
        try {
            DBTools sum_getter = new DBTools(cn);
            DBTools diff_getter = new DBTools(cn);
            ids_getter.beforeFirst();

            while (ids_getter.next()) {
                sum_getter.select("""
                        SELECT SUM(income_per_person.betrag) betragssumme
                        FROM income_per_person
                        WHERE split = TRUE
                        AND transaktions_id = %s
                        """.formatted(ids_getter.getInt("transaktions_id")));

                sum_getter.first();
                // now get the difference of the just received sum and the total amount in
                // transtaktionen
                diff_getter.select("""
                        SELECT (t.betrag - %s) diff, t.transaktions_id
                        FROM transaktionen t
                        WHERE t.transaktions_id = %s
                        """.formatted(sum_getter.getDouble("betragssumme"), ids_getter.getInt("transaktions_id")));

                diff_getter.first();
                // if the diff is greater than zero than add the value and the transaktion_id to
                // the lstModelAllIncome
                if (diff_getter.getDouble("diff") > 0)
                    lstModelAllIncome.addElement(diff_getter.getDouble("diff")
                            + " (" + ids_getter.getInt("transaktions_id") + ")");
            }
        } catch (Exception e) {
            System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
                    + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
        }
    }

    private double getPersonAcountSumPerLiqui(Integer personen_id, String liquiDatum) {
        DBTools getter = new DBTools(cn);
        double returnValue = 0;

        getter.select("""
                SELECT SUM(ipp.betrag) betragssumme
                FROM income_per_person ipp, transaktionen t
                WHERE personen_id = %d
                AND t.transaktions_id = ipp.transaktions_id
                AND t.liqui_monat = '%s'
                """.formatted(personen_id, liquiDatum));

        try {
            getter.first();
            returnValue = getter.getDouble("betragssumme");
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return returnValue;
    }

    private void calculate_profit(String sAbrMonat) {
        double dblMtlJahrKosten, dblEin, dblAus, dblSummeFixkosten, dblNutzBetrag;

        // jahressparbetrag ermitteln
        dblMtlJahrKosten = monatliche_jahreskosten(sAbrMonat);
        // System.out.println("Jahrsparwert: " + dblMtlJahrKosten);
        txtHinweis.append("Jahrsparwert: " + "%.02f".formatted(dblMtlJahrKosten) + "\n");

        // die monatliche fixkosten in ein array schreiben
        monats_fixkosten(sAbrMonat);

        // einnahmen des abrechnungsmonats ermitteln
        dblEin = summiere_einnahmen(sAbrMonat);
        // System.out.println("Einnahmen: " + dblEin);
        txtHinweis.append("Einnahmen: " + "%.02f".formatted(dblEin) + "\n");

        // ausgaben des abrechnungsmonats ermitteln (dabei sind die saetze mit
        // den ereignissid's der monatlichen fixausgaben ausgenommen, und auch die mit
        // der eieignissid 47 Jahresausgaben)
        dblAus = summiere_ausgaben(sAbrMonat);
        // System.out.println("Ausgaben: " + dblAus);
        txtHinweis.append("Ausgaben (ohne Fixkosten): " + "%.02f".formatted(dblAus) + "\n");

        // die liquiditaetsfahigen teile von aufteilungsdatensaetzen zusammenaddieren
        // dabei werden einzeln haben und soll anteile zusammengerechnet
        // die ergebnisse werden dann jeweils den summen der einnahmen bzw der ausgaben
        // hinzugerechnet
        dblEin = dblEin + summiere_liqui_aus_aufteilung("h", sAbrMonat);
        dblAus = dblAus + summiere_liqui_aus_aufteilung("s", sAbrMonat);
        // System.out.println("Einnahmen(incl Aufteilung): " + dblEin);
        // System.out.println("Ausgaben(incl Aufteilung): " + dblAus);
        txtHinweis.append("Einnahmen(incl Aufteilung): " + "%.02f".formatted(dblEin) + "\n");
        txtHinweis.append("Ausgaben(incl Aufteilung): " + "%.02f".formatted(dblAus) + "\n");

        // nun wird von der differenz zwischen einnahmen und ausgaben
        // das jahressparen und alle gueltigen Monatlichen fixausgaben abgezogen
        dblSummeFixkosten = berechne_summe_fixkosten_aus_transaktionen(sAbrMonat);
        // System.out.println("Monatliche FixKost: " + dblSummeFixkosten);
        txtHinweis.append("Monatliche FixKost: " + "%.02f".formatted(dblSummeFixkosten) + "\n");

        // nun noch die endsumme berechnen und der textbox zuweisen
        dblNutzBetrag = (dblEin - dblAus - dblSummeFixkosten - dblMtlJahrKosten);
        txtNutzBetr.setText("%.02f".formatted(dblNutzBetrag));
    }

    private double berechne_summe_fixkosten_aus_transaktionen(String sAbrMonat) {
        // berechnet anhand der bisher zusammengesellten Daten
        // den nutzbaren betrag
        double dblSumFixKosten = 0;
        double dblErgSql = 0;
        DBTools getterSoll = new DBTools(cn);
        DBTools getterHaben = new DBTools(cn);

        for (MonthlyFixedCostsRow monthlyFixedCost : monthlyFixedCosts) {
            // die Sollsumme des Betrags errechenen
            getterSoll.select("""
                    SELECT SUM(betrag) betragssumme
                    FROM transaktionen
                    WHERE ereigniss_id = %d
                    AND konten_id = %s
                    AND soll_haben = 's'
                    AND liqui_monat = '%s'
                    """.formatted(monthlyFixedCost.eventId(), bankAccountId, sAbrMonat));

            // eventuelle Habenbuchungen für Monatsfixkostenermitteln
            // z.B. ein Rücküberweisung von zuviel überwiesenen HaushaltHolle Beträgen
            getterHaben.select("""
                    select SUM(betrag) betragssumme
                    FROM transaktionen
                    WHERE ereigniss_id = %d
                    AND konten_id = %s
                    AND soll_haben = 'h'
                    AND liqui_monat = '%s'
                    """.formatted(monthlyFixedCost.eventId(), bankAccountId, sAbrMonat));

            // sowohl in getterHaben als auch in getter Soll kommt nur ein Datensatz raus
            // der kann aber NULL enthalten
            try {
                getterSoll.first();

                dblErgSql = getterSoll.getDouble("betragssumme");

            } catch (Exception e) {
                System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
                        + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
                System.err.println("etwas hat beim summieren der SollSumme nicht geklappt!");
                System.exit(1);
            }

            // wenn ein Habenbetrag für diese FixKostenpositon existiert wird sie von der
            // eben
            // ermittelten Sollsumme abgezogen
            try {
                getterHaben.first();

                dblErgSql = dblErgSql - getterHaben.getDouble("betragssumme");
            } catch (Exception e) {
                System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
                        + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
                System.err.println("etwas hat beim summieren der HabenSumme nicht geklappt!");
                System.exit(1);
            }

            // ==========================================================================
            // ==========================================================================

            // wenn von dieser geplanten fixausgabe nicht der ganze geplante
            // Betrag ausgegeben wurde wird trozdem der ganze geplante Betrag zur berechnung
            // herrangezogen es sei denn der geplante Betrag ist nicht "hart" dann
            // nur die bisherigen ausgaben
            // System.out.println(dblErgSql + " / " +
            // Double.valueOf(daten[iZaehler][0].toString()).doubleValue()+":"+daten[iZaehler][2]);
            txtHinweis.append("%.02f".formatted(dblErgSql) + " / " + "%.02f".formatted(monthlyFixedCost.amount()) + ":"
                    + monthlyFixedCost.alwaysApplies() + "\n");
            if (dblErgSql > 0 && dblErgSql <= monthlyFixedCost.amount()) {
                if (monthlyFixedCost.alwaysApplies())
                    dblSumFixKosten = dblSumFixKosten + monthlyFixedCost.amount();
                else
                    dblSumFixKosten = dblSumFixKosten + dblErgSql;
            }
            // sollte die summe der zu diesem ereigniss eingetragenen ausgaben groesser sein
            // als der geplante Betrag dann dann wird dieser groessere wert zur berechnung
            // herangezogen
            if (dblErgSql > monthlyFixedCost.amount()) {
                dblSumFixKosten = dblSumFixKosten + dblErgSql;
            }
            // falls fuer den eigentlich budgetierten Wert gilt "nur das was wirklich
            // ausgegeben wurde" (sprich NICHT hart) dann auch nur das zu der Summe der
            // Fixkosten hinzurechen
            // ansonsten, im fall "hart" den Budgetierten Wert
            if (dblErgSql == 0) {
                if (monthlyFixedCost.alwaysApplies())
                    dblSumFixKosten = dblSumFixKosten + monthlyFixedCost.amount();
                else
                    dblSumFixKosten = dblSumFixKosten + 0;
            }
        }

        return dblSumFixKosten;
    }

    private double summiere_liqui_aus_aufteilung(String sh, String sAbrMonat) {
        double dblWert = 0;
        DBTools getter = new DBTools(cn);

        getter.select("""
                SELECT SUM(aufteilung.betrag) betragssumme
                FROM transaktionen, aufteilung
                WHERE soll_haben = '%s'
                AND liqui_monat = '%s'
                AND transaktionen.ereigniss_id in (52)
                AND transaktionen.konten_id = %s
                AND transaktionen.transaktions_id = aufteilung.transaktions_id
                AND aufteilung.liqui = TRUE
                """.formatted(sh, sAbrMonat, bankAccountId));

        try {
            getter.first();

            dblWert = getter.getDouble("betragssumme");
        } catch (Exception e) {
            System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
                    + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
            System.err.println("etwas hat beim summieren der LiquiAufteilungsbeträge nicht geklappt!");
            System.exit(1);
        }
        // System.out.println("Aufteilung("+sh+"): "+ dblWert);
        return dblWert;
    }

    private double summiere_ausgaben(String sAbrMonat) {
        DBTools getter = new DBTools(cn);
        double returnValue = 0;

        getter.select("""
                SELECT SUM(betrag) betragssumme
                FROM transaktionen
                WHERE soll_haben = 's'
                AND konten_id = %s
                AND liqui_monat = '%s'
                AND ereigniss_id NOT IN
                    (
                    SELECT ereigniss_id
                    FROM mtlausgaben
                    WHERE gilt_ab <= '%s'
                    AND gilt_bis >= '%s'
                    )
                AND ereigniss_id NOT IN (47,52)
                """.formatted(bankAccountId, sAbrMonat, sAbrMonat, sAbrMonat));

        // wenn keine Ausgaben (erkennbar an null im Objekt) dann 0.00 zurueckgeben
        try {
            getter.first();

            returnValue = getter.getDouble("betragssumme");
        } catch (Exception e) {
            System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
                    + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
            System.err.println("etwas hat beim summieren der LiquiAufteilungsbeträge nicht geklappt!");
            System.exit(1);
        }

        return returnValue;
    }

    private double summiere_einnahmen(String sAbrMonat) {
        DBTools getter = new DBTools(cn);
        double returnValue = 0;

        getter.select("""
                SELECT SUM(betrag) betragssumme
                FROM transaktionen
                WHERE soll_haben = 'h'
                AND konten_id = %s
                AND liqui_monat = '%s'
                AND ereigniss_id NOT IN
                    (
                    SELECT ereigniss_id
                    FROM mtlausgaben
                    WHERE gilt_ab <= '%s'
                    AND gilt_bis >= '%s'
                    )
                AND ereigniss_id NOT IN (52);
                """.formatted(bankAccountId, sAbrMonat, sAbrMonat, sAbrMonat));

        // wenn keine Einnahmen (erkennbar an null im Objekt) dann 0.00 zurueckgeben
        try {
            getter.first();

            returnValue = getter.getDouble("betragssumme");
        } catch (Exception e) {
            System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
                    + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
            System.err.println("etwas hat beim summieren der LiquiAufteilungsbeträge nicht geklappt!");
            System.exit(1);
        }

        return returnValue;
    }

    private void monats_fixkosten(String sAbrMonat) {
        DBTools getter = new DBTools(cn);
        monthlyFixedCosts.clear();

        getter.select("""
                SELECT betrag, ereigniss_id, hart
                FROM mtlausgaben
                WHERE gilt_ab <= '%s'
                AND gilt_bis >= '%s'
                """.formatted(BigOneTools.datum_wandeln(txtAbrMonat.getText(), 0), sAbrMonat));

        // datenarray der liquiDBC instanz in das lokale datenarray kopieren
        try {
            getter.beforeFirst();

            while (getter.next()) {
                monthlyFixedCosts.add(new MonthlyFixedCostsRow(getter.getDouble("betrag"),
                        getter.getInt("ereigniss_id"), getter.getBoolean("hart")));
            }
        } catch (Exception e) {
            System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
                    + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
            System.err.println("Fehler beim ermitteln der MontatsFixkosten!");
            System.exit(1);
        }
    }

    private double monatliche_jahreskosten(String sAbrMonat) {
        DBTools getter = new DBTools(cn);
        double returnValue = 0;

        getter.select("""
                SELECT SUM(betrag) betragssumme
                FROM jahresausgaben
                WHERE gilt_ab <= '%s'
                AND gilt_bis >= '%s'
                """.formatted(BigOneTools.datum_wandeln(txtAbrMonat.getText(), 0), sAbrMonat));

        try {
            getter.first();

            returnValue = (getter.getDouble("betragssumme") / 12);
        } catch (Exception e) {
            System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
                    + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
            System.err.println("Fehler beim ermitteln der monatlichen Jahreskosten!");
            System.exit(1);
        }

        return returnValue;
    }

    private double roundScale2(double d) {
        return Math.round(d * 100) / 100.;
    }

    private String getBuchText(String transaktions_id) {
        // get the transaction wording to the transaktions_id
        DBTools getter = new DBTools(cn);
        String returnValue = "";

        getter.select("""
                SELECT t.buchtext, ke.ereigniss_krzbez
                FROM transaktionen t, kontenereignisse ke
                WHERE t.transaktions_id = %s
                AND ke.ereigniss_id = t.ereigniss_id
                """.formatted(transaktions_id));

        try {
            getter.first();

            returnValue = getter.getString("buchtext") + "//" + getter.getString("ereigniss_krzbez");
        } catch (Exception e) {
            System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
                    + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
            System.err.println("Fehler beim ermitteln des Buchungstextes!");
            System.exit(1);
        }

        return returnValue;
    }

    private boolean existSplittedPartInIpp(String transaktions_id) {
        DBTools getter = new DBTools(cn);
        boolean returnValue = false;

        getter.select("""
                SELECT COUNT(*) anzahl
                FROM income_per_person ipp
                WHERE ipp.transaktions_id = %s
                """.formatted(transaktions_id));

        try {
            getter.first();

            returnValue = getter.getInt("anzahl") > 0 ? true : false;
        } catch (Exception e) {
            System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
                    + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
            System.err.println("Fehler beim ermitteln des vorhandenseins von gesplitteten Einkommen!");
            System.exit(1);
        }

        return returnValue;
    }

    private boolean is_liqui_fix(String txtAbrMonat) {
        // check if a row in the table abschluss with the same value in the argument
        // txtAbrMonat
        // exist and if the field abgeschlossen is true

        DBTools getter = new DBTools(cn);
        boolean returnValue = false;

        getter.select("""
                SELECT abgeschlossen
                FROM abschluss
                WHERE liqui_monat = '%s'
                """.formatted(txtAbrMonat));

        try {
            getter.beforeFirst();

            while (getter.next()) {
                returnValue = getter.getBoolean("abgeschlossen");
            }

        } catch (Exception e) {
            System.err.println(this.getClass().getName() + "/" + e.getStackTrace()[2].getMethodName() + " (Line: "
                    + e.getStackTrace()[0].getLineNumber() + "): " + e.toString());
            System.err.println("Fehler beim ermitteln des vorhandenseins von gesplitteten Einkommen!");
            System.exit(1);
        }

        return returnValue;
    }
}
