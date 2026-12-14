package com.mycompany.freelancemanager;

import java.math.BigDecimal;
import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** All SQL lives here, so the UI never talks to the database directly. */
public class Database {
    // Stored in the home folder so "mvn clean" can't delete your data
    private final String url;

    public Database() throws SQLException {
        this(System.getProperty("user.home") + "/freelance.db");
    }

    // Tests pass a temporary file so they never touch real data
    public Database(String file) throws SQLException {
        url = "jdbc:sqlite:" + file;
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS clients ("
                    + "id INTEGER PRIMARY KEY, name TEXT NOT NULL, email TEXT)");
            // Rate is TEXT to keep the exact decimal value
            s.execute("CREATE TABLE IF NOT EXISTS projects ("
                    + "id INTEGER PRIMARY KEY, client_id INTEGER NOT NULL REFERENCES clients(id), "
                    + "title TEXT NOT NULL, rate TEXT NOT NULL)");
            // ended stays NULL while the timer runs, so closing the app loses nothing
            s.execute("CREATE TABLE IF NOT EXISTS time_entries ("
                    + "id INTEGER PRIMARY KEY, project_id INTEGER NOT NULL REFERENCES projects(id), "
                    + "started INTEGER NOT NULL, ended INTEGER)");
            s.execute("CREATE TABLE IF NOT EXISTS invoices ("
                    + "id INTEGER PRIMARY KEY, client_id INTEGER NOT NULL REFERENCES clients(id), "
                    + "created TEXT NOT NULL)");
            s.execute("CREATE TABLE IF NOT EXISTS settings (name TEXT PRIMARY KEY, value TEXT)");
            // Each session keeps its own rate, so editing a project can't rewrite past earnings
            try (ResultSet r = c.getMetaData().getColumns(null, null, "time_entries", "rate")) {
                if (!r.next()) {
                    s.execute("ALTER TABLE time_entries ADD COLUMN rate TEXT");
                    s.execute("UPDATE time_entries SET rate = "
                            + "(SELECT rate FROM projects WHERE projects.id = project_id)");
                }
            }
            // Upgrade databases made before invoicing, without losing their data
            try (ResultSet r = c.getMetaData().getColumns(null, null, "time_entries", "invoice_id")) {
                if (!r.next()) {
                    s.execute("ALTER TABLE time_entries ADD COLUMN invoice_id INTEGER");
                }
            }
        }
    }

    private Connection connect() throws SQLException {
        Connection c = DriverManager.getConnection(url);
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA foreign_keys = ON"); // off by default in SQLite
        }
        return c;
    }

    public void addClient(String name, String email) throws SQLException {
        update("INSERT INTO clients(name, email) VALUES(?, ?)", name, email);
    }

    public void addProject(int clientId, String title, BigDecimal rate) throws SQLException {
        update("INSERT INTO projects(client_id, title, rate) VALUES(?, ?, ?)",
                clientId, title, rate.toPlainString());
    }

    // Placeholders (?) protect against SQL injection
    private int update(String sql, Object... values) throws SQLException {
        try (Connection c = connect(); PreparedStatement p = c.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                p.setObject(i + 1, values[i]);
            }
            return p.executeUpdate();
        }
    }

    public List<Client> clients() throws SQLException {
        List<Client> list = new ArrayList<>();
        try (Connection c = connect(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT id, name, email FROM clients ORDER BY name")) {
            while (r.next()) {
                list.add(new Client(r.getInt(1), r.getString(2), r.getString(3)));
            }
        }
        return list;
    }

    public List<Project> projects() throws SQLException {
        List<Project> list = new ArrayList<>();
        String sql = "SELECT p.id, c.name, p.title, p.rate FROM projects p "
                + "JOIN clients c ON c.id = p.client_id ORDER BY c.name, p.title";
        try (Connection c = connect(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery(sql)) {
            while (r.next()) {
                list.add(new Project(r.getInt(1), r.getString(2), r.getString(3),
                        new BigDecimal(r.getString(4))));
            }
        }
        return list;
    }

    public void startTimer(int projectId) throws SQLException {
        update("INSERT INTO time_entries(project_id, started, rate) "
                + "SELECT id, ?, rate FROM projects WHERE id = ?",
                Instant.now().getEpochSecond(), projectId);
    }

    public void stopTimer() throws SQLException {
        update("UPDATE time_entries SET ended = ? WHERE ended IS NULL",
                Instant.now().getEpochSecond());
    }

    // Newest first; a running session is measured up to the current time
    public List<Session> sessions() throws SQLException {
        List<Session> list = new ArrayList<>();
        String sql = "SELECT t.id, c.name, t.invoice_id, p.title, t.rate, t.started, t.ended "
                + "FROM time_entries t JOIN projects p ON p.id = t.project_id "
                + "JOIN clients c ON c.id = p.client_id ORDER BY t.id DESC";
        try (Connection c = connect(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery(sql)) {
            while (r.next()) {
                long started = r.getLong(6);
                long ended = r.getLong(7);
                boolean running = r.wasNull();
                long end = running ? Instant.now().getEpochSecond() : ended;
                r.getInt(3);
                boolean billed = !r.wasNull();
                list.add(new Session(r.getInt(1), r.getString(2), billed,
                        new TimeEntry(r.getString(4), new BigDecimal(r.getString(5)),
                                Instant.ofEpochSecond(started), end - started, running)));
            }
        }
        return list;
    }

    public void editClient(int id, String name, String email) throws SQLException {
        update("UPDATE clients SET name = ?, email = ? WHERE id = ?", name, email, id);
    }

    public void editProject(int id, String title, BigDecimal rate) throws SQLException {
        update("UPDATE projects SET title = ?, rate = ? WHERE id = ?",
                title, rate.toPlainString(), id);
    }

    // Foreign keys stop these from removing records that others depend on
    public void deleteClient(int id) throws SQLException {
        update("DELETE FROM clients WHERE id = ?", id);
    }

    public void deleteProject(int id) throws SQLException {
        update("DELETE FROM projects WHERE id = ?", id);
    }

    // Returns false for billed time, which must stay as proof of the invoice
    public boolean deleteSession(int id) throws SQLException {
        return update("DELETE FROM time_entries WHERE id = ? AND invoice_id IS NULL", id) == 1;
    }

    public String setting(String name) throws SQLException {
        try (Connection c = connect(); PreparedStatement p =
                c.prepareStatement("SELECT value FROM settings WHERE name = ?")) {
            p.setString(1, name);
            try (ResultSet r = p.executeQuery()) {
                return r.next() ? r.getString(1) : "";
            }
        }
    }

    public void saveSetting(String name, String value) throws SQLException {
        update("INSERT OR REPLACE INTO settings(name, value) VALUES(?, ?)", name, value);
    }

    // Finished work for this client that hasn't been billed yet
    public List<InvoiceLine> unbilled(int clientId) throws SQLException {
        List<InvoiceLine> list = new ArrayList<>();
        String sql = "SELECT t.id, p.title, t.rate, t.started, t.ended FROM time_entries t "
                + "JOIN projects p ON p.id = t.project_id WHERE p.client_id = ? "
                + "AND t.ended IS NOT NULL AND t.invoice_id IS NULL ORDER BY t.started";
        try (Connection c = connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, clientId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    TimeEntry entry = new TimeEntry(r.getString(2), new BigDecimal(r.getString(3)),
                            Instant.ofEpochSecond(r.getLong(4)), r.getLong(5) - r.getLong(4), false);
                    list.add(new InvoiceLine(r.getInt(1), entry));
                }
            }
        }
        return list;
    }

    public int nextInvoiceNumber() throws SQLException {
        try (Connection c = connect(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT COALESCE(MAX(id), 0) + 1 FROM invoices")) {
            return r.getInt(1);
        }
    }

    // One transaction: the invoice and its billed entries are saved together or not at all
    public void recordInvoice(int number, int clientId, List<InvoiceLine> lines)
            throws SQLException {
        try (Connection c = connect()) {
            c.setAutoCommit(false);
            try (PreparedStatement add = c.prepareStatement(
                    "INSERT INTO invoices(id, client_id, created) VALUES(?, ?, date('now', 'localtime'))");
                 PreparedStatement mark = c.prepareStatement(
                    "UPDATE time_entries SET invoice_id = ? WHERE id = ?")) {
                add.setInt(1, number);
                add.setInt(2, clientId);
                add.executeUpdate();
                for (InvoiceLine line : lines) {
                    mark.setInt(1, number);
                    mark.setInt(2, line.entryId());
                    mark.executeUpdate();
                }
                c.commit();
            } catch (SQLException ex) {
                c.rollback();
                throw ex;
            }
        }
    }
}
