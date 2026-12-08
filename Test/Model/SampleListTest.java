package Model;

import Controller.Main;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The committed sample is 237 registration rows. Pairing uses food, age, gender
 * as 1, 2, 3. Grouping uses criterion set A (food 1, path 2, age 3, gender 4).
 * Those are the priorities behind Daten/output.csv.
 */
class SampleListTest {

    private static SpinfoodEvent buildSampleEvent() {
        List<List<String>> registrations = Main.readCsv("Daten/teilnehmerliste.csv");
        List<String> party = Main.readCsv("Daten/partylocation.csv").get(0);
        SpinfoodEvent event = new SpinfoodEvent(new Location(
                Double.parseDouble(party.get(0)),
                Double.parseDouble(party.get(1))));
        event.createInitialParticipantsAndPairs(registrations);
        event.createPairs(1, 2, 3);
        event.createGroups(1, 3, 4, 2, 5);
        return event;
    }

    private static void assertValidPlanInvariants(SpinfoodEvent event, int expectedGroups) {
        assertEquals(expectedGroups, event.getGroups().size());
        int expectedPerCourse = expectedGroups / 3;
        int appetizer = 0;
        int mainCourse = 0;
        int dessert = 0;

        Map<Pair, Set<Course>> pairCourses = new HashMap<>();
        Map<Pair, Integer> hostCounts = new HashMap<>();
        Map<Course, Set<Location>> courseKitchens = new HashMap<>();
        Map<Kitchen, Integer> kitchenHostCounts = new HashMap<>();

        for (Group group : event.getGroups()) {
            assertNotNull(group.getKitchenOwner());
            assertTrue(group.getKitchenOwner().hasCooked());
            assertEquals(3, group.getGroupPairs().size());
            assertTrue(group.getGroupPairs().contains(group.getKitchenOwner()));

            if (group.getCourse() == Course.APPETIZER) {
                appetizer++;
            } else if (group.getCourse() == Course.MAIN) {
                mainCourse++;
            } else if (group.getCourse() == Course.DESSERT) {
                dessert++;
            }

            Set<Pair> seenInGroup = new HashSet<>();
            Set<Location> groupKitchenLocations = new HashSet<>();
            boolean hasMeat = false;
            boolean hasPlantBased = false;

            for (Pair pair : group.getGroupPairs()) {
                assertTrue(event.getPairs().contains(pair));
                assertNotNull(pair.getParticipant1());
                assertNotNull(pair.getParticipant2());
                assertNotNull(pair.getKitchen());
                assertTrue(seenInGroup.add(pair));
                assertTrue(groupKitchenLocations.add(pair.getKitchenLocation()));

                Set<Course> courses = pairCourses.computeIfAbsent(pair, k -> new HashSet<>());
                assertTrue(courses.add(group.getCourse()));

                if (pair.getFoodPreference() == FoodPreference.MEAT) {
                    hasMeat = true;
                } else if (pair.getFoodPreference() == FoodPreference.VEGAN
                        || pair.getFoodPreference() == FoodPreference.VEGGIE) {
                    hasPlantBased = true;
                }
            }
            assertFalse(hasMeat && hasPlantBased);

            Pair host = group.getKitchenOwner();
            hostCounts.merge(host, 1, Integer::sum);
            assertTrue(courseKitchens
                    .computeIfAbsent(group.getCourse(), k -> new HashSet<>())
                    .add(host.getKitchenLocation()));
            int usage = kitchenHostCounts.merge(host.getKitchen(), 1, Integer::sum);
            assertTrue(usage <= 3);
        }

        assertEquals(expectedPerCourse, appetizer);
        assertEquals(expectedPerCourse, mainCourse);
        assertEquals(expectedPerCourse, dessert);

        Set<Participant> seenGroupedParticipants = new HashSet<>();
        for (Map.Entry<Pair, Set<Course>> entry : pairCourses.entrySet()) {
            Pair pair = entry.getKey();
            assertEquals(3, entry.getValue().size());
            assertEquals(1, hostCounts.getOrDefault(pair, 0));
            assertTrue(seenGroupedParticipants.add(pair.getParticipant1()));
            assertTrue(seenGroupedParticipants.add(pair.getParticipant2()));
        }

        for (Pair pair : event.getPairs()) {
            if (!pair.hasCooked()) {
                continue;
            }
            assertEquals(1, hostCounts.getOrDefault(pair, 0));
        }
    }

    @Test
    void sampleListKeepsEveryRegistrationAndFormsThePublishedPlan() {
        List<List<String>> registrations = Main.readCsv("Daten/teilnehmerliste.csv");
        List<String> party = Main.readCsv("Daten/partylocation.csv").get(0);
        assertEquals(237, registrations.size());

        int expectedPeople = 0;
        for (List<String> row : registrations) {
            assertTrue(row.size() >= 7);
            expectedPeople++;
            if (row.size() >= 14 && !row.get(10).isEmpty()) {
                expectedPeople++;
            }
        }

        SpinfoodEvent event = new SpinfoodEvent(new Location(
                Double.parseDouble(party.get(0)),
                Double.parseDouble(party.get(1))));
        event.createInitialParticipantsAndPairs(registrations);
        assertEquals(expectedPeople, event.getParticipants().size());

        event.createPairs(1, 2, 3);
        assertEquals(152, event.getPairs().size());

        event.createGroups(1, 3, 4, 2, 5);
        assertValidPlanInvariants(event, 144);
    }

