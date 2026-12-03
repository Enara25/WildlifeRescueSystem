/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
import  exception.InvalidPriorityException;
import exception.MissingEquipmentException;
import exception.TeamUnavailableException;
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
import model.PriorityLevel;
import model.Reporter;
import model.RescueIncident;
import model.RescueTeam;
import model.Reptile;
import model.TeamStatus;
import service.FileManager;
import service.IncidentManager;
import service.PriorityCalculator;
import service.TeamMatcher;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JUnit 5 tests for the system. Run this class with the green arrow in IntelliJ:
 * each @Test shows a green tick if it passes or a red cross if it fails.
 *
 * assertEquals(expected, actual) - the two values must be the same
 * assertTrue(condition)          - the condition must be true
 * assertThrows(Type, code)       - the code must throw that exception
 */
@DisplayName("Wildlife Rescue System tests")
public class SystemTest {

    @BeforeAll
    static void hideLogMessages() {
        Logger.getLogger("").setLevel(Level.OFF);   // keep log messages out of the test output
    }

    // ================================================================ priority

    @Nested
    @DisplayName("Priority scoring")
    class PriorityScoring {

        private final PriorityCalculator calculator = new PriorityCalculator();

        @Test
        @DisplayName("Injured bird in danger at a HIGH risk place scores 85")
        void injuredBirdScores85() throws Exception {
            // INJURED 30 + danger 25 + HIGH risk 20 + bird that cannot fly 10 = 85
            RescueIncident owl = incident(new Bird("Owl", AnimalCondition.INJURED, false), LocationRisk.HIGH, 1, true);
            assertEquals(85, calculator.calculateScore(owl));
        }

        @Test
        @DisplayName("Displaced harmless reptile at a LOW risk place scores 15")
        void displacedReptileScores15() throws Exception {
            // DISPLACED 10 + no danger 0 + LOW risk 0 + harmless reptile 5 = 15
            RescueIncident lizard = incident(new Reptile("Lizard", AnimalCondition.DISPLACED, false), LocationRisk.LOW, 1, false);
            assertEquals(15, calculator.calculateScore(lizard));
        }

        @Test
        @DisplayName("Extra animals are capped at +15 (15 + 5 + 15 = 35)")
        void extraAnimalsAreCapped() throws Exception {
            // Each extra animal adds 3 points, but never more than 15 in total.
            RescueIncident many = incident(new Mammal("Dog", AnimalCondition.ABANDONED, false), LocationRisk.LOW, 50, false);
            assertEquals(35, calculator.calculateScore(many));
        }

        @Test
        @DisplayName("Score 70 is CRITICAL")
        void score70IsCritical() throws Exception {
            assertEquals(PriorityLevel.CRITICAL, calculator.classify(70));
        }

        @Test
        @DisplayName("Score 69 is HIGH")
        void score69IsHigh() throws Exception {
            assertEquals(PriorityLevel.HIGH, calculator.classify(69));
        }

        @Test
        @DisplayName("Score 30 is MEDIUM")
        void score30IsMedium() throws Exception {
            assertEquals(PriorityLevel.MEDIUM, calculator.classify(30));
        }

        @Test
        @DisplayName("Score 29 is LOW")
        void score29IsLow() throws Exception {
            assertEquals(PriorityLevel.LOW, calculator.classify(29));
        }

        @Test
        @DisplayName("A negative score throws InvalidPriorityException")
        void negativeScoreThrows() {
            assertThrows(InvalidPriorityException.class, () -> calculator.classify(-1));
        }
    }

    // ================================================================ team matching

    @Nested
    @DisplayName("Team matching")
    class TeamMatching {

        private final TeamMatcher matcher = new TeamMatcher();
        private final String skill = "venomous reptile handling";

