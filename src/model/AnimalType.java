/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package model;

/**
 * The three animal categories the organisation rescues.
 *
 * Why an enum instead of a String like "bird"?
 * An enum is a fixed list of allowed values. The compiler rejects anything
 * else, so a typo such as "brid" can never get into the system. Rescue teams
 * list which of these types they can handle (RescueTeam.canHandle).
 */
public enum AnimalType {
    BIRD,
    REPTILE,
    MAMMAL
}
