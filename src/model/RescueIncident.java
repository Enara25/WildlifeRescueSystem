/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package model;

import exception.InvalidPriorityException;
import exception.MissingLocationException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One reported rescue incident: the central class of the system.
 *
 * OOP concepts shown here:
 *  - ENCAPSULATION: every field is private. Data can only change through methods
 *    that check it first (setPriority, assignTeam, updateStatus).
 *  - COMPOSITION: an incident is made up of an Animal, a Location and a Reporter.
 *  - INTERFACES: it implements Identifiable (has an ID) and Comparable (can be
 *    sorted), so Collections.sort() and a PriorityQueue know how to order incidents.
 *  - STATIC vs INSTANCE: nextId is static (ONE copy shared by all incidents);
 *    incidentId is an instance field (each incident has its OWN copy).
 *
 * Every new incident gets a unique ID (INC-0001, INC-0002, ...) and starts as
 * PENDING_ASSIGNMENT until a team is assigned.
 */
public class RescueIncident implements Identifiable, Comparable<RescueIncident> {

    // static final = a constant shared by all objects. Used only for printing dates.
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** Shared by all incidents; used to generate the next unique ID. */
    private static int nextId = 1;

    // final fields: these describe the report and never change after creation.
    private final String incidentId;
    private final Animal animal;
    private final Location location;
    private final int animalCount;
    private final boolean immediateDanger;
    private final List<Equipment> requiredEquipment;
    private final Reporter reporter;
    private final LocalDateTime reportedAt;

    // Non-final fields: these change as the incident is assessed and handled.
    private int priorityScore;
    private PriorityLevel priorityLevel;    // null until the priority is calculated
    private IncidentStatus status;
    private RescueTeam assignedTeam;        // null until a team is assigned

    // CONSTRUCTOR OVERLOADING: two constructors with different parameters.
    // This one is for a NEW report: it creates the next ID and passes it to the
    // other constructor with this(...), so the checking code is written only once.
    public RescueIncident(Animal animal, Location location, int animalCount, boolean immediateDanger,
                          List<Equipment> requiredEquipment, Reporter reporter) throws MissingLocationException {
        this(generateId(), animal, location, animalCount, immediateDanger, requiredEquipment, reporter);
    }

    // This one is used when LOADING an incident from the CSV file: it keeps the
    // saved ID, so the same incident has the same ID every time the program runs.
    // The constructor validates every input, so an invalid incident can never exist.
    // A missing location throws our CHECKED custom exception (the user must fix it);
    // other nulls are programming mistakes, so they throw unchecked exceptions.
    public RescueIncident(String incidentId, Animal animal, Location location, int animalCount,
                          boolean immediateDanger, List<Equipment> requiredEquipment, Reporter reporter)
            throws MissingLocationException {
        if (incidentId == null || !incidentId.trim().toUpperCase().matches("INC-\\d+")) {
            throw new IllegalArgumentException("Invalid incident ID: " + incidentId);
        }
        if (animal == null) {
            throw new IllegalArgumentException("Animal must not be null");
        }
        if (location == null) {
            throw new MissingLocationException();
        }
        if (animalCount < 1) {
            throw new IllegalArgumentException("Number of animals must be at least 1");
        }
        if (reporter == null) {
            throw new IllegalArgumentException("Reporter must not be null");
        }
        this.incidentId = incidentId.trim().toUpperCase();
        reserveId(this.incidentId);         // a loaded ID is never given out again
        this.animal = animal;
        this.location = location;
        this.animalCount = animalCount;
        this.immediateDanger = immediateDanger;
        // DEFENSIVE COPY: we copy the list instead of keeping the caller's list.
        // If the caller later changes their list, our incident is not affected.
        this.requiredEquipment = (requiredEquipment == null) ? new ArrayList<>() : new ArrayList<>(requiredEquipment);
        this.reporter = reporter;
        this.reportedAt = LocalDateTime.now(); // time of the report, used for tie-breaks
        this.status = IncidentStatus.PENDING_ASSIGNMENT;
    }

    /**
     * Creates the next ID, e.g. "INC-0007". %04d pads the number to 4 digits.
     * synchronized (CONCURRENCY): only one thread can run this at a time, so two
     * reports processed in parallel can never get the same ID. Without it, two
     * threads could both read nextId = 7 before either adds 1.
     */
    private static synchronized String generateId() {
        return String.format("INC-%04d", nextId++);
    }

