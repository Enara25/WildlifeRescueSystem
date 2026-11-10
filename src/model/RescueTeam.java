/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package model;

import exception.InvalidTeamException;
import exception.MissingEquipmentException;
import exception.TeamUnavailableException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A rescue team and what it can handle (the "Rescue Team Profiles" feature).
 *
 * OOP concepts shown here:
 *  - ENCAPSULATION: all fields are private; lists are copied in the constructor and
 *    returned as read-only views, so nothing outside can change a team by accident.
 *  - AGGREGATION: a team owns Equipment objects, but equipment exists on its own too
 *    (hollow diamond in the class diagram).
 *  - INTERFACE: implements Identifiable, like RescueIncident.
 *  - CONCURRENCY: methods that read or change the workload are "synchronized", because
 *    several threads may search or assign teams at the same time (see addIncident).
 *
 * A team can work on several incidents at once, up to maxIncidents.
 * Status rules:
 *   AVAILABLE   - can take another incident
 *   ASSIGNED    - working at full capacity (workload == maxIncidents)
 *   UNAVAILABLE - off duty; set manually, never changed automatically
 */
public class RescueTeam implements Identifiable {

    private final String teamId;
    private final List<String> members;
    private final Set<AnimalType> animalTypes;      // Set = no duplicates allowed
    private final Set<String> skills;
    private final List<Equipment> equipment;
    private final int maxIncidents;                 // "maximum simultaneous incidents" in the brief
    private final List<RescueIncident> activeIncidents = new ArrayList<>(); // current workload
    private TeamStatus status;

    // Validates the team's details and throws our custom InvalidTeamException if
    // anything is missing (the brief's "invalid team information" error case).
    public RescueTeam(String teamId, List<String> members, Set<AnimalType> animalTypes, Set<String> skills,
                      List<Equipment> equipment, int maxIncidents, TeamStatus status)
            throws InvalidTeamException {
        if (teamId == null || teamId.isBlank()) {
            throw new InvalidTeamException("Team ID must not be empty");
        }
        if (members == null || members.isEmpty()) {
            throw new InvalidTeamException("Team " + teamId + " must have at least one member");
        }
        if (animalTypes == null || animalTypes.isEmpty()) {
            throw new InvalidTeamException("Team " + teamId + " must handle at least one animal type");
        }
        if (maxIncidents < 1) {
            throw new InvalidTeamException("Team " + teamId + " must allow at least one incident");
        }
        this.teamId = teamId.trim();
        // DEFENSIVE COPIES: store our own copies of the lists/sets passed in.
        this.members = new ArrayList<>(members);
        this.animalTypes = EnumSet.copyOf(animalTypes); // EnumSet = fast Set designed for enums
        // Skills are stored in lower case so "Bird Handling" matches "bird handling".
        this.skills = new HashSet<>();
        if (skills != null) {
            for (String skill : skills) {
                this.skills.add(skill.trim().toLowerCase());
            }
        }
        this.equipment = (equipment == null) ? new ArrayList<>() : new ArrayList<>(equipment);
        this.maxIncidents = maxIncidents;
        // If no status is given, a new team starts as AVAILABLE.
        this.status = (status == null) ? TeamStatus.AVAILABLE : status;
    }

    // Required by the Identifiable interface.
    @Override
    public String getId() {
        return teamId;
    }

    // ---- Getters return read-only views (ENCAPSULATION) ----

    public List<String> getMembers() {
        return Collections.unmodifiableList(members);
    }

    public Set<AnimalType> getAnimalTypes() {
        return Collections.unmodifiableSet(animalTypes);
    }

    public Set<String> getSkills() {
        return Collections.unmodifiableSet(skills);
    }

    public List<Equipment> getEquipment() {
        return Collections.unmodifiableList(equipment);
    }

    public int getMaxIncidents() {
        return maxIncidents;
    }

    // ---- Matching checks, used by TeamMatcher ("Rescue Team Matching" feature) ----

    /** Animal type compatibility: can this team handle a bird / reptile / mammal? */
    public boolean canHandle(AnimalType type) {
        return animalTypes.contains(type);
    }

