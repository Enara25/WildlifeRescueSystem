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
import model.Reporter;
import model.RescueIncident;
import model.RescueTeam;
import model.Reptile;
import model.TeamStatus;
import service.RescueCoordinator;

import java.util.List;
import java.util.Set;

/**
 * Entry point of the application: Java starts running the program from main().
 * For now it runs a short demo through the RescueCoordinator.
 * It will be replaced by the console menu later.
 */
public class Main {

    // public = Java can call it from outside; static = runs without creating a Main object;
    // void = returns nothing; String[] args = command-line arguments (not used).
    public static void main(String[] args) {
        System.out.println("Urban Wildlife Rescue Coordination System - starting...");

        // EXCEPTION HANDLING: catching the PARENT class catches all 8 custom exceptions.
        try {
            runDemo();
        } catch (WildlifeRescueException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private static void runDemo() throws WildlifeRescueException {
        // The coordinator is the only object Main needs: it uses the helpers for us.
        RescueCoordinator coordinator = new RescueCoordinator();

        // Register Rescue Team
        coordinator.registerTeam(new RescueTeam("T01", List.of("Kasun", "Dilini"),
                Set.of(AnimalType.BIRD, AnimalType.MAMMAL), Set.of("Bird handling", "Mammal handling"),
                List.of(new Equipment("Animal carrier"), new Equipment("Net")), 2, TeamStatus.AVAILABLE));
        coordinator.registerTeam(new RescueTeam("T02", List.of("Ruwan"),
                Set.of(AnimalType.REPTILE), Set.of("Venomous reptile handling"),
                List.of(new Equipment("Snake hook")), 1, TeamStatus.AVAILABLE));

        // Report Incident (POLYMORPHISM: each Animal variable holds a Bird or Reptile)
        Reporter reporter = new Reporter("Nimal Perera", "0771234567", "nimal@example.com");
        Animal owl = new Bird("Barn owl", AnimalCondition.INJURED, false);
        Animal cobra = new Reptile("Cobra", AnimalCondition.DISPLACED, true);
        RescueIncident owlIncident = new RescueIncident(owl, new Location("Galle Road, Colombo 3", LocationRisk.HIGH),
                1, true, List.of(new Equipment("Animal carrier")), reporter);
        RescueIncident cobraIncident = new RescueIncident(cobra, new Location("Garden, Nugegoda", LocationRisk.MEDIUM),
                1, true, List.of(new Equipment("Snake hook")), reporter);
        coordinator.reportIncident(owlIncident);
        coordinator.reportIncident(cobraIncident);

        // Assign Rescue Team: take the best suitable team for each incident
        for (RescueIncident incident : coordinator.getAllIncidents()) {
            List<RescueTeam> suitable = coordinator.findTeams(incident.getId());
            if (suitable.isEmpty()) {
                System.out.println(incident.getId() + ": no suitable team, stays PENDING_ASSIGNMENT");
            } else {
                coordinator.assignTeam(incident.getId(), suitable.get(0).getId());
                System.out.println(incident.getId() + ": assigned to " + suitable.get(0).getId());
            }
        }

        // Update Incident Status: the owl rescue is finished
        coordinator.updateStatus(owlIncident.getId(), IncidentStatus.COMPLETED);

        // Generate Rescue Report
        coordinator.generateReport();

        // Exception check: a second team with the same ID is rejected, not a crash.
        try {
            coordinator.registerTeam(new RescueTeam("T01", List.of("Amal"), Set.of(AnimalType.BIRD),
                    Set.of(), List.of(), 1, TeamStatus.AVAILABLE));
        } catch (WildlifeRescueException e) {
            System.out.println("Duplicate team check -> " + e.getMessage());
        }
    }
}
