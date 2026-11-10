/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package exception;

/**
 * Brief error case: "invalid team information".
 * Thrown by the RescueTeam constructor when the team has no ID, no members,
 * no animal types, or a maximum workload below 1.
 */
public class InvalidTeamException extends WildlifeRescueException {

    public InvalidTeamException(String message) {
        super(message);
    }
}