    @Test
    void cancellingPerson3RepairsPlanFromWaitingListAndKeeps144Groups() {
        for (int run = 0; run < 20; run++) {
            SpinfoodEvent event = buildSampleEvent();
            assertEquals(152, event.getPairs().size());
            assertEquals(144, event.getGroups().size());
            assertEquals(6, event.getSuccessorParticipants().size());
            assertEquals(8, event.getSuccessorPairs().size());

            Participant person3 = event.getParticipants().stream()
                    .filter(p -> "01be5c1f-4aa1-458d-a530-b1c109ffbb55".equals(p.getId()))
                    .findFirst()
                    .orElseThrow();
            Pair originalPair = event.getPairs().stream()
                    .filter(p -> p.getParticipants().contains(person3))
                    .findFirst()
                    .orElseThrow();
            Participant formerPartner = originalPair.getParticipant1().equals(person3)
                    ? originalPair.getParticipant2()
                    : originalPair.getParticipant1();

            event.handleCancellingParticipant(Collections.singletonList(person3));

            assertEquals(151, event.getPairs().size());
            assertEquals(7, event.getSuccessorPairs().size());
            assertValidPlanInvariants(event, 144);

            assertFalse(event.getParticipants().contains(person3));
            assertFalse(event.getSuccessorParticipants().contains(person3));
            assertFalse(event.getPairs().contains(originalPair));
            assertFalse(event.getSuccessorPairs().contains(originalPair));
            assertTrue(event.getSuccessorParticipants().contains(formerPartner));

            for (Pair pair : event.getPairs()) {
                assertFalse(pair.getParticipants().contains(person3));
            }
            for (Group group : event.getGroups()) {
                assertFalse(group.getGroupPairs().contains(originalPair));
                assertFalse(originalPair.equals(group.getKitchenOwner()));
            }
        }
    }

    @Test
    void cancellingPartnerOfKitchenOwnerUsesWaitingParticipantWhenCompatible() {
        SpinfoodEvent event = buildSampleEvent();
        Set<Pair> groupedPairs = new HashSet<>(GroupAlgorithm.findPairsWithGroups(event.getPairs(), event.getGroups()));
        Pair meatPairWithKitchenOnP1 = groupedPairs.stream()
                .filter(p -> p.getFoodPreference() == FoodPreference.MEAT
                        && p.getParticipant1().getKitchen() != null
                        && !p.getPariticipant2IsKitchenOwner())
                .findFirst()
                .orElseThrow();
        Participant cancellingPartner = meatPairWithKitchenOnP1.getParticipant2();

        event.handleCancellingParticipant(Collections.singletonList(cancellingPartner));

        assertEquals(152, event.getPairs().size());
        assertEquals(5, event.getSuccessorParticipants().size());
        assertEquals(8, event.getSuccessorPairs().size());
        assertValidPlanInvariants(event, 144);
        assertFalse(event.getParticipants().contains(cancellingPartner));
        assertFalse(event.getSuccessorParticipants().contains(cancellingPartner));
        assertTrue(event.getPairs().contains(meatPairWithKitchenOnP1));
        assertFalse(meatPairWithKitchenOnP1.getParticipants().contains(cancellingPartner));
    }

    @Test
    void cancellingWholeGroupedPairRemovesPairAndReplacesFromWaitingList() {
        SpinfoodEvent event = buildSampleEvent();
        Participant person3 = event.getParticipants().stream()
                .filter(p -> "01be5c1f-4aa1-458d-a530-b1c109ffbb55".equals(p.getId()))
                .findFirst()
                .orElseThrow();
        Pair pairToCancel = event.getPairs().stream()
                .filter(p -> p.getParticipants().contains(person3))
                .findFirst()
                .orElseThrow();

        event.handleCancellingParticipant(List.of(pairToCancel.getParticipant1(), pairToCancel.getParticipant2()));

        assertEquals(151, event.getPairs().size());
        assertEquals(6, event.getSuccessorParticipants().size());
        assertEquals(7, event.getSuccessorPairs().size());
        assertValidPlanInvariants(event, 144);
        assertFalse(event.getPairs().contains(pairToCancel));
        assertFalse(event.getSuccessorPairs().contains(pairToCancel));
        assertFalse(event.getParticipants().contains(pairToCancel.getParticipant1()));
        assertFalse(event.getParticipants().contains(pairToCancel.getParticipant2()));
    }

    @Test
    void manualPairEditBeforeCancellationDoesNotAssignParticipantTwice() {
        SpinfoodEvent event = buildSampleEvent();
        List<Participant> waiting = event.getSuccessorParticipants();
        assertTrue(waiting.size() >= 2);
        Participant firstWaiting = waiting.get(0);
        Participant secondWaiting = waiting.get(1);

        // Simulate a manual pair edit adding two waiting participants into pairs without updating fields.
        Pair manualPair = new Pair(firstWaiting, secondWaiting, firstWaiting.getFoodPreference(), false);
        event.getPairs().add(manualPair);

        Set<Pair> groupedPairs = new HashSet<>(GroupAlgorithm.findPairsWithGroups(event.getPairs(), event.getGroups()));
        Pair meatPairWithKitchenOnP1 = groupedPairs.stream()
                .filter(p -> p.getFoodPreference() == FoodPreference.MEAT
                        && p.getParticipant1().getKitchen() != null
                        && !p.getPariticipant2IsKitchenOwner())
                .findFirst()
                .orElseThrow();
        Participant cancellingPartner = meatPairWithKitchenOnP1.getParticipant2();

        event.handleCancellingParticipant(Collections.singletonList(cancellingPartner));

        Set<Participant> seenInPairs = new HashSet<>();
        for (Pair p : event.getPairs()) {
            assertTrue(seenInPairs.add(p.getParticipant1()), "Participant assigned to two pairs: " + p.getParticipant1().getId());
            assertTrue(seenInPairs.add(p.getParticipant2()), "Participant assigned to two pairs: " + p.getParticipant2().getId());
        }
        assertValidPlanInvariants(event, 144);
    }
}
