package com.mycompany.freelancemanager;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class TimerPanel extends JPanel {
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private final Database db;
    private final JComboBox<Choice> picker = new JComboBox<>();
    private final JButton start = new JButton("Start");
    private final JButton stop = new JButton("Stop");
    private final JLabel total = new JLabel();
    private final DefaultTableModel rows =
            new DefaultTableModel(new String[]{"Project", "Started", "Time", "Earned (R)"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final JTable table = new JTable(rows);
    private List<Session> shown = List.of();

    // Shows "Client - Project" in the drop-down while keeping the id
    private record Choice(Project project) {
        @Override
        public String toString() {
            return project.clientName() + " - " + project.title();
        }
    }

    public TimerPanel(Database db) {
        super(new BorderLayout());
        this.db = db;
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(picker);
        controls.add(start);
        controls.add(stop);
        JButton delete = new JButton("Delete selected");
        controls.add(delete);
        controls.add(total);
        delete.addActionListener(e -> deleteSelected());
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(controls, BorderLayout.SOUTH);

        start.addActionListener(e -> {
            Choice choice = (Choice) picker.getSelectedItem();
            if (choice != null) {
                change(() -> db.startTimer(choice.project().id()));
            }
        });
        stop.addActionListener(e -> change(db::stopTimer));

        // Refresh every second so a running timer visibly counts up
        new Timer(1000, e -> {
            if (stop.isEnabled() && isShowing()) {
                showEntries();
            }
        }).start();
        reload();
    }

    public void reload() {
        try {
            picker.removeAllItems();
            for (Project p : db.projects()) {
                picker.addItem(new Choice(p));
            }
            showEntries();
        } catch (SQLException ex) {
            warn(ex);
        }
    }

    private void showEntries() {
        try {
            BigDecimal sum = BigDecimal.ZERO;
            boolean running = false;
            // Remember the selection, because the table is rebuilt every second
            int row = table.getSelectedRow();
            int selected = row < 0 ? -1 : shown.get(row).id();
            rows.setRowCount(0);
            shown = db.sessions();
            for (Session session : shown) {
                TimeEntry t = session.entry();
                rows.addRow(new Object[]{t.project(), DATE.format(t.started()),
                    t.duration(), t.earned().toPlainString()});
                sum = sum.add(t.earned());
                running |= t.running();
            }
            for (int i = 0; i < shown.size(); i++) {
                if (shown.get(i).id() == selected) {
                    table.setRowSelectionInterval(i, i);
                }
            }
            total.setText("Total earned: R" + sum.toPlainString());
            // Only one timer may run at a time
            start.setEnabled(!running && picker.getItemCount() > 0);
            stop.setEnabled(running);
        } catch (SQLException ex) {
            warn(ex);
        }
    }

    private void deleteSelected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a session first.");
            return;
        }
        int id = shown.get(row).id();
        if (JOptionPane.showConfirmDialog(this, "Delete this session?", "Confirm",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            change(() -> {
                if (!db.deleteSession(id)) {
                    JOptionPane.showMessageDialog(this, "Invoiced time can't be deleted.");
                }
            });
        }
    }

    private interface SqlAction {
        void run() throws SQLException;
    }

    private void change(SqlAction action) {
        try {
            action.run();
            showEntries();
        } catch (SQLException ex) {
            warn(ex);
        }
    }

    private void warn(SQLException ex) {
        JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage());
    }
}
