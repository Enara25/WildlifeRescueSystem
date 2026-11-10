/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package model;

import exception.MissingLocationException;

/**
 * The approximate place an animal was found and how risky that place is.
 *
 * COMPOSITION (class diagram): each RescueIncident owns one Location.
 * The Location is created for that incident and has no meaning without it.
 */
public class Location {

    private final String address;
    private final LocationRisk risk;

    // "throws MissingLocationException" warns every caller that this can fail.
    // Because it is a CHECKED exception, the compiler forces the caller to
    // handle it (try/catch) or pass it on (throws). The brief asks us to
    // handle a missing location, so this cannot be forgotten.
    public Location(String address, LocationRisk risk) throws MissingLocationException {
        if (address == null || address.isBlank()) {
            throw new MissingLocationException();
        }
        // A null risk is a programming mistake, not a user mistake,
        // so it uses Java's built-in unchecked exception.
        if (risk == null) {
            throw new IllegalArgumentException("Location risk must not be null");
        }
        this.address = address.trim();
        this.risk = risk;
    }

    public String getAddress() {
        return address;
    }

    public LocationRisk getRisk() {
        return risk;
    }

    @Override
    public String toString() {
        return address + " [" + risk + " risk]";
    }
}
