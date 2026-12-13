package com.mycompany.freelancemanager;

import java.math.BigDecimal;
import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** All SQL lives here, so the UI never talks to the database directly. */
public class Database {
    // Stored in the home folder so "mvn clean" can't delete your data
    private static final String URL =
            "jdbc:sqlite:" + System.getProperty("user.home") + "/freelance.db";

    public Database() throws SQLException {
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
        }
    }

    private Connection connect() throws SQLException {
        Connection c = DriverManager.getConnection(URL);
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
    private void update(String sql, Object... values) throws SQLException {
        try (Connection c = connect(); PreparedStatement p = c.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                p.setObject(i + 1, values[i]);
            }
            p.executeUpdate();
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
        update("INSERT INTO time_entries(project_id, started) VALUES(?, ?)",
                projectId, Instant.now().getEpochSecond());
    }

    public void stopTimer() throws SQLException {
        update("UPDATE time_entries SET ended = ? WHERE ended IS NULL",
                Instant.now().getEpochSecond());
    }

    // Newest first; a running entry is measured up to the current time
    public List<TimeEntry> timeEntries() throws SQLException {
        List<TimeEntry> list = new ArrayList<>();
        String sql = "SELECT p.title, p.rate, t.started, t.ended FROM time_entries t "
                + "JOIN projects p ON p.id = t.project_id ORDER BY t.id DESC";
        try (Connection c = connect(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery(sql)) {
            while (r.next()) {
                long started = r.getLong(3);
                long ended = r.getLong(4);
                boolean running = r.wasNull();
                long end = running ? Instant.now().getEpochSecond() : ended;
                list.add(new TimeEntry(r.getString(1), new BigDecimal(r.getString(2)),
                        Instant.ofEpochSecond(started), end - started, running));
            }
        }
        return list;
    }
}
