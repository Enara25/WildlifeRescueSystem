/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package service;

import exception.InvalidCsvDataException;
import exception.WildlifeRescueException;
import model.Animal;
import model.AnimalCondition;
import model.AnimalType;
import model.Bird;
import model.Equipment;
import model.IncidentStatus;
import model.Location;
import model.LocationRisk;
import model.Mammal;
import model.Reporter;
import model.Reptile;
import model.RescueIncident;
import model.RescueTeam;
import model.TeamStatus;
import ui.InputValidator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Reads and writes the CSV files, so data is kept between runs (persistence).
 *
 * File format: one record per line, columns separated by "," and the items
 * inside a list column (members, skills, equipment ...) separated by ";".
 * The first line of each file is a header and is skipped.
 *
 * SINGLE RESPONSIBILITY: only this class knows about files. If we changed to a
 * database later, only this class would change.
 */
public class FileManager {

    // static final = constants, shared by all FileManager objects
    private static final String COLUMN_SEP = ",";
    private static final String LIST_SEP = ";";

    private static final Logger LOG = Logger.getLogger(FileManager.class.getName());

    private final String teamsFile;
    private final String incidentsFile;

    public FileManager(String teamsFile, String incidentsFile) {
        this.teamsFile = teamsFile;
        this.incidentsFile = incidentsFile;
    }

    // ================================================================ load teams

    /**
     * Reads all teams from the teams file.
     * A broken line is SKIPPED with a warning, so one bad line does not stop the
     * whole program from loading (the brief asks us to handle corrupted files).
     */
    public List<RescueTeam> loadTeams() throws WildlifeRescueException {
        List<RescueTeam> teams = new ArrayList<>();
        List<String> lines = readLines(teamsFile);

        for (int i = 1; i < lines.size(); i++) {       // i = 1 skips the header line
            if (lines.get(i).isBlank()) {
                continue;
            }
            try {
                teams.add(parseTeam(lines.get(i), i + 1));
            } catch (InvalidCsvDataException e) {
                warn("Warning - skipped " + e.getMessage());        // message already names the file and line
            } catch (WildlifeRescueException | IllegalArgumentException e) {
                // multi-catch: one block handles both kinds of error
                warn("Warning - skipped " + teamsFile + " line " + (i + 1) + ": " + e.getMessage());
            }
        }
        return teams;
    }

    // teamId,members,animalTypes,skills,equipment,maxIncidents,status
    private RescueTeam parseTeam(String line, int lineNumber) throws WildlifeRescueException {
        String[] c = split(line, 7, teamsFile, lineNumber);

        Set<AnimalType> animalTypes = new LinkedHashSet<>();
        for (String type : splitList(c[2])) {
            animalTypes.add(InputValidator.parseAnimalType(type));
        }
        TeamStatus status = TeamStatus.valueOf(c[6].trim().toUpperCase());
        // ASSIGNED only means "full". The workload is rebuilt from the incidents
        // file, so a loaded team starts AVAILABLE and becomes full again by itself.
        if (status == TeamStatus.ASSIGNED) {
            status = TeamStatus.AVAILABLE;
        }
        return new RescueTeam(c[0].trim(), splitList(c[1]), animalTypes, new LinkedHashSet<>(splitList(c[3])),
                InputValidator.parseEquipmentList(c[4]), Integer.parseInt(c[5].trim()), status);
    }

    // ================================================================ load incidents

