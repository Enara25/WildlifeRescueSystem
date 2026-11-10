/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package model;

/**
 * Anything the system stores and looks up by a unique ID.
 *
 * INTERFACE / ABSTRACTION: an interface is a contract. It says WHAT a class
 * must be able to do (give its ID) but not HOW. RescueIncident and RescueTeam
 * both "implement" it, so other code can treat both the same way,
 * e.g. finding any Identifiable object by its ID.
 *
 * Interface vs abstract class (common viva question):
 *  - A class can implement many interfaces but extend only one class.
 *  - An abstract class (like Animal) can hold fields and shared code;
 *    an interface here only lists the methods that must exist.
 */
public interface Identifiable {

    // Interface methods are automatically public and abstract.
    String getId();
}
