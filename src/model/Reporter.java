/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package model;

/**
 * Contact details of the person who reported an incident
 * (a member of the public or a staff member).
 *
 * ENCAPSULATION: all fields are private and final, with getters only and
 * no setters, so contact details cannot be changed by mistake after creation.
 * The constructor validates the data, so every Reporter object is valid.
 */
public class Reporter {

    private final String name;
    private final String phone;
    private final String email;

    public Reporter(String name, String phone, String email) {
        // Name is required.
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Reporter name must not be empty");
        }
        // Phone is required and checked with a regular expression:
        //   \\+?      an optional "+" at the start (e.g. +94)
        //   [0-9]{9,12} then 9 to 12 digits
        if (phone == null || !phone.trim().matches("\\+?[0-9]{9,12}")) {
            throw new IllegalArgumentException("Phone must be 9-12 digits, optionally starting with +");
        }
        this.name = name.trim();
        this.phone = phone.trim();
        // Email is optional: store an empty string instead of null,
        // so other code never has to worry about a NullPointerException.
        this.email = (email == null) ? "" : email.trim();
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    @Override
    public String toString() {
        return name + " (" + phone + ")";
    }
}
