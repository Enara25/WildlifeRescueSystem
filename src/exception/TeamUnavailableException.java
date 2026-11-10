/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package exception;

/**
 * Brief error case: "attempting to assign an unavailable team".
 * Thrown by RescueTeam.addIncident() when the team is off duty
 * (UNAVAILABLE) or already working at its maximum number of incidents.
 */
public class TeamUnavailableException extends WildlifeRescueException {

    public TeamUnavailableException(String teamId) {
        super("Team " + teamId + " is not available (off duty or at full capacity).");
    }
}
