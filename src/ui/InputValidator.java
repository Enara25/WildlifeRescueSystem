/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package ui;

import exception.InvalidAnimalTypeException;
import exception.MissingLocationException;
import model.AnimalCondition;
import model.AnimalType;
import model.Equipment;
import model.LocationRisk;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

/**
 * Checks and converts user input ("Input validation" in the brief).
 *
 * The class has two groups of methods:
 *  - parse... methods check ONE piece of text and throw an exception if it is
 *    invalid. They never ask the user anything, so the CSV loader can reuse them
 *    to check file data (same rules for typed input and file input).
 *  - read...  methods ask the user and KEEP ASKING until the input is valid.
 *    A typing mistake prints a helpful message instead of crashing the program.
 *
 * It is a UTILITY CLASS: "final" (no subclasses), a private constructor (no
 * objects), and only static methods, called like InputValidator.readInt(...).
 */
public final class InputValidator {

    // One shared Scanner for keyboard input (System.in). Creating several Scanners
    // on System.in can lose typed input, so there is only one.
    private static final Scanner SCANNER = new Scanner(System.in);

    /** Private constructor: stops anyone writing "new InputValidator()". */
    private InputValidator() {
    }

    /**
     * A small interface for "a method that turns text into a value, or throws".
     * Every parse method below fits this shape, so readUntilValid() can accept
     * any of them. @FunctionalInterface = it has exactly one method, so it can be
     * given as a lambda (text -> ...) or a method reference (InputValidator::parseYesNo).
     */
    @FunctionalInterface
    private interface ValueParser<T> {
        T parse(String text) throws Exception;
    }

    // ================================================================ parse methods

    /**
     * "bird" -> AnimalType.BIRD. Anything else throws our custom
     * InvalidAnimalTypeException (brief error case: "invalid animal types").
     */
    public static AnimalType parseAnimalType(String text) throws InvalidAnimalTypeException {
        try {
            // valueOf() looks up the enum value by name and throws
            // IllegalArgumentException if no value has that name.
            return AnimalType.valueOf(normalise(text));
        } catch (IllegalArgumentException e) {
            // Convert Java's general exception into our specific, meaningful one.
            throw new InvalidAnimalTypeException(text == null ? "" : text.trim());
        }
    }

    /** "injured" -> AnimalCondition.INJURED; the error message lists the valid choices. */
    public static AnimalCondition parseCondition(String text) {
        return parseEnum(AnimalCondition.class, text, "condition");
    }

    /** "high" -> LocationRisk.HIGH */
    public static LocationRisk parseLocationRisk(String text) {
        return parseEnum(LocationRisk.class, text, "location risk");
    }

    /** Brief error case: "missing location" -> MissingLocationException. */
    public static String parseLocation(String text) throws MissingLocationException {
        if (text == null || text.isBlank()) {
            throw new MissingLocationException();
        }
        return text.trim();
    }

