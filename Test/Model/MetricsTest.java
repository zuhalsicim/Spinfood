package Model;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MetricsTest {

    private static Pair makePair(String idPrefix, double longitude, double latitude) {
        Kitchen kitchen = new Kitchen(KitchenExists.YES, 1, longitude, latitude);
        Participant p1 = new Participant(idPrefix + "-1", idPrefix + "A", FoodPreference.MEAT, 25, Gender.FEMALE, kitchen);
        Participant p2 = new Participant(idPrefix + "-2", idPrefix + "B", FoodPreference.MEAT, 26, Gender.MALE, kitchen);
        return new Pair(p1, p2, FoodPreference.MEAT, false);
    }

    private static Group makeGroup(Course course, Pair host, Pair guest1, Pair guest2) {
        List<Pair> members = Arrays.asList(host, guest1, guest2);
        Group group = new Group(members, FoodPreference.MEAT, course, host);
        group.setGroupPairs(members);
        return group;
    }

    @Test
    void measurePathLengthIsIndependentOfCourseOrderInEventGroups() {
        Pair targetPair = makePair("target", 0.0, 0.0);
        Pair mainHost = makePair("main", 3.0, 4.0);
        Pair dessertHost = makePair("dessert", 3.0, 10.0);
        Pair otherPair = makePair("other", 100.0, 100.0);
        Pair extra1 = makePair("extra1", 20.0, 20.0);
        Pair extra2 = makePair("extra2", 30.0, 30.0);

        Group appetizerGroup = makeGroup(Course.APPETIZER, targetPair, mainHost, dessertHost);
        Group mainGroup = makeGroup(Course.MAIN, mainHost, targetPair, extra1);
        Group dessertGroup = makeGroup(Course.DESSERT, dessertHost, targetPair, extra2);
        Group unrelatedGroup = makeGroup(Course.DESSERT, otherPair, extra1, extra2);

        Location partyLocation = new Location(7.0, 13.0);

        // (0,0) -> (3,4) = 5.0; (3,4) -> (3,10) = 6.0; (3,10) -> (7,13) = 5.0
        double expectedPathLength = 16.0;

        List<List<Group>> orderings = Arrays.asList(
                Arrays.asList(appetizerGroup, mainGroup, dessertGroup, unrelatedGroup),
                Arrays.asList(appetizerGroup, dessertGroup, mainGroup, unrelatedGroup),
                Arrays.asList(mainGroup, appetizerGroup, dessertGroup, unrelatedGroup),
                Arrays.asList(mainGroup, dessertGroup, appetizerGroup, unrelatedGroup),
                Arrays.asList(dessertGroup, appetizerGroup, mainGroup, unrelatedGroup),
                Arrays.asList(dessertGroup, mainGroup, appetizerGroup, unrelatedGroup)
        );

        for (List<Group> groups : orderings) {
            targetPair.setPathLength(-1.0);
            Metrics.measurePathLength(targetPair, groups, partyLocation);
            assertEquals(expectedPathLength, targetPair.getPathLength(), 1e-9);
        }
    }
}
