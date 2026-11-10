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
import model.IncidentStatus;
import model.Location;
import model.LocationRisk;
import model.PriorityLevel;
import model.Reporter;
import model.RescueIncident;
import model.RescueTeam;
import model.Reptile;
import model.TeamStatus;
import service.IncidentManager;
import service.PriorityCalculator;
import service.TeamMatcher;
import ui.InputValidator;

import java.util.List;
import java.util.Set;

/**
 * Entry point of the application: Java starts running the program from main().
 * For now it runs a short demo of the model and service classes.
 * It will be replaced by the console menu once RescueCoordinator is built.
 */
public class Main {

    // public = Java can call it from outside; static = runs without creating a Main object;
    // void = returns nothing; String[] args = command-line arguments (not used).
    public static void main(String[] args) {
        System.out.println("Urban Wildlife Rescue Coordination System - starting...");

        // EXCEPTION HANDLING: runDemo() declares "throws WildlifeRescueException".
        // Catching the PARENT class catches all 8 custom exceptions (polymorphism).
        try {
            runDemo();
        } catch (WildlifeRescueException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private static void runDemo() throws WildlifeRescueException {
        Reporter reporter = new Reporter("Nimal Perera", "0771234567", "nimal@example.com");

        // POLYMORPHISM: the variable type is Animal (the parent), but each object is
        // a Bird, Reptile or Mammal. owl.getRiskFactor() runs the Bird version.
        Animal owl = new Bird("Barn owl", AnimalCondition.INJURED, false);
        Animal cobra = new Reptile("Cobra", AnimalCondition.DISPLACED, true);
        Animal monkey = Animal.create(InputValidator.parseAnimalType("mammal"), "Toque macaque",
                InputValidator.parseCondition("trapped"), false);

        RescueIncident i1 = new RescueIncident(owl, new Location("Galle Road, Colombo 3", LocationRisk.HIGH),
                1, true, List.of(new Equipment("Animal carrier")), reporter);
        RescueIncident i2 = new RescueIncident(cobra, new Location("Garden, Nugegoda", LocationRisk.MEDIUM),
                1, true, List.of(new Equipment("Snake hook")), reporter);
        RescueIncident i3 = new RescueIncident(monkey, new Location("Rooftop, Kandy", LocationRisk.HIGH),
                2, false, List.of(new Equipment("Climbing gear")), reporter);

        // SERVICES: one object of each, used for all incidents.
        PriorityCalculator calculator = new PriorityCalculator();
        IncidentManager manager = new IncidentManager();
        TeamMatcher matcher = new TeamMatcher();

        // 1. Assess each incident's priority, then store it.
        System.out.println("\nPriority assessment:");
        for (RescueIncident incident : List.of(i1, i2, i3)) {
            PriorityLevel level = calculator.assess(incident);
            manager.addIncident(incident);
            System.out.println("  " + incident.getId() + " " + incident.getAnimal().getSpecies()
                    + " -> score " + incident.getPriorityScore() + " = " + level);
        }

        RescueTeam birdTeam = new RescueTeam("T01", List.of("Kasun", "Dilini"),
                Set.of(AnimalType.BIRD, AnimalType.MAMMAL), Set.of("Bird handling", "Mammal handling"),
                List.of(new Equipment("Animal carrier"), new Equipment("Net")), 2, TeamStatus.AVAILABLE);
        RescueTeam reptileTeam = new RescueTeam("T02", List.of("Ruwan"),
                Set.of(AnimalType.REPTILE), Set.of("Venomous reptile handling"),
                List.of(new Equipment("Snake hook")), 1, TeamStatus.AVAILABLE);
        List<RescueTeam> teams = List.of(birdTeam, reptileTeam);

        // 2. Most urgent first: find suitable teams and assign the best one.
        //    If no team is suitable, the incident stays PENDING_ASSIGNMENT.
        System.out.println("\nTeam matching:");
        for (RescueIncident incident : manager.getPending()) {
            List<RescueTeam> suitable = matcher.findSuitableTeams(incident, teams);
            if (suitable.isEmpty()) {
                System.out.println("  " + incident.getId() + ": no suitable team, stays PENDING_ASSIGNMENT");
                continue;
            }
            RescueTeam best = suitable.get(0);
            best.addIncident(incident);
            incident.assignTeam(best);
            incident.updateStatus(IncidentStatus.ASSIGNED);
            manager.removeFromQueue(incident);
            System.out.println("  " + incident.getId() + ": assigned to " + best.getId());
        }

        // 3. Show everything, most urgent first (sorted by RescueIncident.compareTo()).
        System.out.println("\nIncidents:");
        for (RescueIncident incident : manager.getAll()) {
            System.out.println("  " + incident);
        }

        // 4. Exception check: adding the same incident twice is rejected, not a crash.
        try {
            manager.addIncident(i1);
        } catch (WildlifeRescueException e) {
            System.out.println("\nDuplicate check -> " + e.getMessage());
        }
    }
}