    /** Any required text field (e.g. species, reporter name). */
    public static String parseNonEmpty(String text, String fieldName) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be empty.");
        }
        return text.trim();
    }

    /**
     * Checks that the text is a whole number AND within the allowed range,
     * e.g. number of animals 1-50. Two separate checks, two clear messages.
     */
    public static int parseInt(String text, int min, int max) {
        int value;
        try {
            value = Integer.parseInt(text == null ? "" : text.trim());
        } catch (NumberFormatException e) {
            // Integer.parseInt("two") throws NumberFormatException.
            throw new IllegalArgumentException("\"" + text + "\" is not a whole number.");
        }
        if (value < min || value > max) {
            throw new IllegalArgumentException("Enter a number from " + min + " to " + max + ".");
        }
        return value;
    }

    /** Accepts y / yes / true and n / no / false, in any capitals. */
    public static boolean parseYesNo(String text) {
        String value = (text == null) ? "" : text.trim().toLowerCase();
        if (value.equals("y") || value.equals("yes") || value.equals("true")) {
            return true;
        }
        if (value.equals("n") || value.equals("no") || value.equals("false")) {
            return false;
        }
        throw new IllegalArgumentException("Answer yes or no (y/n).");
    }

    /** Same rule as the Reporter class: optional +, then 9-12 digits. Spaces are removed. */
    public static String parsePhone(String text) {
        String value = (text == null) ? "" : text.trim().replace(" ", "");
        if (!value.matches("\\+?[0-9]{9,12}")) {
            throw new IllegalArgumentException("Phone must be 9-12 digits, optionally starting with +.");
        }
        return value;
    }

    /**
     * Splits "net; animal carrier" or "net, animal carrier" into Equipment objects.
     * Blank or "none" means no equipment is needed. The split pattern "[;,]"
     * means "split at a semicolon OR a comma". CSV files will use ";" because
     * "," already separates the columns.
     */
    public static List<Equipment> parseEquipmentList(String text) {
        List<Equipment> items = new ArrayList<>();
        if (text == null || text.isBlank() || text.trim().equalsIgnoreCase("none")) {
            return items;
        }
        for (String part : text.split("[;,]")) {
            if (!part.isBlank()) {
                items.add(new Equipment(part));
            }
        }
        return items;
    }

    // ================================================================ read methods (ask until valid)
    // Each one reuses a parse method through readUntilValid(), so the checking
    // rules are written only once (no duplicated code).

    // A LAMBDA: "text -> parseNonEmpty(text, ...)" is a short way of writing
    // a ValueParser whose parse() method calls parseNonEmpty.
    public static String readNonEmpty(String prompt) {
        return readUntilValid(prompt, text -> parseNonEmpty(text, "This field"));
    }

    /** For optional fields (e.g. email): any answer, including blank, is accepted. */
    public static String readOptional(String prompt) {
        System.out.print(prompt);
        return nextLine();
    }

    public static int readInt(String prompt, int min, int max) {
        return readUntilValid(prompt, text -> parseInt(text, min, max));
    }

    // A METHOD REFERENCE: "InputValidator::parseYesNo" passes the method itself,
    // so readUntilValid() can call it on each line the user types.
    public static boolean readYesNo(String prompt) {
        return readUntilValid(prompt, InputValidator::parseYesNo);
    }

    public static AnimalType readAnimalType(String prompt) {
        return readUntilValid(prompt, InputValidator::parseAnimalType);
    }

    public static AnimalCondition readCondition(String prompt) {
        return readUntilValid(prompt, InputValidator::parseCondition);
    }

    public static LocationRisk readLocationRisk(String prompt) {
        return readUntilValid(prompt, InputValidator::parseLocationRisk);
    }

    public static String readLocation(String prompt) {
        return readUntilValid(prompt, InputValidator::parseLocation);
    }

    public static String readPhone(String prompt) {
        return readUntilValid(prompt, InputValidator::parsePhone);
    }

    public static List<Equipment> readEquipmentList(String prompt) {
        return readUntilValid(prompt, InputValidator::parseEquipmentList);
    }

    // ================================================================ helpers

    /**
     * The core of input validation: shows the prompt and reads a line. If the
     * parser throws, it prints the reason and loops to ask again. It only
     * returns once the input is valid.
     *
     * GENERICS: <T> means "any type". The same method returns an int for
     * readInt, an AnimalType for readAnimalType, and so on.
     */
    private static <T> T readUntilValid(String prompt, ValueParser<T> parser) {
        while (true) {
            System.out.print(prompt);
            String line = nextLine();
            try {
                return parser.parse(line);
            } catch (Exception e) {
                System.out.println("  Invalid input: " + e.getMessage());
            }
        }
    }

    /**
     * Reads one typed line. Bug fix: if the input is closed (e.g. Ctrl+D), the
     * program used to crash with NoSuchElementException; now it exits cleanly.
     */
    private static String nextLine() {
        if (!SCANNER.hasNextLine()) {
            System.out.println();
            System.out.println("Input closed - exiting.");
            System.exit(0);
        }
        return SCANNER.nextLine().trim();
    }

    /** "injured" -> "INJURED", "in progress" -> "IN_PROGRESS" (enum names are upper case). */
    private static String normalise(String text) {
        return (text == null) ? "" : text.trim().toUpperCase().replace(' ', '_');
    }

    /**
     * One GENERIC method that parses text into ANY enum type, so we don't repeat
     * the same code for AnimalCondition, LocationRisk, etc.
     * "E extends Enum<E>" means E must be an enum type.
     * getEnumConstants() lists all the values, e.g. [INJURED, TRAPPED, ...],
     * so the error message tells the user exactly what they can type.
     */
    private static <E extends Enum<E>> E parseEnum(Class<E> type, String text, String label) {
        try {
            return Enum.valueOf(type, normalise(text));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid " + label + " \"" + (text == null ? "" : text.trim())
                    + "\". Choose one of " + Arrays.toString(type.getEnumConstants()) + ".");
        }
    }
}
