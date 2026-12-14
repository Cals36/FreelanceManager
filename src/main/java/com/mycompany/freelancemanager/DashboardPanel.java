package com.mycompany.freelancemanager;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class DashboardPanel extends JPanel {
    private final Database db;
    private final JLabel summary = new JLabel();
    private final DefaultTableModel clientRows =
            new DefaultTableModel(new String[]{"Client", "Earned (R)"}, 0);
    private final DefaultTableModel monthRows =
            new DefaultTableModel(new String[]{"Month", "Earned (R)"}, 0);

    public DashboardPanel(Database db) {
        super(new BorderLayout(8, 8));
        this.db = db;
        JPanel tables = new JPanel(new GridLayout(1, 2, 8, 0));
        tables.add(table("By client", clientRows));
        tables.add(table("By month", monthRows));
        summary.setBorder(BorderFactory.createEmptyBorder(10, 10, 0, 10));
        add(summary, BorderLayout.NORTH);
        add(tables, BorderLayout.CENTER);
        reload();
    }

    private JScrollPane table(String title, DefaultTableModel rows) {
        JTable table = new JTable(rows);
        table.setEnabled(false); // read-only report
        JScrollPane pane = new JScrollPane(table);
        pane.setBorder(BorderFactory.createTitledBorder(title));
        return pane;
    }

    public void reload() {
        try {
            BigDecimal billed = BigDecimal.ZERO;
            BigDecimal unbilled = BigDecimal.ZERO;
            long seconds = 0;
            Map<String, BigDecimal> byClient = new TreeMap<>();
            Map<YearMonth, BigDecimal> byMonth = new TreeMap<>(Collections.reverseOrder());
            for (Session s : db.sessions()) {
                TimeEntry t = s.entry();
                if (t.running()) {
                    continue; // only finished work counts
                }
                BigDecimal earned = t.earned();
                if (s.billed()) {
                    billed = billed.add(earned);
                } else {
                    unbilled = unbilled.add(earned);
                }
                seconds += t.seconds();
                byClient.merge(s.client(), earned, BigDecimal::add);
                byMonth.merge(YearMonth.from(t.started().atZone(ZoneId.systemDefault())),
                        earned, BigDecimal::add);
            }
            summary.setText(String.format(
                    "Total: R%s    Invoiced: R%s    Not yet invoiced: R%s    Hours: %.2f",
                    billed.add(unbilled).toPlainString(), billed.toPlainString(),
                    unbilled.toPlainString(), seconds / 3600.0));
            clientRows.setRowCount(0);
            byClient.forEach((name, sum) -> clientRows.addRow(new Object[]{name, sum}));
            monthRows.setRowCount(0);
            byMonth.forEach((month, sum) -> monthRows.addRow(new Object[]{month, sum}));
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage());
        }
    }
}
