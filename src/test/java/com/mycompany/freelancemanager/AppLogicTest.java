package com.mycompany.freelancemanager;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AppLogicTest {
    @TempDir
    Path folder;

    private TimeEntry entry(long seconds) {
        return new TimeEntry("Website", new BigDecimal("250"), Instant.now(), seconds, false);
    }

    @Test
    void earningsAreRoundedToCents() {
        assertEquals(new BigDecimal("4.17"), entry(60).earned());
        assertEquals(new BigDecimal("4.24"), entry(61).earned());
        assertEquals("01:01:01", entry(3661).duration());
    }

    @Test
    void historyIsProtected() throws SQLException {
        Database db = new Database(folder.resolve("test.db").toString());
        db.addClient("Test", "");
        int client = db.clients().get(0).id();
        db.addProject(client, "Website", new BigDecimal("250"));
        int project = db.projects().get(0).id();
        db.startTimer(project);
        db.stopTimer();

        // A new rate must not rewrite past sessions
        db.editProject(project, "Website", new BigDecimal("400"));
        assertEquals(new BigDecimal("250"), db.sessions().get(0).entry().rate());

        // Invoiced time and linked clients can't be deleted
        db.recordInvoice(1, client, db.unbilled(client));
        assertFalse(db.deleteSession(db.sessions().get(0).id()));
        assertThrows(SQLException.class, () -> db.deleteClient(client));
    }
}
