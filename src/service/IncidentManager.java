/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package service;

import exception.DuplicateIncidentException;
import model.IncidentStatus;
import model.RescueIncident;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.PriorityBlockingQueue;

/**
 * Stores every incident and keeps the waiting ones in priority order.
 *
 * It uses two collections, each for a different job:
 *  - incidents: a Map from ID to incident, to find any incident instantly by its ID
 *    and to spot duplicate IDs.
 *  - queue: a PriorityBlockingQueue of incidents still waiting for a team. It
 *    always keeps the most urgent one at the front, using RescueIncident.compareTo().
 *    This is how "Critical incidents receive priority over lower-priority incidents".
 *
 * Both are THREAD-SAFE versions (ConcurrentHashMap, PriorityBlockingQueue), so
 * several threads can add incidents at the same time without corrupting the data.
 *
 * AGGREGATION (class diagram): IncidentManager holds many incidents, but the
 * incidents are separate objects that exist on their own.
 */
public class IncidentManager {

    private final Map<String, RescueIncident> incidents = new ConcurrentHashMap<>();
    private final PriorityBlockingQueue<RescueIncident> queue = new PriorityBlockingQueue<>();

    /**
     * Stores a new incident. Its priority must already be assessed, because
     * the queue sorts it into place at the moment it is added.
     * Brief error case: "duplicate incident IDs" -> DuplicateIncidentException.
     */
    public void addIncident(RescueIncident incident) throws DuplicateIncidentException {
        if (incident == null) {
            throw new IllegalArgumentException("Incident must not be null");
        }
        // putIfAbsent adds the incident only if the ID is not already there, and
        // returns the existing one if it is. Doing the check and the add in ONE
        // step means two threads can never both add the same ID.
        RescueIncident existing = incidents.putIfAbsent(incident.getId(), incident);
        if (existing != null) {
            throw new DuplicateIncidentException(incident.getId());
        }
        if (incident.getStatus() == IncidentStatus.PENDING_ASSIGNMENT) {
            queue.add(incident);
        }
    }

    /** Returns the incident with this ID, or null if there is none. */
    public RescueIncident findById(String id) {
        if (id == null) {
            return null;
        }
        return incidents.get(id.trim().toUpperCase()); // "inc-0001" finds "INC-0001"
    }

    /** All incidents still waiting for a team, most urgent first. */
    public List<RescueIncident> getPending() {
        // Copy the queue into a list and sort it. (Looping over a
        // PriorityBlockingQueue directly does not give sorted order.)
        List<RescueIncident> pending = new ArrayList<>(queue);
        Collections.sort(pending);
        return pending;
    }

    /** The most urgent waiting incident, without removing it (null if none). */
    public RescueIncident peekMostUrgent() {
        return queue.peek();
    }

    /**
     * Takes an incident out of the waiting queue, e.g. once a team is assigned.
     * It stays in the incidents map, so it can still be viewed and reported on.
     */
    public void removeFromQueue(RescueIncident incident) {
        queue.remove(incident);
    }

    /** All incidents with the given status, most urgent first. */
    public List<RescueIncident> getByStatus(IncidentStatus status) {
        List<RescueIncident> result = new ArrayList<>();
        for (RescueIncident incident : incidents.values()) {
            if (incident.getStatus() == status) {
                result.add(incident);
            }
        }
        Collections.sort(result);
        return result;
    }

    /** Every stored incident, most urgent first. */
    public List<RescueIncident> getAll() {
        List<RescueIncident> all = new ArrayList<>(incidents.values());
        Collections.sort(all);
        return all;
    }

    public int count() {
        return incidents.size();
    }
}
