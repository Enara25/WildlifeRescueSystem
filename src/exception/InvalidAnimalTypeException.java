/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package exception;

/**
 * Brief error case: "invalid animal types".
 * Thrown when the animal type entered (by the user or in a CSV file)
 * is not BIRD, REPTILE or MAMMAL.
 */
public class InvalidAnimalTypeException extends WildlifeRescueException {

    // The message tells the user what they typed and what is allowed.
    public InvalidAnimalTypeException(String enteredType) {
        super("Invalid animal type: \"" + enteredType + "\". Use BIRD, REPTILE or MAMMAL.");
    }
}