        @Test
        @DisplayName("Only the available reptile team with the right skill and a snake hook is suitable")
        void onlyTheRightTeamIsSuitable() throws Exception {
            RescueIncident cobra = cobra();
            RescueTeam birdTeam = team("T1", Set.of(AnimalType.BIRD), skill, List.of("Snake hook"), 2, TeamStatus.AVAILABLE);
            RescueTeam noSkill = team("T2", Set.of(AnimalType.REPTILE), "reptile handling", List.of("Snake hook"), 2, TeamStatus.AVAILABLE);
            RescueTeam noHook = team("T3", Set.of(AnimalType.REPTILE), skill, List.of("Gloves"), 2, TeamStatus.AVAILABLE);
            RescueTeam offDuty = team("T4", Set.of(AnimalType.REPTILE), skill, List.of("Snake hook"), 2, TeamStatus.UNAVAILABLE);
            RescueTeam good = team("T5", Set.of(AnimalType.REPTILE), skill, List.of("Snake hook"), 2, TeamStatus.AVAILABLE);

            List<RescueTeam> found = matcher.findSuitableTeams(cobra, List.of(birdTeam, noSkill, noHook, offDuty, good));
            assertEquals(1, found.size());
            assertSame(good, found.get(0));
        }

        @Test
        @DisplayName("No suitable team gives an empty list (incident stays pending)")
        void noSuitableTeamGivesEmptyList() throws Exception {
            RescueTeam birdTeam = team("T1", Set.of(AnimalType.BIRD), skill, List.of("Snake hook"), 2, TeamStatus.AVAILABLE);
            RescueTeam noHook = team("T3", Set.of(AnimalType.REPTILE), skill, List.of("Gloves"), 2, TeamStatus.AVAILABLE);
            assertTrue(matcher.findSuitableTeams(cobra(), List.of(birdTeam, noHook)).isEmpty());
        }

        @Test
        @DisplayName("Teams are ranked best match first (most free space)")
        void teamsAreRankedByFreeSpace() throws Exception {
            RescueTeam good = team("T5", Set.of(AnimalType.REPTILE), skill, List.of("Snake hook"), 2, TeamStatus.AVAILABLE);
            RescueTeam bigger = team("T6", Set.of(AnimalType.REPTILE), skill, List.of("Snake hook"), 5, TeamStatus.AVAILABLE);
            assertSame(bigger, matcher.findSuitableTeams(cobra(), List.of(good, bigger)).get(0));
        }

        @Test
        @DisplayName("A full team is not suitable")
        void fullTeamIsNotSuitable() throws Exception {
            RescueTeam small = fullTeam();
            assertFalse(matcher.isSuitable(small, cobra()));
        }

        @Test
        @DisplayName("Adding work to a full team throws TeamUnavailableException")
        void fullTeamThrows() throws Exception {
            RescueTeam small = fullTeam();
            RescueIncident cobra = cobra();
            assertThrows(TeamUnavailableException.class, () -> small.addIncident(cobra));
        }

        @Test
        @DisplayName("Assigning a team without the equipment throws MissingEquipmentException")
        void missingEquipmentThrows() throws Exception {
            RescueTeam noHook = team("T3", Set.of(AnimalType.REPTILE), skill, List.of("Gloves"), 2, TeamStatus.AVAILABLE);
            RescueIncident cobra = cobra();
            assertThrows(MissingEquipmentException.class, () -> noHook.addIncident(cobra));
        }

        private RescueIncident cobra() throws WildlifeRescueException {
            return incident(new Reptile("Cobra", AnimalCondition.TRAPPED, true), LocationRisk.MEDIUM, 1, true);
        }

        /** A team with room for one incident that already has one. */
        private RescueTeam fullTeam() throws WildlifeRescueException {
            RescueTeam small = team("T7", Set.of(AnimalType.REPTILE), skill, List.of("Snake hook"), 1, TeamStatus.AVAILABLE);
            small.addIncident(incident(new Reptile("Python", AnimalCondition.TRAPPED, false), LocationRisk.LOW, 1, false));
            return small;
        }
    }

    // ================================================================ file integrity

    @Nested
    @DisplayName("File integrity")
    class FileIntegrity {

