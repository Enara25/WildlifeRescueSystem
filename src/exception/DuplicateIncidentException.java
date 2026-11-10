/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package exception;

/**
 * Brief error case: "duplicate incident IDs".
 * Will be thrown by IncidentManager.addIncident() if an incident with the
 * same ID is already stored (for example, the same row loaded twice from a CSV).
 */
public class DuplicateIncidentException extends WildlifeRescueException {

    // Extra field: stores which ID was duplicated, so the caller can use it.
    // This shows that custom exceptions can carry data, not just a message.
    private final String incidentId;

    public DuplicateIncidentException(String incidentId) {
        super("Incident " + incidentId + " already exists.");
        this.incidentId = incidentId;
    }

    public String getIncidentId() {
        return incidentId;
    }
}