    /**
     * Moves the counter past an ID loaded from the file. Example: after loading
     * INC-0004, the next new report gets INC-0005, not a duplicate INC-0001.
     */
    private static synchronized void reserveId(String id) {
        int number = Integer.parseInt(id.substring(4)); // the digits after "INC-"
        if (number >= nextId) {
            nextId = number + 1;
        }
    }

    // Required by the Identifiable interface.
    @Override
    public String getId() {
        return incidentId;
    }

    public Animal getAnimal() {
        return animal;
    }

    public Location getLocation() {
        return location;
    }

    public int getAnimalCount() {
        return animalCount;
    }

    public boolean isImmediateDanger() {
        return immediateDanger;
    }

    /**
     * Returns a read-only view so callers cannot change the list (ENCAPSULATION).
     * Calling add() or remove() on the returned list throws an exception.
     */
    public List<Equipment> getRequiredEquipment() {
        return Collections.unmodifiableList(requiredEquipment);
    }

    public Reporter getReporter() {
        return reporter;
    }

    public LocalDateTime getReportedAt() {
        return reportedAt;
    }

    public int getPriorityScore() {
        return priorityScore;
    }

    public PriorityLevel getPriorityLevel() {
        return priorityLevel;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    /** The team handling this incident, or null if none is assigned yet. */
    public RescueTeam getAssignedTeam() {
        return assignedTeam;
    }

    /**
     * Records which team is handling this incident (the "assigned to"
     * ASSOCIATION between RescueIncident and RescueTeam in the class diagram).
     * The coordinator calls team.addIncident(...) first, because that method
     * checks availability and equipment, then this, then updateStatus(ASSIGNED).
     */
    public void assignTeam(RescueTeam team) {
        if (team == null) {
            throw new IllegalArgumentException("Team must not be null");
        }
        // A finished rescue cannot be given to another team.
        if (status == IncidentStatus.COMPLETED) {
            throw new IllegalStateException("Incident " + incidentId + " is already completed");
        }
        this.assignedTeam = team;
    }

    /**
     * Stores the score and level worked out by the PriorityCalculator.
     * This is a validated SETTER: invalid priority data is rejected with our
     * custom InvalidPriorityException (one of the error cases in the brief).
     */
    public void setPriority(int score, PriorityLevel level) throws InvalidPriorityException {
        if (score < 0) {
            throw new InvalidPriorityException("Priority score cannot be negative (was " + score + ")");
        }
        if (level == null) {
            throw new InvalidPriorityException("Priority level is missing for incident " + incidentId);
        }
        this.priorityScore = score;
        this.priorityLevel = level;
    }

    /** Moves the incident to a new stage; a completed incident cannot change again. */
    public void updateStatus(IncidentStatus newStatus) {
        if (newStatus == null) {
            throw new IllegalArgumentException("Status must not be null");
        }
        if (status == IncidentStatus.COMPLETED) {
            throw new IllegalStateException("Incident " + incidentId + " is already completed");
        }
        this.status = newStatus;
    }

    /**
     * From the Comparable interface: decides the sort order of incidents.
     * Returns a negative number if THIS incident should come first.
     * Higher score first (note other before this, which reverses the order);
     * if scores are equal, the older report comes first (fairness).
     * This is what puts Critical incidents ahead of lower-priority ones.
     */
    @Override
    public int compareTo(RescueIncident other) {
        int byScore = Integer.compare(other.priorityScore, this.priorityScore);
        if (byScore != 0) {
            return byScore;
        }
        return this.reportedAt.compareTo(other.reportedAt);
    }

    // Two incidents are the same incident if they have the same ID.
    // Used for duplicate checks and for removing an incident from a list.
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RescueIncident)) {
            return false;
        }
        return incidentId.equals(((RescueIncident) o).incidentId);
    }

    // Must match equals(): same ID gives the same hash code.
    @Override
    public int hashCode() {
        return incidentId.hashCode();
    }

    // One-line summary used when listing incidents on screen.
    @Override
    public String toString() {
        String level = (priorityLevel == null) ? "NOT ASSESSED" : priorityLevel.toString();
        return incidentId + " | " + animal + " x" + animalCount
                + " | " + location
                + " | danger: " + (immediateDanger ? "YES" : "no")
                + " | " + level + " (" + priorityScore + ")"
                + " | " + status
                + (assignedTeam == null ? "" : " -> " + assignedTeam.getId())
                + " | reported " + reportedAt.format(TIME_FORMAT);
    }
}