    /** Required rescue skill: does the team have it? (case-insensitive) */
    public boolean hasSkill(String skill) {
        return skill != null && skills.contains(skill.trim().toLowerCase());
    }

    /**
     * Required equipment: true if the team owns every item in the list.
     * containsAll() works because Equipment overrides equals() (compares by name).
     */
    public boolean hasEquipment(List<Equipment> required) {
        return required == null || equipment.containsAll(required);
    }

    // ---- Status and workload (synchronized = thread-safe) ----

    public synchronized TeamStatus getStatus() {
        return status;
    }

    /** Lets the coordinator mark a team on or off duty. */
    public synchronized void setStatus(TeamStatus newStatus) {
        if (newStatus == null) {
            throw new IllegalArgumentException("Status must not be null");
        }
        this.status = newStatus;
        // When a team comes back on duty, work out whether it is
        // AVAILABLE or ASSIGNED from its current workload.
        if (newStatus != TeamStatus.UNAVAILABLE) {
            refreshStatus();
        }
    }

    /** Team availability + current workload: on duty AND has spare capacity. */
    public synchronized boolean isAvailable() {
        return status != TeamStatus.UNAVAILABLE && activeIncidents.size() < maxIncidents;
    }

    /** Current workload = number of incidents the team is working on now. */
    public synchronized int getWorkload() {
        return activeIncidents.size();
    }

    // Returns a COPY, so a caller looping over it cannot clash with
    // another thread that is adding or removing incidents.
    public synchronized List<RescueIncident> getActiveIncidents() {
        return new ArrayList<>(activeIncidents);
    }

    /** Lists the required items this team does not own (empty if it has everything). */
    public List<Equipment> getMissingEquipment(List<Equipment> required) {
        List<Equipment> missing = new ArrayList<>();
        if (required != null) {
            for (Equipment item : required) {
                if (!equipment.contains(item)) {
                    missing.add(item);
                }
            }
        }
        return missing;
    }

    /**
     * Adds an incident to this team's workload.
     *
     * Two error cases from the brief are handled here with custom exceptions:
     *   - assigning an unavailable team       -> TeamUnavailableException
     *   - assigning a team without equipment  -> MissingEquipmentException
     *
     * Why synchronized? (CONCURRENCY - a likely viva question)
     * The check ("is there space?") and the action ("add the incident") must
     * happen together. Without synchronized, two threads could both see one free
     * slot at the same moment and both add an incident, overloading the team.
     * synchronized lets only one thread inside this method at a time.
     */
    public synchronized void addIncident(RescueIncident incident)
            throws TeamUnavailableException, MissingEquipmentException {
        if (incident == null) {
            throw new IllegalArgumentException("Incident must not be null");
        }
        if (!isAvailable()) {
            throw new TeamUnavailableException(teamId);
        }
        List<Equipment> missing = getMissingEquipment(incident.getRequiredEquipment());
        if (!missing.isEmpty()) {
            // The message lists exactly which items are missing, e.g. [climbing gear].
            throw new MissingEquipmentException(teamId, missing);
        }
        activeIncidents.add(incident);
        refreshStatus(); // may change the status to ASSIGNED if the team is now full
    }

    /** Removes a finished incident, freeing capacity for new ones. */
    public synchronized void completeIncident(RescueIncident incident) {
        activeIncidents.remove(incident); // works because RescueIncident overrides equals()
        refreshStatus();                  // may change the status back to AVAILABLE
    }

    /**
     * Keeps the status in line with the workload: AVAILABLE while there is
     * spare capacity, ASSIGNED when full. Never overrides UNAVAILABLE.
     * private = only used inside this class (helper method).
     */
    private void refreshStatus() {
        if (status == TeamStatus.UNAVAILABLE) {
            return;
        }
        status = (activeIncidents.size() >= maxIncidents) ? TeamStatus.ASSIGNED : TeamStatus.AVAILABLE;
    }

    // One-line summary used when listing teams on screen.
    @Override
    public synchronized String toString() {
        return teamId + " | handles " + animalTypes
                + " | skills " + skills
                + " | equipment " + equipment
                + " | workload " + activeIncidents.size() + "/" + maxIncidents
                + " | " + status;
    }
}
