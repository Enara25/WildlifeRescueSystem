/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package ui;

import exception.WildlifeRescueException;
import model.Animal;
import model.AnimalCondition;
import model.AnimalType;
import model.Equipment;
import model.IncidentStatus;
import model.Location;
import model.LocationRisk;
import model.Reporter;
import model.RescueIncident;
import service.RescueCoordinator;

import java.util.List;

/**
 * The text menu the user works with (the "user interface" layer).
 *
 * SEPARATION OF CONCERNS: this class only asks questions and prints results.
 * It never does the real work itself; it passes everything to the
 * RescueCoordinator. All typing checks are done by InputValidator.
 */
public class ConsoleMenu {

    private final RescueCoordinator coordinator;

    // The coordinator is passed in (not created here), so the menu and Main
    // share the same coordinator object.
    public ConsoleMenu(RescueCoordinator coordinator) {
        this.coordinator = coordinator;
    }

    /** Shows the menu again and again until the user chooses 0 (Exit). */
    public void run() {
        while (true) {
            System.out.println();
            System.out.println("===== Urban Wildlife Rescue =====");
            System.out.println("1. Report incident");
            System.out.println("2. View incidents");
            System.out.println("3. Update incident status");
            System.out.println("0. Exit");
            int choice = InputValidator.readInt("Choose: ", 0, 3);
            if (choice == 0) {
                System.out.println("Goodbye.");
                return;
            }

            // One try/catch for every option: any error is shown as a message
            // and the menu appears again, so the program never crashes.
            try {
                switch (choice) {
                    case 1:
                        reportIncident();
                        break;
                    case 2:
                        viewIncidents();
                        break;
                    case 3:
                        updateStatus();
                        break;
                }
            } catch (WildlifeRescueException | IllegalArgumentException | IllegalStateException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    // ================================================================ incidents

    /** Use case: Report Incident. */
    private void reportIncident() throws WildlifeRescueException {
        System.out.println("--- Report incident ---");
        AnimalType type = InputValidator.readAnimalType("Animal type (bird/reptile/mammal): ");
        String species = InputValidator.readNonEmpty("Species: ");
        AnimalCondition condition = InputValidator.readCondition("Condition (injured/trapped/displaced/abandoned): ");
        boolean trait = InputValidator.readYesNo(Animal.specialTraitQuestion(type) + " (y/n): ");
        String address = InputValidator.readLocation("Location: ");
        LocationRisk risk = InputValidator.readLocationRisk("Location risk (low/medium/high): ");
        int count = InputValidator.readInt("Number of animals: ", 1, 100);
        boolean danger = InputValidator.readYesNo("Immediate danger? (y/n): ");
        List<Equipment> equipment = InputValidator.readEquipmentList("Special equipment needed (comma separated, or none): ");
        String name = InputValidator.readNonEmpty("Your name: ");
        String phone = InputValidator.readPhone("Your phone: ");
        String email = InputValidator.readOptional("Your email (optional): ");

        // Animal.create is the FACTORY METHOD: it returns a Bird, Reptile or Mammal.
        Animal animal = Animal.create(type, species, condition, trait);
        RescueIncident incident = new RescueIncident(animal, new Location(address, risk), count, danger,
                equipment, new Reporter(name, phone, email));

        coordinator.reportIncident(incident);
        coordinator.saveData();
        System.out.println("Incident " + incident.getId() + " saved with priority " + incident.getPriorityLevel()
                + " (score " + incident.getPriorityScore() + ").");
    }

    /** Use case: View Incident. Lists all incidents, then shows one in detail. */
    private void viewIncidents() {
        List<RescueIncident> incidents = coordinator.getAllIncidents();
        if (incidents.isEmpty()) {
            System.out.println("No incidents found.");
            return;
        }
        System.out.println("--- Incidents (most urgent first) ---");
        for (RescueIncident incident : incidents) {
            System.out.println(incident);
        }
        String id = InputValidator.readOptional("Enter an incident ID for details (or press Enter to go back): ");
        if (id.isEmpty()) {
            return;
        }
        RescueIncident incident = coordinator.getIncident(id);   // throws "Incident not found"
        System.out.println(incident);
        System.out.println("  Reporter: " + incident.getReporter());
        System.out.println("  Equipment needed: " + incident.getRequiredEquipment());
    }

    /** Use case: Update Incident Status. */
    private void updateStatus() throws WildlifeRescueException {
        String id = InputValidator.readNonEmpty("Incident ID: ");
        RescueIncident incident = coordinator.getIncident(id);
        System.out.println("Current status: " + incident.getStatus());
        System.out.println("1. IN_PROGRESS   2. COMPLETED");
        int choice = InputValidator.readInt("New status: ", 1, 2);
        IncidentStatus newStatus = (choice == 1) ? IncidentStatus.IN_PROGRESS : IncidentStatus.COMPLETED;

        coordinator.updateStatus(incident.getId(), newStatus);
        coordinator.saveData();
        System.out.println(incident.getId() + " is now " + newStatus + ".");
    }
}
