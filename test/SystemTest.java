/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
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

/**
 * Simple tests for the system. Run this class like any program (it has a main
 * method). Each check prints PASS or FAIL, and a summary is printed at the end.
 *
 * Plain Java is used (no testing library), so the tests run anywhere with no setup.
 */
public class SystemTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        Logger.getLogger("").setLevel(Level.OFF);   // keep log messages out of the test output

        System.out.println("=== Priority scoring ===");
        testPriorityScores();
        testPriorityLevels();

        System.out.println("=== Team matching ===");
        testTeamMatching();

        System.out.println("=== File integrity ===");
        testSaveAndLoad();
        testCorruptedFile();

        System.out.println("=== Concurrency ===");
        testConcurrentReports();
        testConcurrentAssignment();

        System.out.println();
        System.out.println("Passed: " + passed + "   Failed: " + failed);
    }

    // ================================================================ priority

    /** Checks the score adds up the rule points correctly. */
    private static void testPriorityScores() throws WildlifeRescueException {
        PriorityCalculator calculator = new PriorityCalculator();

        // INJURED 30 + danger 25 + HIGH risk 20 + bird that cannot fly 10 = 85
        RescueIncident owl = incident(new Bird("Owl", AnimalCondition.INJURED, false), LocationRisk.HIGH, 1, true);
        check("Injured bird in danger at a HIGH risk place scores 85", calculator.calculateScore(owl) == 85);

        // DISPLACED 10 + no danger 0 + LOW risk 0 + harmless reptile 5 = 15
        RescueIncident lizard = incident(new Reptile("Lizard", AnimalCondition.DISPLACED, false), LocationRisk.LOW, 1, false);
        check("Displaced harmless reptile at a LOW risk place scores 15", calculator.calculateScore(lizard) == 15);

        // Each extra animal adds 3 points, but never more than 15 in total.
        RescueIncident many = incident(new Mammal("Dog", AnimalCondition.ABANDONED, false), LocationRisk.LOW, 50, false);
        check("Extra animals are capped at +15 (15 + 5 + 15 = 35)", calculator.calculateScore(many) == 35);
    }

    /** Checks the score bands and that bad scores are rejected. */
    private static void testPriorityLevels() {
        PriorityCalculator calculator = new PriorityCalculator();
        try {
            check("Score 70 is CRITICAL", calculator.classify(70) == PriorityLevel.CRITICAL);
            check("Score 69 is HIGH", calculator.classify(69) == PriorityLevel.HIGH);
            check("Score 30 is MEDIUM", calculator.classify(30) == PriorityLevel.MEDIUM);
            check("Score 29 is LOW", calculator.classify(29) == PriorityLevel.LOW);
        } catch (WildlifeRescueException e) {
            check("Valid scores must not throw", false);
        }
        check("A negative score throws InvalidPriorityException", throwsError(() -> calculator.classify(-1)));
    }

    // ================================================================ team matching

    private static void testTeamMatching() throws WildlifeRescueException {
        TeamMatcher matcher = new TeamMatcher();
        RescueIncident cobra = incident(new Reptile("Cobra", AnimalCondition.TRAPPED, true), LocationRisk.MEDIUM, 1, true);

        String skill = "venomous reptile handling";
        RescueTeam birdTeam = team("T1", Set.of(AnimalType.BIRD), skill, List.of("Snake hook"), 2, TeamStatus.AVAILABLE);
        RescueTeam noSkill = team("T2", Set.of(AnimalType.REPTILE), "reptile handling", List.of("Snake hook"), 2, TeamStatus.AVAILABLE);
        RescueTeam noHook = team("T3", Set.of(AnimalType.REPTILE), skill, List.of("Gloves"), 2, TeamStatus.AVAILABLE);
        RescueTeam offDuty = team("T4", Set.of(AnimalType.REPTILE), skill, List.of("Snake hook"), 2, TeamStatus.UNAVAILABLE);
        RescueTeam good = team("T5", Set.of(AnimalType.REPTILE), skill, List.of("Snake hook"), 2, TeamStatus.AVAILABLE);

        List<RescueTeam> found = matcher.findSuitableTeams(cobra, List.of(birdTeam, noSkill, noHook, offDuty, good));
        check("Only the available reptile team with the right skill and a snake hook is suitable",
                found.size() == 1 && found.get(0) == good);

        check("No suitable team gives an empty list (incident stays pending)",
                matcher.findSuitableTeams(cobra, List.of(birdTeam, noSkill, noHook)).isEmpty());

        // The team with more free space is ranked first.
        RescueTeam bigger = team("T6", Set.of(AnimalType.REPTILE), skill, List.of("Snake hook"), 5, TeamStatus.AVAILABLE);
        check("Teams are ranked best match first (most free space)",
                matcher.findSuitableTeams(cobra, List.of(good, bigger)).get(0) == bigger);

        // A team at full capacity cannot take more work.
        RescueTeam small = team("T7", Set.of(AnimalType.REPTILE), skill, List.of("Snake hook"), 1, TeamStatus.AVAILABLE);
        small.addIncident(incident(new Reptile("Python", AnimalCondition.TRAPPED, false), LocationRisk.LOW, 1, false));
        check("A full team is not suitable", !matcher.isSuitable(small, cobra));
        check("Adding work to a full team throws TeamUnavailableException",
                throwsError(() -> small.addIncident(cobra)));

        // A team without the required equipment is refused.
        check("Assigning a team without the equipment throws MissingEquipmentException",
                throwsError(() -> noHook.addIncident(cobra)));
    }

    // ================================================================ file integrity

    /** Data saved to the CSV files comes back exactly the same when loaded. */
    private static void testSaveAndLoad() throws Exception {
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

        List<RescueTeam> teams = files.loadTeams();
        List<RescueIncident> incidents = files.loadIncidents(teams);
        check("Saved team loads back with the same ID", teams.size() == 1 && teams.get(0).getId().equals("T9"));
        check("Saved incident loads back with the same ID",
                incidents.size() == 1 && incidents.get(0).getId().equals(sparrow.getId()));
        check("Loaded incident keeps its status and team",
                incidents.get(0).getStatus() == IncidentStatus.ASSIGNED
                        && incidents.get(0).getAssignedTeam() == teams.get(0));
        check("Loaded team has the incident back in its workload", teams.get(0).getWorkload() == 1);
    }

    /** Broken lines are skipped and the good lines still load (no crash). */
    private static void testCorruptedFile() throws Exception {
        Path folder = Files.createTempDirectory("rescue-test");
        Path teamsFile = folder.resolve("teams.csv");
        Files.write(teamsFile, List.of(
                "teamId,members,animalTypes,skills,equipment,maxIncidents,status",
                "T1,Kasun,BIRD,bird handling,Net,2,AVAILABLE",          // good
                "T2,Ruwan,DRAGON,reptile handling,Hook,1,AVAILABLE",     // invalid animal type
                "T3,Saman,MAMMAL",                                      // missing columns
                "T4,Ayesha,MAMMAL,mammal handling,Net,two,AVAILABLE"));  // not a number
        FileManager files = new FileManager(teamsFile.toString(), folder.resolve("none.csv").toString());

        List<RescueTeam> teams = files.loadTeams();
        check("Only the 1 good team line is loaded from a corrupted file",
                teams.size() == 1 && teams.get(0).getId().equals("T1"));
        check("A missing incidents file loads as empty (first run)", files.loadIncidents(teams).isEmpty());
    }

    // ================================================================ concurrency

    /** 100 incidents reported at the same time by 10 threads: none lost, all IDs different. */
    private static void testConcurrentReports() throws Exception {
        IncidentManager manager = new IncidentManager();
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
        pool.awaitTermination(10, TimeUnit.SECONDS);              // wait for every thread to finish

        check("All 100 incidents reported at once are stored", manager.count() == 100);
        check("All 100 incidents got different IDs", ids.size() == 100);
    }

    /**
     * 20 threads try to give work to a team that has room for only 3 at the same time.
     * Because RescueTeam.addIncident() is synchronized, exactly 3 must succeed.
     */
    private static void testConcurrentAssignment() throws Exception {
        RescueTeam team = team("T8", Set.of(AnimalType.BIRD), "bird handling", List.of(), 3, TeamStatus.AVAILABLE);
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
        pool.awaitTermination(10, TimeUnit.SECONDS);

        check("A team with room for 3 accepts exactly 3 of 20 simultaneous assignments", accepted.get() == 3);
        check("The team's workload is exactly 3 (never over capacity)", team.getWorkload() == 3);
    }

    // ================================================================ helpers

    /** Records one test result. */
    private static void check(String name, boolean ok) {
        if (ok) {
            passed++;
            System.out.println("  PASS  " + name);
        } else {
            failed++;
            System.out.println("  FAIL  " + name);
        }
    }

    /** A piece of code that may throw (used with a lambda in throwsError). */
    private interface Action {
        void run() throws Exception;
    }

    /** True if the code throws one of our custom exceptions. */
    private static boolean throwsError(Action action) {
        try {
            action.run();
            return false;
        } catch (WildlifeRescueException e) {
            return true;
        } catch (Exception e) {
            return false;
        }
    }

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
