/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package model;

/**
 * The condition an animal was found in.
 *
 * This enum also stores data: each value has a severity weight that the
 * PriorityCalculator adds to the priority score. Keeping the weight inside
 * the enum means all the numbers are in one place and easy to change.
 */
public enum AnimalCondition {
    // Each value calls the constructor below with its weight.
    INJURED(30),   // most urgent: may die without treatment
    TRAPPED(25),   // cannot escape, may get injured
    ABANDONED(15), // e.g. a baby animal without its mother
    DISPLACED(10); // in the wrong place but not hurt

    private final int severity;

    // Enum constructors are always private: values can only be created above.
    AnimalCondition(int severity) {
        this.severity = severity;
    }

    public int getSeverity() {
        return severity;
    }
}
