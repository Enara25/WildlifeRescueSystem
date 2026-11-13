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
import model.TeamStatus;
import service.RescueCoordinator;

import java.util.List;
import java.util.Set;

/**
 * Entry point of the application: Java starts running the program from main().
 * For now it loads the CSV files, runs a short demo through the RescueCoordinator
 * and saves the results back to the files.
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

        // Load the saved teams and incidents from the CSV files.
        coordinator.loadData();
        System.out.println("Loaded " + coordinator.getTeams().size() + " teams and "
                + coordinator.getAllIncidents().size() + " incidents.");

        // Report Incident: a new report gets the next free ID (after the loaded ones).
        // POLYMORPHISM: the Animal variable holds a Bird object.
        Reporter reporter = new Reporter("Nimal Perera", "0771234567", "nimal@example.com");
        Animal owl = new Bird("Barn owl", AnimalCondition.INJURED, false);
        RescueIncident owlIncident = new RescueIncident(owl, new Location("Galle Road Colombo 3", LocationRisk.HIGH),
                1, true, List.of(new Equipment("Animal carrier")), reporter);
        coordinator.reportIncident(owlIncident);
        System.out.println("New report: " + owlIncident);

        // Assign Rescue Team: most urgent first, take the best suitable team.
        for (RescueIncident incident : coordinator.getAllIncidents()) {
            if (incident.getStatus() != IncidentStatus.PENDING_ASSIGNMENT) {
                continue;
            }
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

        // Save everything, so the next run starts from where this one finished.
        coordinator.saveData();
        System.out.println("Saved teams.csv and incidents.csv");

        // Generate Rescue Report
        coordinator.generateReport();

        // Exception check: T01 was loaded from the file, so registering it again is rejected.
        try {
            coordinator.registerTeam(new RescueTeam("T01", List.of("Amal"), Set.of(AnimalType.BIRD),
                    Set.of(), List.of(), 1, TeamStatus.AVAILABLE));
        } catch (WildlifeRescueException e) {
            System.out.println("Duplicate team check -> " + e.getMessage());
        }
    }
}
