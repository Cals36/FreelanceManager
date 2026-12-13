package com.mycompany.freelancemanager;

public record Client(int id, String name, String email) {
    // ComboBox uses toString() to label each option
    @Override
    public String toString() {
        return name;
    }
}
