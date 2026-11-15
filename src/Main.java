/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
import exception.WildlifeRescueException;
import service.RescueCoordinator;
import ui.ConsoleMenu;

import java.io.IOException;
import java.util.logging.FileHandler;
import java.util.logging.Handler;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * Entry point of the application: Java starts running the program from main().
 *
 * Main only connects the parts together:
 *   1. create the RescueCoordinator (which creates its own helper objects),
 *   2. load the saved teams and incidents from the CSV files,
 *   3. start the console menu.
 * It also turns on logging to a file.
 * Every change made in the menu is saved straight away by the coordinator.
 */
public class Main {

    // public = Java can call it from outside; static = runs without creating a Main object;
    // void = returns nothing; String[] args = command-line arguments (not used).
    public static void main(String[] args) {
        System.out.println("Urban Wildlife Rescue Coordination System - starting...");
        setupLogging();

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

    /**
     * LOGGING: sends all log messages to the file rescue_system.log (added to the
     * end of the file each run) instead of the screen, so the menu stays clean.
     * If the log file cannot be opened, the program still runs without it.
     */
    private static void setupLogging() {
        Logger root = Logger.getLogger("");                 // the parent of every logger
        for (Handler handler : root.getHandlers()) {
            root.removeHandler(handler);                   // stop logs printing on screen
        }
        try {
            FileHandler file = new FileHandler("rescue_system.log", true);  // true = append
            file.setFormatter(new SimpleFormatter());      // readable text, one entry per action
            root.addHandler(file);
        } catch (IOException e) {
            System.out.println("Warning - logging is off: " + e.getMessage());
        }
    }
}
