package com.mycompany.freelancemanager;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.math.BigDecimal;
import java.sql.SQLException;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class App {
    private final Database db;
    private final JFrame frame = new JFrame("Freelance Manager");
    private final DefaultTableModel clientRows = model("Name", "Email");
    private final DefaultTableModel projectRows = model("Client", "Project", "Rate (R/hour)");
    private final JComboBox<Client> clientPicker = new JComboBox<>();

    public App() throws SQLException {
        db = new Database();
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Clients", clientsPanel());
        tabs.addTab("Projects", projectsPanel());
        TimerPanel timer = new TimerPanel(db);
        tabs.addTab("Timer", timer);
        // Reload on tab change so new projects appear in the timer's list
        InvoicePanel invoices = new InvoicePanel(db);
        tabs.addTab("Invoices", invoices);
        tabs.addChangeListener(e -> {
            timer.reload();
            invoices.reload();
        });
        refresh();
        frame.add(tabs);
        frame.setSize(750, 450);
        frame.setLocationRelativeTo(null); // centre on screen
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
    }

    private JPanel clientsPanel() {
        JTextField name = new JTextField(14);
        JTextField email = new JTextField(18);
        JButton add = new JButton("Add client");
        add.addActionListener(e -> {
            String mail = email.getText().trim();
            if (name.getText().isBlank()) {
                warn("Enter a client name.");
            } else if (!mail.isEmpty() && !mail.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
                warn("That email address doesn't look right.");
            } else {
                save(() -> db.addClient(name.getText().trim(), mail), name, email);
            }
        });
        return panel(clientRows, new JLabel("Name"), name, new JLabel("Email"), email, add);
    }

    private JPanel projectsPanel() {
        JTextField title = new JTextField(14);
        JTextField rate = new JTextField(7);
        JButton add = new JButton("Add project");
        add.addActionListener(e -> {
            Client client = (Client) clientPicker.getSelectedItem();
            // Up to 7 digits and 2 decimals; rejects negatives and text
            String amount = rate.getText().trim().replace(',', '.');
            if (client == null || title.getText().isBlank()) {
                warn("Choose a client and enter a title.");
            } else if (!amount.matches("\\d{1,7}(\\.\\d{1,2})?")) {
                warn("Enter a rate such as 250 or 250.50.");
            } else {
                save(() -> db.addProject(client.id(), title.getText().trim(),
                        new BigDecimal(amount)), title, rate);
            }
        });
        return panel(projectRows, clientPicker, new JLabel("Title"), title,
                new JLabel("Rate"), rate, add);
    }

    // Table on top, input row underneath
    private JPanel panel(DefaultTableModel rows, JComponent... inputs) {
        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (JComponent input : inputs) {
            form.add(input);
        }
        JPanel panel = new JPanel(new BorderLayout());
        panel.add(new JScrollPane(new JTable(rows)), BorderLayout.CENTER);
        panel.add(form, BorderLayout.SOUTH);
        return panel;
    }

    private static DefaultTableModel model(String... headings) {
        return new DefaultTableModel(headings, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; // edits would not be saved to the database
            }
        };
    }

    // Lets save() accept code that throws SQLException
    private interface SqlAction {
        void run() throws SQLException;
    }

    private void save(SqlAction action, JTextField... toClear) {
        try {
            action.run();
            for (JTextField field : toClear) {
                field.setText("");
            }
            refresh();
        } catch (SQLException ex) {
            warn("Database error: " + ex.getMessage());
        }
    }

    private void refresh() throws SQLException {
        clientRows.setRowCount(0);
        clientPicker.removeAllItems();
        for (Client c : db.clients()) {
            clientRows.addRow(new Object[]{c.name(), c.email()});
            clientPicker.addItem(c);
        }
        projectRows.setRowCount(0);
        for (Project p : db.projects()) {
            projectRows.addRow(new Object[]{p.clientName(), p.title(), p.hourlyRate().toPlainString()});
        }
    }

    private void warn(String message) {
        JOptionPane.showMessageDialog(frame, message, "Check input", JOptionPane.WARNING_MESSAGE);
    }

    public static void main(String[] args) {
        // Swing components must be created on the event dispatch thread
        SwingUtilities.invokeLater(() -> {
            try {
                new App().frame.setVisible(true);
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(null, "Could not open database: " + ex.getMessage());
            }
        });
    }
}