    /**
     * Reads all incidents. The teams must be loaded first, because an assigned
     * incident is linked back to its team object here.
     */
    public List<RescueIncident> loadIncidents(List<RescueTeam> teams) throws WildlifeRescueException {
        List<RescueIncident> incidents = new ArrayList<>();
        List<String> lines = readLines(incidentsFile);

        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) {
                continue;
            }
            try {
                incidents.add(parseIncident(lines.get(i), i + 1, teams));
            } catch (InvalidCsvDataException e) {
                warn("Warning - skipped " + e.getMessage());
            } catch (WildlifeRescueException | IllegalArgumentException | IllegalStateException e) {
                warn("Warning - skipped " + incidentsFile + " line " + (i + 1) + ": " + e.getMessage());
            }
        }
        return incidents;
    }

    // incidentId,animalType,species,condition,specialTrait,location,locationRisk,animalCount,
    // immediateDanger,requiredEquipment,reporterName,reporterPhone,reporterEmail,status,assignedTeam
    private RescueIncident parseIncident(String line, int lineNumber, List<RescueTeam> teams)
            throws WildlifeRescueException {
        String[] c = split(line, 15, incidentsFile, lineNumber);

        // Animal.create is the FACTORY METHOD: it returns a Bird, Reptile or Mammal.
        Animal animal = Animal.create(InputValidator.parseAnimalType(c[1]), c[2].trim(),
                AnimalCondition.valueOf(c[3].trim().toUpperCase()), Boolean.parseBoolean(c[4].trim()));
        Location location = new Location(c[5].trim(), LocationRisk.valueOf(c[6].trim().toUpperCase()));
        Reporter reporter = new Reporter(c[10].trim(), c[11].trim(), c[12].trim());

        RescueIncident incident = new RescueIncident(c[0], animal, location, Integer.parseInt(c[7].trim()),
                Boolean.parseBoolean(c[8].trim()), InputValidator.parseEquipmentList(c[9]), reporter);

        IncidentStatus status = IncidentStatus.valueOf(c[13].trim().toUpperCase());
        String teamId = c[14].trim();

        // Link the incident back to its team. Unfinished work goes back into the
        // team's workload; addIncident() also re-checks capacity and equipment.
        if (!teamId.isEmpty()) {
            RescueTeam team = findTeam(teams, teamId);
            if (team == null) {
                throw new InvalidCsvDataException(incidentsFile, lineNumber, "unknown team " + teamId);
            }
            if (status != IncidentStatus.COMPLETED) {
                team.addIncident(incident);
            }
            incident.assignTeam(team);
        }
        if (status != IncidentStatus.PENDING_ASSIGNMENT) {
            incident.updateStatus(status);
        }
        return incident;
    }

    // ================================================================ save

    /** Writes all teams to the teams file, replacing what was there. */
    public void saveTeams(List<RescueTeam> teams) throws WildlifeRescueException {
        List<String> lines = new ArrayList<>();
        lines.add("teamId,members,animalTypes,skills,equipment,maxIncidents,status");
        for (RescueTeam team : teams) {
            List<String> types = new ArrayList<>();
            for (AnimalType type : team.getAnimalTypes()) {
                types.add(type.name());
            }
            lines.add(String.join(COLUMN_SEP,
                    team.getId(),
                    String.join(LIST_SEP, team.getMembers()),
                    String.join(LIST_SEP, types),
                    String.join(LIST_SEP, team.getSkills()),
                    equipmentText(team.getEquipment()),
                    String.valueOf(team.getMaxIncidents()),
                    team.getStatus().name()));
        }
        writeLines(teamsFile, lines);
    }

    /** Writes all incidents to the incidents file, replacing what was there. */
    public void saveIncidents(List<RescueIncident> incidents) throws WildlifeRescueException {
        List<String> lines = new ArrayList<>();
        lines.add("incidentId,animalType,species,condition,specialTrait,location,locationRisk,animalCount,"
                + "immediateDanger,requiredEquipment,reporterName,reporterPhone,reporterEmail,status,assignedTeam");
        for (RescueIncident incident : incidents) {
            Animal animal = incident.getAnimal();
            Reporter reporter = incident.getReporter();
            String teamId = (incident.getAssignedTeam() == null) ? "" : incident.getAssignedTeam().getId();
            lines.add(String.join(COLUMN_SEP,
                    incident.getId(),
                    animal.getType().name(),
                    clean(animal.getSpecies()),
                    animal.getCondition().name(),
                    String.valueOf(specialTrait(animal)),
                    clean(incident.getLocation().getAddress()),
                    incident.getLocation().getRisk().name(),
                    String.valueOf(incident.getAnimalCount()),
                    String.valueOf(incident.isImmediateDanger()),
                    equipmentText(incident.getRequiredEquipment()),
                    clean(reporter.getName()),
                    clean(reporter.getPhone()),
                    clean(reporter.getEmail()),
                    incident.getStatus().name(),
                    teamId));
        }
        writeLines(incidentsFile, lines);
    }

    /**
     * Writes the rescue report to a new file named with today's date,
     * e.g. rescue_report_2026-11-13.txt, and returns the file name.
     */
    public String writeReport(List<String> lines) throws WildlifeRescueException {
        String fileName = "rescue_report_" + LocalDate.now() + ".txt";
        writeLines(fileName, lines);
        return fileName;
    }

    /**
     * The yes/no fact that depends on the animal type (can fly / venomous / aggressive).
     * instanceof checks which SUBCLASS the object really is, then a CAST lets us
     * call the method that only that subclass has.
     */
    private boolean specialTrait(Animal animal) {
        if (animal instanceof Bird) {
            return ((Bird) animal).canFly();
        }
        if (animal instanceof Mammal) {
            return ((Mammal) animal).isAggressive();
        }
        return ((Reptile) animal).isVenomous();
    }

    private String equipmentText(List<Equipment> equipment) {
        List<String> names = new ArrayList<>();
        for (Equipment item : equipment) {
            names.add(clean(item.getName()));
        }
        return String.join(LIST_SEP, names);
    }

    /** Removes "," and ";" from free text so it cannot break the file's columns. */
    private String clean(String text) {
        return (text == null) ? "" : text.replace(COLUMN_SEP, " ").replace(LIST_SEP, " ").trim();
    }

    /**
     * Saves safely: write everything to a temporary file first, then replace the
     * real file in one step. If the program stops halfway through writing, the
     * old file is still complete (it never ends up half-written).
     */
    private void writeLines(String fileName, List<String> lines) throws WildlifeRescueException {
        Path target = Path.of(fileName);
        Path temp = Path.of(fileName + ".tmp");
        try {
            Files.write(temp, lines);
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new WildlifeRescueException("Could not save " + fileName, e);
        }
    }

    // ================================================================ small helpers

    /** Shows a warning to the user and also records it in the log file. */
    private void warn(String message) {
        System.out.println(message);
        LOG.warning(message);
    }

    /** Reads every line of a file. A missing file just means "no data yet" (first run). */
    private List<String> readLines(String fileName) throws WildlifeRescueException {
        Path path = Path.of(fileName);
        if (!Files.exists(path)) {
            return new ArrayList<>();
        }
        try {
            return Files.readAllLines(path);
        } catch (IOException e) {
            // Wrap the Java error in our own exception, keeping the original as the cause.
            throw new WildlifeRescueException("Could not read " + fileName, e);
        }
    }

    /**
     * Splits one line into columns and checks the number of columns.
     * The -1 keeps empty columns at the end (e.g. an empty assignedTeam).
     */
    private String[] split(String line, int expectedColumns, String fileName, int lineNumber)
            throws InvalidCsvDataException {
        String[] columns = line.split(COLUMN_SEP, -1);
        if (columns.length != expectedColumns) {
            throw new InvalidCsvDataException(fileName, lineNumber,
                    "expected " + expectedColumns + " columns but found " + columns.length);
        }
        return columns;
    }

    /** "Kasun;Dilini" -> [Kasun, Dilini]. Empty text gives an empty list. */
    private List<String> splitList(String text) {
        List<String> items = new ArrayList<>();
        for (String part : text.split(LIST_SEP)) {
            if (!part.isBlank()) {
                items.add(part.trim());
            }
        }
        return items;
    }

    private RescueTeam findTeam(List<RescueTeam> teams, String teamId) {
        for (RescueTeam team : teams) {
            if (team.getId().equalsIgnoreCase(teamId)) {
                return team;
            }
        }
        return null;
    }
}