        @Test
        @DisplayName("Saved team loads back with the same ID")
        void savedTeamLoadsBack() throws Exception {
            Loaded data = saveAndLoad();
            assertEquals(1, data.teams.size());
            assertEquals("T9", data.teams.get(0).getId());
        }

        @Test
        @DisplayName("Saved incident loads back with the same ID")
        void savedIncidentLoadsBack() throws Exception {
            Loaded data = saveAndLoad();
            assertEquals(1, data.incidents.size());
            assertEquals(data.savedIncidentId, data.incidents.get(0).getId());
        }

        @Test
        @DisplayName("Loaded incident keeps its status and team")
        void loadedIncidentKeepsStatusAndTeam() throws Exception {
            Loaded data = saveAndLoad();
            assertEquals(IncidentStatus.ASSIGNED, data.incidents.get(0).getStatus());
            assertSame(data.teams.get(0), data.incidents.get(0).getAssignedTeam());
        }

        @Test
        @DisplayName("Loaded team has the incident back in its workload")
        void loadedTeamHasWorkload() throws Exception {
            Loaded data = saveAndLoad();
            assertEquals(1, data.teams.get(0).getWorkload());
        }

        @Test
        @DisplayName("Only the 1 good team line is loaded from a corrupted file")
        void corruptedLinesAreSkipped() throws Exception {
            FileManager files = corruptedFiles();
            List<RescueTeam> teams = files.loadTeams();
            assertEquals(1, teams.size());
            assertEquals("T1", teams.get(0).getId());
        }

        @Test
        @DisplayName("A missing incidents file loads as empty (first run)")
        void missingFileLoadsEmpty() throws Exception {
            FileManager files = corruptedFiles();
            assertTrue(files.loadIncidents(files.loadTeams()).isEmpty());
        }

        /** What comes back after saving one team and one incident and loading them again. */
        private class Loaded {
            List<RescueTeam> teams;
            List<RescueIncident> incidents;
            String savedIncidentId;
        }

        /** Saves one team with one assigned incident to temporary files, then loads them back. */
        private Loaded saveAndLoad() throws Exception {
            Path folder = Files.createTempDirectory("rescue-test");      // test files never touch the real data
            FileManager files = new FileManager(folder.resolve("teams.csv").toString(),
                    folder.resolve("incidents.csv").toString());

            RescueTeam team = team("T9", Set.of(AnimalType.BIRD), "bird handling", List.of("Net"), 2, TeamStatus.AVAILABLE);
            RescueIncident sparrow = incident(new Bird("Sparrow", AnimalCondition.INJURED, true), LocationRisk.MEDIUM, 2, false);
            team.addIncident(sparrow);
            sparrow.assignTeam(team);
            sparrow.updateStatus(IncidentStatus.ASSIGNED);

            files.saveTeams(List.of(team));
            files.saveIncidents(List.of(sparrow));

            Loaded data = new Loaded();
            data.teams = files.loadTeams();
            data.incidents = files.loadIncidents(data.teams);
            data.savedIncidentId = sparrow.getId();
            return data;
        }

        /** A teams file with one good line and three broken ones, and no incidents file. */
        private FileManager corruptedFiles() throws Exception {
            Path folder = Files.createTempDirectory("rescue-test");
            Path teamsFile = folder.resolve("teams.csv");
            Files.write(teamsFile, List.of(
                    "teamId,members,animalTypes,skills,equipment,maxIncidents,status",
                    "T1,Kasun,BIRD,bird handling,Net,2,AVAILABLE",          // good
                    "T2,Ruwan,DRAGON,reptile handling,Hook,1,AVAILABLE",     // invalid animal type
                    "T3,Saman,MAMMAL",                                      // missing columns
                    "T4,Ayesha,MAMMAL,mammal handling,Net,two,AVAILABLE"));  // not a number
            return new FileManager(teamsFile.toString(), folder.resolve("none.csv").toString());
        }
    }

    // ================================================================ concurrency

