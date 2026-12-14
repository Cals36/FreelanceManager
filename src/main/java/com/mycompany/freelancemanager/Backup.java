package com.mycompany.freelancemanager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

public class Backup {
    private static final int KEEP = 7;

    // One copy per day, taken at the first launch of that day
    public static void run(Path home) throws IOException {
        Path data = home.resolve("freelance.db");
        if (!Files.exists(data)) {
            return;
        }
        Path folder = Files.createDirectories(home.resolve("freelance-backups"));
        Path today = folder.resolve("freelance-" + LocalDate.now() + ".db");
        if (!Files.exists(today)) {
            Files.copy(data, today);
        }
        // Dated names sort oldest first, so trim from the front
        try (Stream<Path> files = Files.list(folder)) {
            List<Path> copies = files.filter(f -> f.getFileName().toString()
                    .matches("freelance-\\d{4}-\\d{2}-\\d{2}\\.db")).sorted().toList();
            for (int i = 0; i < copies.size() - KEEP; i++) {
                Files.delete(copies.get(i));
            }
        }
    }
}
