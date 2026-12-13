package com.mycompany.freelancemanager;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import javax.swing.*;

public class InvoicePanel extends JPanel {
    private final Database db;
    private final JComboBox<Client> clients = new JComboBox<>();
    private final JTextArea from = new JTextArea(5, 30);
    private final JTextArea payment = new JTextArea(5, 30);

    public InvoicePanel(Database db) throws SQLException {
        super(new BorderLayout(8, 8));
        this.db = db;
        // Typed in the app and stored locally, so it never ends up on GitHub
        from.setText(db.setting("from"));
        payment.setText(db.setting("payment"));

        JPanel details = new JPanel(new GridLayout(1, 2, 8, 0));
        details.add(titled("Your name and contact details", from));
        details.add(titled("Payment details", payment));
        JButton create = new JButton("Create PDF invoice");
        create.addActionListener(e -> createInvoice());
        JPanel bottom = new JPanel();
        bottom.add(new JLabel("Client"));
        bottom.add(clients);
        bottom.add(create);
        add(details, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        reload();
    }

    private JScrollPane titled(String title, JTextArea area) {
        JScrollPane pane = new JScrollPane(area);
        pane.setBorder(BorderFactory.createTitledBorder(title));
        return pane;
    }

    public void reload() {
        try {
            clients.removeAllItems();
            for (Client c : db.clients()) {
                clients.addItem(c);
            }
        } catch (SQLException ex) {
            show("Database error: " + ex.getMessage());
        }
    }

    private void createInvoice() {
        Client client = (Client) clients.getSelectedItem();
        if (client == null || from.getText().isBlank()) {
            show("Choose a client and enter your name and contact details.");
            return;
        }
        try {
            db.saveSetting("from", from.getText());
            db.saveSetting("payment", payment.getText());
            List<InvoiceLine> lines = db.unbilled(client.id());
            if (lines.isEmpty()) {
                show("No unbilled time for this client. Stop any running timer first.");
                return;
            }
            int number = db.nextInvoiceNumber();
            JFileChooser chooser = new JFileChooser();
            chooser.setSelectedFile(new File("Invoice-" + number + ".pdf"));
            if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            File file = chooser.getSelectedFile();
            if (!file.getName().toLowerCase().endsWith(".pdf")) {
                file = new File(file.getPath() + ".pdf");
            }
            if (file.exists() && JOptionPane.showConfirmDialog(this, "Replace " + file.getName() + "?",
                    "File exists", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
                return;
            }
            InvoicePdf.write(file, number, from.getText(), payment.getText(), client, lines);
            // Only mark the time as billed once the PDF has been saved
            db.recordInvoice(number, client.id(), lines);
            show("Invoice saved to " + file.getAbsolutePath());
        } catch (SQLException | IOException ex) {
            show("Could not create the invoice: " + ex.getMessage());
        }
    }

    private void show(String message) {
        JOptionPane.showMessageDialog(this, message);
    }
}
