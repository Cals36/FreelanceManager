package com.mycompany.freelancemanager;

// Keeps the entry id so billed work can be marked and never charged twice
public record InvoiceLine(int entryId, TimeEntry entry) {
}
