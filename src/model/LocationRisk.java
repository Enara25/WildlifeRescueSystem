/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package model;

/**
 * How dangerous the location is for the animal and for people.
 * For example, a busy road or a rooftop is HIGH; a quiet garden is LOW.
 * Each level adds points to the priority score (used by PriorityCalculator).
 */
public enum LocationRisk {
    LOW(0),
    MEDIUM(10),
    HIGH(20);

    private final int points;

    LocationRisk(int points) {
        this.points = points;
    }

    public int getPoints() {
        return points;
    }
}
