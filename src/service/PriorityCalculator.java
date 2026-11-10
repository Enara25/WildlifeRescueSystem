/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package service;

import exception.InvalidPriorityException;
import model.PriorityLevel;
import model.RescueIncident;

/**
 * Works out how urgent an incident is ("Incident Priority Classification" in the brief).
 *
 * The score is the sum of five parts:
 *   condition         INJURED 30, TRAPPED 25, ABANDONED 15, DISPLACED 10  (from AnimalCondition)
 *   immediate danger  +25 if yes
 *   number of animals +3 for each extra animal, up to +15
 *   location risk     LOW 0, MEDIUM 10, HIGH 20                           (from LocationRisk)
 *   animal risk       5 to 20, decided by each Animal subclass            (POLYMORPHISM)
 *
 * The score is then turned into a level:
 *   70 or more = CRITICAL, 50-69 = HIGH, 30-49 = MEDIUM, below 30 = LOW
 *
 * This class has no fields (it is "stateless"), so many threads can use the
 * same object at the same time safely. That matters for the concurrency part.
 */
public class PriorityCalculator {

    // Constants: "static final" values that never change. Keeping the numbers
    // here, with names, makes the rules easy to read and to adjust.
    private static final int DANGER_POINTS = 25;
    private static final int POINTS_PER_EXTRA_ANIMAL = 3;
    private static final int MAX_ANIMAL_COUNT_POINTS = 15;

    private static final int CRITICAL_FROM = 70;
    private static final int HIGH_FROM = 50;
    private static final int MEDIUM_FROM = 30;

    /** Adds up the five parts listed above and returns the total score. */
    public int calculateScore(RescueIncident incident) {
        if (incident == null) {
            throw new IllegalArgumentException("Incident must not be null");
        }
        int score = incident.getAnimal().getCondition().getSeverity();

        if (incident.isImmediateDanger()) {
            score += DANGER_POINTS;
        }

        // Math.min caps the points, so 100 pigeons don't outrank one injured animal in danger.
        int extraAnimals = incident.getAnimalCount() - 1;
        score += Math.min(extraAnimals * POINTS_PER_EXTRA_ANIMAL, MAX_ANIMAL_COUNT_POINTS);

        score += incident.getLocation().getRisk().getPoints();

        // POLYMORPHISM: we don't know if this is a Bird, Reptile or Mammal.
        // Java calls the right subclass's getRiskFactor() at run time.
        score += incident.getAnimal().getRiskFactor();

        return score;
    }

    /** Turns a score into a priority level. Checks the highest band first. */
    public PriorityLevel classify(int score) throws InvalidPriorityException {
        if (score < 0) {
            throw new InvalidPriorityException("Priority score cannot be negative (was " + score + ")");
        }
        if (score >= CRITICAL_FROM) {
            return PriorityLevel.CRITICAL;
        }
        if (score >= HIGH_FROM) {
            return PriorityLevel.HIGH;
        }
        if (score >= MEDIUM_FROM) {
            return PriorityLevel.MEDIUM;
        }
        return PriorityLevel.LOW;
    }

    /**
     * Does the whole job in one call: calculate the score, classify it,
     * and store both on the incident. Returns the level so the caller can show it.
     */
    public PriorityLevel assess(RescueIncident incident) throws InvalidPriorityException {
        int score = calculateScore(incident);
        PriorityLevel level = classify(score);
        incident.setPriority(score, level);
        return level;
    }
}
