/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package exception;

/**
 * Brief error case: "invalid priority information".
 * Thrown by RescueIncident.setPriority() when the score is negative
 * or the priority level is missing.
 */
public class InvalidPriorityException extends WildlifeRescueException {

    public InvalidPriorityException(String message) {
        super(message);
    }
}
