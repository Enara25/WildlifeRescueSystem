/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package service;

import model.RescueIncident;
import model.RescueTeam;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds the teams that can handle an incident ("Rescue Team Matching" in the brief).
 *
 * A team is SUITABLE only if it passes all five checks from the brief:
 *   1. animal type compatibility   team.canHandle(...)
 *   2. required rescue skill        team.hasSkill(...)
 *   3. required equipment           team.hasEquipment(...)
 *   4. team availability            team.isAvailable()  (on duty...)
 *   5. current workload             ...and below its maximum
 *
 * Suitable teams are then RANKED, best first, by matchScore():
 *   - more spare capacity = better (spreads work fairly between teams)
 *   - a specialist team (handles only one animal type) gets a small bonus
 *
 * Like PriorityCalculator, this class has no fields, so it is safe for
 * several threads to use at once (needed for concurrent team searches).
 */
public class TeamMatcher {

    private static final int POINTS_PER_FREE_SLOT = 10;
    private static final int SPECIALIST_BONUS = 5;

    /** Returns the suitable teams, best match first. An empty list means none. */
    public List<RescueTeam> findSuitableTeams(RescueIncident incident, List<RescueTeam> teams) {
        if (incident == null) {
            throw new IllegalArgumentException("Incident must not be null");
        }
        List<RescueTeam> suitable = new ArrayList<>();
        if (teams == null) {
            return suitable;
        }
        for (RescueTeam team : teams) {
            if (isSuitable(team, incident)) {
                suitable.add(team);
            }
        }
        // Sort by score, highest first. This is a LAMBDA comparator:
        // (a, b) -> compare b's score with a's score, which gives descending order.
        suitable.sort((a, b) -> Integer.compare(matchScore(b, incident), matchScore(a, incident)));
        return suitable;
    }

    /** True only if the team passes every check listed above. */
    public boolean isSuitable(RescueTeam team, RescueIncident incident) {
        return team.canHandle(incident.getAnimal().getType())
                && team.hasSkill(incident.getAnimal().getRequiredSkill())
                && team.hasEquipment(incident.getRequiredEquipment())
                && team.isAvailable();
    }

    /**
     * Explains why a team was rejected, so the coordinator sees a clear reason.
     * Returns null if the team is suitable.
     */
    public String whyUnsuitable(RescueTeam team, RescueIncident incident) {
        if (!team.canHandle(incident.getAnimal().getType())) {
            return "does not handle " + incident.getAnimal().getType();
        }
        if (!team.hasSkill(incident.getAnimal().getRequiredSkill())) {
            return "lacks skill \"" + incident.getAnimal().getRequiredSkill() + "\"";
        }
        if (!team.hasEquipment(incident.getRequiredEquipment())) {
            return "missing equipment " + team.getMissingEquipment(incident.getRequiredEquipment());
        }
        if (!team.isAvailable()) {
            return "not available (" + team.getStatus() + ", workload "
                    + team.getWorkload() + "/" + team.getMaxIncidents() + ")";
        }
        return null;
    }

    /** Higher is better. private: only used inside this class to rank teams. */
    private int matchScore(RescueTeam team, RescueIncident incident) {
        int freeSlots = team.getMaxIncidents() - team.getWorkload();
        int score = freeSlots * POINTS_PER_FREE_SLOT;
        if (team.getAnimalTypes().size() == 1) {
            score += SPECIALIST_BONUS;
        }
        return score;
    }
}
