/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package service;

import exception.DuplicateIncidentException;
import exception.InvalidPriorityException;
import exception.InvalidTeamException;
import exception.MissingEquipmentException;
import exception.TeamUnavailableException;
import exception.WildlifeRescueException;
import model.IncidentStatus;
import model.RescueIncident;
import model.RescueTeam;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.logging.Logger;

/**
 * The main CONTROLLER of the system: the menu talks only to this class, and this
 * class passes each job to the right helper object.
 *
 * OOP concepts used here:
 *  - COMPOSITION / AGGREGATION: the coordinator HAS an IncidentManager, a
 *    PriorityCalculator and a TeamMatcher (fields), and a list of teams.
 *  - SINGLE RESPONSIBILITY: each helper does one job (store, score, match);
 *    the coordinator only joins them together in the right order.
 *  - ENCAPSULATION: all fields are private; other classes use the public methods.
 *
 * Each public method matches one use case in the use case diagram.
 */
public class RescueCoordinator {

    // "final" = the field always points to the same helper object after the constructor.
    private final IncidentManager incidentManager = new IncidentManager();
    private final PriorityCalculator priorityCalculator = new PriorityCalculator();
    private final TeamMatcher teamMatcher = new TeamMatcher();
    private final FileManager fileManager = new FileManager("teams.csv", "incidents.csv");
    private final List<RescueTeam> teams = new ArrayList<>();

    // LOGGING: one shared Logger for the class (static). It records what the system
    // did, so actions and problems can be checked later. Main sends it to a log file.
    private static final Logger LOG = Logger.getLogger(RescueCoordinator.class.getName());

    // number of worker threads used for concurrent processing
    private static final int THREADS = 4;

    // ---------------------------------------------------------------- Load data

    /**
     * Loads the saved teams and incidents when the program starts.
     * Teams first, because each assigned incident is linked to its team.
     * Every loaded incident gets its priority assessed again, so the queue is in order.
     */
    public void loadData() throws WildlifeRescueException {
        teams.addAll(fileManager.loadTeams());
        assessConcurrently(fileManager.loadIncidents(teams));
    }

    // ---------------------------------------------------------------- Concurrency

    /**
     * CONCURRENCY (brief: "simultaneous incident reports"): assesses many incidents
     * at the same time using a small pool of worker threads instead of one by one.
     *
     * - ExecutorService = a ready-made pool of threads; we give it tasks and it runs them.
     * - Each task is a LAMBDA that calls reportIncident() for one incident.
     * - It is safe because PriorityCalculator keeps no data (stateless), and
     *   IncidentManager uses thread-safe collections (ConcurrentHashMap,
     *   PriorityBlockingQueue), so two threads cannot corrupt the store.
     * - future.get() waits for each task to finish and passes on any error it threw.
     */
    public void assessConcurrently(List<RescueIncident> incidents) throws WildlifeRescueException {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        try {
            List<Future<?>> results = new ArrayList<>();
            for (RescueIncident incident : incidents) {
                results.add(pool.submit(() -> {
                    reportIncident(incident);
                    return null;            // returning a value lets the task throw checked exceptions
                }));
            }
            for (Future<?> result : results) {
                waitFor(result);
            }
        } finally {
            pool.shutdown();                // always stop the threads, even after an error
        }
    }

    /**
     * CONCURRENCY: searches suitable teams for every pending incident at the same
     * time (one task per incident). The answers go into a ConcurrentHashMap,
     * which many threads can write to safely at once.
     * Returns: incident ID -> its suitable teams, best match first.
     */
    public Map<String, List<RescueTeam>> findTeamsForAllPending() throws WildlifeRescueException {
        Map<String, List<RescueTeam>> answers = new ConcurrentHashMap<>();
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        try {
            List<Future<?>> results = new ArrayList<>();
            for (RescueIncident incident : incidentManager.getByStatus(IncidentStatus.PENDING_ASSIGNMENT)) {
                results.add(pool.submit(() ->
                        answers.put(incident.getId(), teamMatcher.findSuitableTeams(incident, teams))));
            }
            for (Future<?> result : results) {
                waitFor(result);
            }
        } finally {
            pool.shutdown();
        }
        return answers;
    }

