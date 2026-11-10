/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package exception;

/**
 * Brief error case: "missing location".
 * Thrown by the Location and RescueIncident constructors when no location
 * is given. Without a location, a team cannot find the animal.
 */
public class MissingLocationException extends WildlifeRescueException {

    // No parameters needed: the message is always the same.
    public MissingLocationException() {
        super("Location is required. Enter the approximate place the animal was found.");
    }
}
