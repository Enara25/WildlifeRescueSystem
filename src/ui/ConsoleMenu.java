/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package ui;

import exception.InvalidAnimalTypeException;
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
import model.RescueTeam;
import model.TeamStatus;
import service.RescueCoordinator;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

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
            System.out.println("4. Register rescue team");
            System.out.println("5. View teams");
            System.out.println("6. Assign rescue team");
            System.out.println("7. Generate rescue report");
            System.out.println("8. Find teams for all pending incidents");
            System.out.println("0. Exit");
            int choice = InputValidator.readInt("Choose: ", 0, 8);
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
                    case 4:
                        registerTeam();
                        break;
                    case 5:
                        viewTeams();
                        break;
                    case 6:
                        assignTeam();
                        break;
                    case 7:
                        coordinator.generateReport();
                        break;
                    case 8:
                        findTeamsForAllPending();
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
        if (incident.getStatus() == IncidentStatus.PENDING_ASSIGNMENT
                || incident.getStatus() == IncidentStatus.COMPLETED) {
            System.out.println("Only ASSIGNED or IN_PROGRESS incidents can be updated.");
            return;
        }
        System.out.println("1. IN_PROGRESS   2. COMPLETED");
        int choice = InputValidator.readInt("New status: ", 1, 2);
        IncidentStatus newStatus = (choice == 1) ? IncidentStatus.IN_PROGRESS : IncidentStatus.COMPLETED;

        coordinator.updateStatus(incident.getId(), newStatus);
        coordinator.saveData();
        System.out.println(incident.getId() + " is now " + newStatus + ".");
    }

    // ================================================================ teams

    /** Use case: Register Rescue Team. */
    private void registerTeam() throws WildlifeRescueException {
        System.out.println("--- Register rescue team ---");
        String id = InputValidator.readNonEmpty("Team ID: ");
        // Bug fix: check the ID first, so the user is not asked every question for nothing.
        if (coordinator.teamExists(id)) {
            System.out.println("Team ID " + id + " already exists.");
            return;
        }
        List<String> members = splitList(InputValidator.readNonEmpty("Members (comma separated): "));
        Set<AnimalType> animalTypes = readAnimalTypes();
        Set<String> skills = new LinkedHashSet<>(splitList(
                InputValidator.readOptional("Skills (comma separated): ")));
        List<Equipment> equipment = InputValidator.readEquipmentList("Equipment (comma separated, or none): ");
        int max = InputValidator.readInt("Maximum incidents at once: ", 1, 20);

        RescueTeam team = new RescueTeam(id, members, animalTypes, skills, equipment, max, TeamStatus.AVAILABLE);
        coordinator.registerTeam(team);              // throws if the ID already exists
        coordinator.saveData();
        System.out.println("Team " + team.getId() + " registered.");
    }

    private void viewTeams() {
        List<RescueTeam> teams = coordinator.getTeams();
        if (teams.isEmpty()) {
            System.out.println("No teams registered.");
            return;
        }
        for (RescueTeam team : teams) {
            System.out.println(team);
        }
    }

    /**
     * Use case: Assign Rescue Team (includes Search Available Teams).
     * If no team is suitable, the incident simply stays PENDING_ASSIGNMENT.
     */
    private void assignTeam() throws WildlifeRescueException {
        List<RescueIncident> pending = new ArrayList<>();
        for (RescueIncident incident : coordinator.getAllIncidents()) {
            if (incident.getStatus() == IncidentStatus.PENDING_ASSIGNMENT) {
                pending.add(incident);
            }
        }
        if (pending.isEmpty()) {
            System.out.println("No incidents are waiting for a team.");
            return;
        }
        System.out.println("--- Pending incidents (most urgent first) ---");
        for (RescueIncident incident : pending) {
            System.out.println(incident);
        }
        String id = InputValidator.readNonEmpty("Incident ID: ");
        if (coordinator.getIncident(id).getStatus() != IncidentStatus.PENDING_ASSIGNMENT) {
            System.out.println("That incident is not waiting for a team.");
            return;
        }
        List<RescueTeam> suitable = coordinator.findTeams(id);
        if (suitable.isEmpty()) {
            System.out.println("No suitable team available. The incident stays PENDING_ASSIGNMENT.");
            // Show why each team was rejected, so the coordinator knows what is missing.
            for (RescueTeam team : coordinator.getTeams()) {
                System.out.println("  " + team.getId() + ": " + coordinator.whyUnsuitable(team.getId(), id));
            }
            return;
        }

        System.out.println("--- Suitable teams (best match first) ---");
        for (int i = 0; i < suitable.size(); i++) {
            System.out.println((i + 1) + ". " + suitable.get(i));
        }
        int choice = InputValidator.readInt("Choose a team: ", 1, suitable.size());
        RescueTeam team = suitable.get(choice - 1);  // the list starts at 0, the menu at 1

        coordinator.assignTeam(id, team.getId());    // throws if unavailable / missing equipment
        coordinator.saveData();
        System.out.println("Team " + team.getId() + " assigned to " + coordinator.getIncident(id).getId() + ".");
    }

    /** Shows the suitable teams for every pending incident (searched concurrently). */
    private void findTeamsForAllPending() throws WildlifeRescueException {
        Map<String, List<RescueTeam>> answers = coordinator.findTeamsForAllPending();
        if (answers.isEmpty()) {
            System.out.println("No incidents are waiting for a team.");
            return;
        }
        // TreeMap sorts by incident ID, so the list prints in order (INC-0001, INC-0002 ...)
        for (Map.Entry<String, List<RescueTeam>> entry : new TreeMap<>(answers).entrySet()) {
            List<String> teamIds = new ArrayList<>();
            for (RescueTeam team : entry.getValue()) {
                teamIds.add(team.getId());
            }
            System.out.println(entry.getKey() + " -> " + (teamIds.isEmpty() ? "no suitable team" : teamIds));
        }
    }

    // ================================================================ helpers

    /** Keeps asking until every animal type typed is valid, e.g. "bird, mammal". */
    private Set<AnimalType> readAnimalTypes() {
        while (true) {
            String text = InputValidator.readNonEmpty("Animal types (comma separated, e.g. bird, mammal): ");
            try {
                Set<AnimalType> types = new LinkedHashSet<>();
                for (String part : splitList(text)) {
                    types.add(InputValidator.parseAnimalType(part));
                }
                return types;
            } catch (InvalidAnimalTypeException e) {
                System.out.println("  Invalid input: " + e.getMessage());
            }
        }
    }

    /** "Kasun, Dilini" -> [Kasun, Dilini] */
    private List<String> splitList(String text) {
        List<String> items = new ArrayList<>();
        for (String part : text.split(",")) {
            if (!part.isBlank()) {
                items.add(part.trim());
            }
        }
        return items;
    }
}