    @Nested
    @DisplayName("Concurrency")
    class Concurrency {

        @Test
        @DisplayName("All 100 incidents reported at once are stored")
        void allReportsStored() throws Exception {
            IncidentManager manager = new IncidentManager();
            reportAtOnce(manager);
            assertEquals(100, manager.count());   // none lost
        }

        @Test
        @DisplayName("All 100 incidents got different IDs")
        void allIdsDifferent() throws Exception {
            Set<String> ids = reportAtOnce(new IncidentManager());
            assertEquals(100, ids.size());        // no ID given twice
        }

        @Test
        @DisplayName("A team with room for 3 accepts exactly 3 of 20 simultaneous assignments")
        void exactlyThreeAccepted() throws Exception {
            RescueTeam team = birdTeamWithRoomFor3();
            assertEquals(3, assignAtOnce(team));
        }

        @Test
        @DisplayName("The team's workload is exactly 3 (never over capacity)")
        void workloadNeverOverCapacity() throws Exception {
            RescueTeam team = birdTeamWithRoomFor3();
            assignAtOnce(team);
            assertEquals(3, team.getWorkload());
        }

        /** 10 threads report 100 incidents at the same time. Returns the IDs that were given out. */
        private Set<String> reportAtOnce(IncidentManager manager) throws Exception {
            PriorityCalculator calculator = new PriorityCalculator();
            ExecutorService pool = Executors.newFixedThreadPool(10);
            Set<String> ids = ConcurrentHashMap.newKeySet();         // a thread-safe Set

            for (int i = 0; i < 100; i++) {
                pool.submit(() -> {
                    RescueIncident incident = incident(new Bird("Crow", AnimalCondition.INJURED, true),
                            LocationRisk.LOW, 1, false);              // the ID is created here, in many threads
                    calculator.assess(incident);
                    manager.addIncident(incident);
                    ids.add(incident.getId());
                    return null;
                });
            }
            pool.shutdown();
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));  // every thread finished
            return ids;
        }

        private RescueTeam birdTeamWithRoomFor3() throws WildlifeRescueException {
            return team("T8", Set.of(AnimalType.BIRD), "bird handling", List.of(), 3, TeamStatus.AVAILABLE);
        }

        /**
         * 20 threads try to give work to the team at the same time. Because
         * RescueTeam.addIncident() is synchronized, only as many as fit must succeed.
         * Returns how many were accepted.
         */
        private int assignAtOnce(RescueTeam team) throws Exception {
            ExecutorService pool = Executors.newFixedThreadPool(20);
            AtomicInteger accepted = new AtomicInteger();             // a counter that is safe across threads

            for (int i = 0; i < 20; i++) {
                pool.submit(() -> {
                    try {
                        team.addIncident(incident(new Bird("Myna", AnimalCondition.TRAPPED, true), LocationRisk.LOW, 1, false));
                        accepted.incrementAndGet();
                    } catch (WildlifeRescueException e) {
                        // expected for the threads that arrive after the team is full
                    }
                });
            }
            pool.shutdown();
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
            return accepted.get();
        }
    }

    // ================================================================ helpers

    private static RescueIncident incident(Animal animal, LocationRisk risk, int count, boolean danger)
            throws WildlifeRescueException {
        List<Equipment> equipment = (animal instanceof Reptile && ((Reptile) animal).isVenomous())
                ? List.of(new Equipment("Snake hook")) : List.of();
        return new RescueIncident(animal, new Location("Test place", risk), count, danger, equipment,
                new Reporter("Tester", "0771234567", ""));
    }

    private static RescueTeam team(String id, Set<AnimalType> types, String skill, List<String> equipmentNames, int max,
                                   TeamStatus status) throws WildlifeRescueException {
        List<Equipment> equipment = new ArrayList<>();
        for (String name : equipmentNames) {
            equipment.add(new Equipment(name));
        }
        return new RescueTeam(id, List.of("Member"), types, Set.of(skill), equipment, max, status);
    }
}
