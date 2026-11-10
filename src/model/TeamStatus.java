/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package model;

/**
 * Whether a rescue team can take on new incidents.
 * AVAILABLE   = has spare capacity
 * ASSIGNED    = working at full capacity (set automatically by RescueTeam)
 * UNAVAILABLE = off duty (set manually by the coordinator)
 */
public enum TeamStatus {
    AVAILABLE,
    ASSIGNED,
    UNAVAILABLE
}