    /** Waits for one task and turns its error back into our own exception type. */
    private void waitFor(Future<?> result) throws WildlifeRescueException {
        try {
            result.get();
        } catch (ExecutionException e) {
            // The task's own exception is wrapped inside; show the real message.
            System.out.println("Warning - " + e.getCause().getMessage());
            LOG.warning("Task failed: " + e.getCause().getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // keep the "interrupted" signal for the caller
            throw new WildlifeRescueException("Processing was interrupted", e);
        }
    }

    // ---------------------------------------------------------------- Report Incident

    /**
     * Use case: Report Incident.
     * The priority is assessed FIRST so the queue can sort the incident into place,
     * then it is stored. A duplicate ID is rejected with DuplicateIncidentException.
     */
    public void reportIncident(RescueIncident incident)
            throws DuplicateIncidentException, InvalidPriorityException {
        priorityCalculator.assess(incident);
        incidentManager.addIncident(incident);
        LOG.info("Incident reported: " + incident.getId() + " priority " + incident.getPriorityLevel());
    }

    /** Saves all teams and incidents to the CSV files. Called after every change. */
    public void saveData() throws WildlifeRescueException {
        fileManager.saveTeams(teams);
        fileManager.saveIncidents(incidentManager.getAll());
    }

    // ---------------------------------------------------------------- Register Rescue Team

    /** Use case: Register Rescue Team. Two teams cannot share the same ID. */
    public void registerTeam(RescueTeam team) throws InvalidTeamException {
        if (findTeam(team.getId()) != null) {
            throw new InvalidTeamException("Team ID " + team.getId() + " already exists");
        }
        teams.add(team);
        LOG.info("Team registered: " + team.getId());
    }

    // ---------------------------------------------------------------- Assign Rescue Team

    /**
     * Use case: Search Available Teams (included in Assign Rescue Team).
     * Returns the suitable teams, best match first. An empty list means
     * "no suitable team", so the incident stays PENDING_ASSIGNMENT.
     */
    public List<RescueTeam> findTeams(String incidentId) {
        RescueIncident incident = getIncident(incidentId);
        return teamMatcher.findSuitableTeams(incident, teams);
    }

    /** The reason a team cannot take an incident, e.g. "missing equipment [net]". */
    public String whyUnsuitable(String teamId, String incidentId) {
        return teamMatcher.whyUnsuitable(getTeam(teamId), getIncident(incidentId));
    }

    /**
     * Use case: Assign Rescue Team.
     * Order matters: team.addIncident() runs first because it checks availability
     * and equipment and throws if something is wrong. Only if it succeeds do we
     * link the incident to the team and mark it ASSIGNED.
     */
    public void assignTeam(String incidentId, String teamId)
            throws TeamUnavailableException, MissingEquipmentException {
        RescueIncident incident = getIncident(incidentId);
        RescueTeam team = getTeam(teamId);
        // Bug fix: assigning the same incident twice added it to a team's workload twice.
        if (incident.getStatus() != IncidentStatus.PENDING_ASSIGNMENT) {
            throw new IllegalStateException("Incident " + incident.getId() + " is already " + incident.getStatus());
        }

        team.addIncident(incident);                      // may throw: nothing is changed then
        incident.assignTeam(team);
        incident.updateStatus(IncidentStatus.ASSIGNED);
        incidentManager.removeFromQueue(incident);       // no longer waiting for a team
        LOG.info("Team " + team.getId() + " assigned to " + incident.getId());
    }

    // ---------------------------------------------------------------- Update Incident Status

    /**
     * Use case: Update Incident Status.
     * When a rescue is COMPLETED it is removed from the team's workload,
     * which frees the team to take a new incident.
     */
    public void updateStatus(String incidentId, IncidentStatus newStatus) {
        RescueIncident incident = getIncident(incidentId);
        // Bug fix: a rescue could be started or completed before any team was assigned.
        if (incident.getStatus() == IncidentStatus.PENDING_ASSIGNMENT) {
            throw new IllegalStateException("Incident " + incident.getId() + " has no team yet - assign a team first");
        }
        incident.updateStatus(newStatus);               // throws if already COMPLETED

        if (newStatus == IncidentStatus.COMPLETED && incident.getAssignedTeam() != null) {
            incident.getAssignedTeam().completeIncident(incident);
        }
        LOG.info("Status of " + incident.getId() + " changed to " + newStatus);
    }

    // ---------------------------------------------------------------- Generate Rescue Report

    /**
     * Use case: Generate Rescue Report.
     * Groups the incidents into Completed and Pending, shows the report on screen
     * and saves it to a dated text file. If the file cannot be written, the
     * report is still shown on screen (alternative path 3a).
     */
    public void generateReport() {
        List<RescueIncident> completed = incidentManager.getByStatus(IncidentStatus.COMPLETED);
        List<RescueIncident> pending = incidentManager.getByStatus(IncidentStatus.PENDING_ASSIGNMENT);

        List<String> lines = new ArrayList<>();
        lines.add("===== Rescue Report " + LocalDate.now() + " =====");
        lines.add("Completed rescues: " + completed.size());
        for (RescueIncident incident : completed) {
            lines.add("  " + incident);
        }
        lines.add("Pending rescues: " + pending.size());
        for (RescueIncident incident : pending) {
            lines.add("  " + incident);
        }

        for (String line : lines) {
            System.out.println(line);
        }
        try {
            String fileName = fileManager.writeReport(lines);
            System.out.println("Report saved to " + fileName);
        } catch (WildlifeRescueException e) {
            System.out.println("Error: " + e.getMessage() + " - report shown on screen only");
        }
    }

    // ---------------------------------------------------------------- View Incident / helpers

    /** Use case: View Incident. All incidents, most urgent first. */
    public List<RescueIncident> getAllIncidents() {
        return incidentManager.getAll();
    }

    /** True if a team with this ID is already registered. */
    public boolean teamExists(String teamId) {
        return findTeam(teamId) != null;
    }

    /** Returns a copy of the team list, so other classes cannot add or remove teams directly. */
    public List<RescueTeam> getTeams() {
        return new ArrayList<>(teams);
    }

    /** Finds an incident by ID or throws an error with a clear message. */
    public RescueIncident getIncident(String incidentId) {
        RescueIncident incident = incidentManager.findById(incidentId);
        if (incident == null) {
            throw new IllegalArgumentException("Incident not found: " + incidentId);
        }
        return incident;
    }

    /** Finds a team by ID or throws an error with a clear message. */
    public RescueTeam getTeam(String teamId) {
        RescueTeam team = findTeam(teamId);
        if (team == null) {
            throw new IllegalArgumentException("Team not found: " + teamId);
        }
        return team;
    }

    // private helper: returns null when there is no team with that ID
    private RescueTeam findTeam(String teamId) {
        for (RescueTeam team : teams) {
            if (team.getId().equalsIgnoreCase(teamId.trim())) {
                return team;
            }
        }
        return null;
    }
}
