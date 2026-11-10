/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package exception;

/**
 * Parent of every custom exception in the system.
 *
 * Why create our own exceptions? (common viva question)
 *  - The name says exactly what went wrong (e.g. TeamUnavailableException),
 *    which is clearer than a general IllegalArgumentException.
 *  - Each error case listed in the brief has its own class, so it can be
 *    handled and tested separately.
 *
 * INHERITANCE: this extends Java's Exception class, and all 8 specific
 * exceptions extend this one. So one "catch (WildlifeRescueException e)"
 * catches any of them (POLYMORPHISM: a TeamUnavailableException IS-A
 * WildlifeRescueException).
 *
 * CHECKED vs UNCHECKED:
 * Extending Exception (not RuntimeException) makes these CHECKED exceptions.
 * The compiler forces any method that can throw one to either handle it with
 * try/catch or declare it with "throws". So these errors can't be forgotten,
 * and the program shows a message instead of crashing.
 */
public class WildlifeRescueException extends Exception {

    // super(message) passes the message up to Exception, so getMessage() returns it.
    public WildlifeRescueException(String message) {
        super(message);
    }

    // The "cause" keeps the original error, e.g. an IOException when a file
    // cannot be read, so no detail is lost when we wrap it.
    public WildlifeRescueException(String message, Throwable cause) {
        super(message, cause);
    }
}
