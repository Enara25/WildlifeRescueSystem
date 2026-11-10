/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package exception;

/**
 * Brief error case: "invalid CSV data".
 * Will be thrown by the file loader when a line in a CSV file cannot be read
 * (wrong number of columns, bad number, unknown type...). The message gives
 * the file name and line number, so the bad row is easy to find and fix.
 * The loader can skip the bad line and keep loading the rest.
 */
public class InvalidCsvDataException extends WildlifeRescueException {

    // Extra field: which line in the file was wrong.
    private final int lineNumber;

    public InvalidCsvDataException(String fileName, int lineNumber, String reason) {
        super(fileName + " line " + lineNumber + ": " + reason);
        this.lineNumber = lineNumber;
    }

    public int getLineNumber() {
        return lineNumber;
    }
}
