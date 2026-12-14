package com.mycompany.freelancemanager;

public record Session(int id, String client, boolean billed, TimeEntry entry) {
}
