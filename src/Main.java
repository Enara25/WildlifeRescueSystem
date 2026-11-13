/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
import exception.WildlifeRescueException;
import service.RescueCoordinator;
import ui.ConsoleMenu;

/**
 * Entry point of the application: Java starts running the program from main().
 *
 * Main only connects the parts together:
 *   1. create the RescueCoordinator (which creates its own helper objects),
 *   2. load the saved teams and incidents from the CSV files,
 *   3. start the console menu.
 * Every change made in the menu is saved straight away by the coordinator.
 */
public class Main {

    // public = Java can call it from outside; static = runs without creating a Main object;
    // void = returns nothing; String[] args = command-line arguments (not used).
    public static void main(String[] args) {
        System.out.println("Urban Wildlife Rescue Coordination System - starting...");

        RescueCoordinator coordinator = new RescueCoordinator();

        // EXCEPTION HANDLING: if the files cannot be read, the program still
        // starts with no data instead of crashing.
        try {
            coordinator.loadData();
            System.out.println("Loaded " + coordinator.getTeams().size() + " teams and "
                    + coordinator.getAllIncidents().size() + " incidents.");
        } catch (WildlifeRescueException e) {
            System.out.println("Error: " + e.getMessage() + " - starting with no data.");
        }

        new ConsoleMenu(coordinator).run();
    }
}
