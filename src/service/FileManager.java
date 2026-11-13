package service;

import exception.InvalidCsvDataException;
import exception.WildlifeRescueException;
import model.Animal;
import model.AnimalCondition;
import model.AnimalType;
import model.IncidentStatus;
import model.Location;
import model.LocationRisk;
import model.Reporter;
import model.RescueIncident;
import model.RescueTeam;
import model.TeamStatus;
import ui.InputValidator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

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
            } catch (WildlifeRescueException | IllegalArgumentException e) {
                // multi-catch: one block handles both kinds of error
                System.out.println("Warning - skipped " + teamsFile + " line " + (i + 1) + ": " + e.getMessage());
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
            } catch (WildlifeRescueException | IllegalArgumentException | IllegalStateException e) {
                System.out.println("Warning - skipped " + incidentsFile + " line " + (i + 1) + ": " + e.getMessage());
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

    // ================================================================ small helpers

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
