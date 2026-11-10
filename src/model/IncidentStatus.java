/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package model;

/**
 * The stages an incident moves through, in order:
 * PENDING_ASSIGNMENT -> ASSIGNED -> IN_PROGRESS -> COMPLETED.
 * A new incident starts as PENDING_ASSIGNMENT, and stays there if no
 * suitable team is available (a requirement in the brief).
 */
public enum IncidentStatus {
    PENDING_ASSIGNMENT,
    ASSIGNED,
    IN_PROGRESS,
    COMPLETED
}
