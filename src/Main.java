/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
import exception.WildlifeRescueException;
import model.Animal;
import model.AnimalCondition;
import model.AnimalType;
import model.Bird;
import model.Equipment;
import model.Location;
import model.LocationRisk;
import model.Reporter;
import model.RescueIncident;
import model.RescueTeam;
import model.TeamStatus;
import ui.InputValidator;

import java.util.List;
import java.util.Set;

/**
 * Entry point of the application: Java starts running the program from main().
 * For now it runs a short demo that creates sample objects to show the model classes working.
 */
public class Main {

    // public = Java can call it from outside; static = runs without creating a Main object;
    // void = returns nothing; String[] args = command-line arguments (not used).
    public static void main(String[] args) {
        System.out.println("Urban Wildlife Rescue Coordination System - starting...");

        // EXCEPTION HANDLING: the constructors below can throw checked exceptions,
        // so Java forces us to catch them. Catching the PARENT class catches all
        // 8 custom exceptions (polymorphism).
        try {
            Reporter reporter = new Reporter("Nimal Perera", "0771234567", "nimal@example.com");

            // POLYMORPHISM: the variable type is Animal (the parent), but the object is a Bird.
            Animal owl = new Bird("Barn owl", AnimalCondition.INJURED, false);
            // Built from text: InputValidator turns the text into enum values and the
            // factory method Animal.create(...) picks the right subclass (here, Mammal).
            Animal monkey = Animal.create(InputValidator.parseAnimalType("mammal"), "Toque macaque",
                    InputValidator.parseCondition("trapped"), false);

            // Each new incident gets its own ID automatically: INC-0001, INC-0002 ...
            RescueIncident i1 = new RescueIncident(owl, new Location("Galle Road, Colombo 3", LocationRisk.HIGH),
                    1, true, List.of(new Equipment("Animal carrier")), reporter);
            RescueIncident i2 = new RescueIncident(monkey, new Location("Rooftop, Kandy", LocationRisk.HIGH),
                    2, false, List.of(new Equipment("Climbing gear")), reporter);

            RescueTeam team = new RescueTeam("T01", List.of("Kasun", "Dilini"),
                    Set.of(AnimalType.BIRD, AnimalType.MAMMAL), Set.of("Bird handling", "Mammal handling"),
                    List.of(new Equipment("Animal carrier")), 2, TeamStatus.AVAILABLE);

            System.out.println(i1);
            System.out.println(i2);
            System.out.println(team);

            // This line throws on purpose: the team has no climbing gear.
            team.addIncident(i2);
        } catch (WildlifeRescueException e) {
            // The program prints the message instead of crashing.
            System.out.println("Error: " + e.getMessage());
        }

        // INPUT VALIDATION: a bad value is rejected with a clear message.
        try {
            InputValidator.parseAnimalType("dragon");
        } catch (WildlifeRescueException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }
}
