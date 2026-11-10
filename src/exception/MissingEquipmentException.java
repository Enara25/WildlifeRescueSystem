/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package exception;

import java.util.List;

/**
 * Brief error case: "attempting to assign a team without the required equipment".
 * Thrown by RescueTeam.addIncident() when the team does not own every item
 * the incident needs. The message lists the missing items.
 */
public class MissingEquipmentException extends WildlifeRescueException {

    // List<?> means "a list of any type", so this works with a List<Equipment>
    // without the exception package depending on the model package.
    public MissingEquipmentException(String teamId, List<?> missing) {
        super("Team " + teamId + " is missing required equipment: " + missing);
    }
}
