package View;

import Model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PairScreenTest {

    private Participant participant(String id, String name, double lon, double lat) {
        Kitchen kitchen = new Kitchen(KitchenExists.YES, 1, lon, lat);
        return new Participant(id, name, FoodPreference.MEAT, 25, Gender.FEMALE, kitchen);
    }

    @Test
    @DisplayName("Manual pair remove, undo, and redo keep stored successors synchronized")
    void manualRemoveUndoAndRedoRefreshSuccessors() {
        SpinfoodEvent event = new SpinfoodEvent(new Location(0.0, 0.0));
        Participant alice = participant("1", "Alice", 8.67, 50.59);
        Participant bob = participant("2", "Bob", 8.68, 50.60);
        Participant carol = participant("3", "Carol", 8.69, 50.61);
        Participant dave = participant("4", "Dave", 8.70, 50.62);

        event.setParticipants(new ArrayList<>(Arrays.asList(alice, bob, carol, dave)));
        Pair pair1 = new Pair(alice, bob, FoodPreference.MEAT, false);
        pair1.setNumber(1);
        event.getPairs().add(pair1);
        event.storeSuccessorParticipants();

        PairScreen screen = new PairScreen(null, "English", event, Collections.emptyList());

        screen.removeManualPair(pair1);
        assertEquals(0, event.getPairs().size());
        assertTrue(event.getSuccessorParticipants().containsAll(Arrays.asList(alice, bob, carol, dave)));

        // Simulate Finish refreshing stored successors before re-entering manual adjustment and undoing.
        event.storeSuccessorParticipants();
        assertTrue(screen.undoManualEdit());
        assertEquals(1, event.getPairs().size());
        assertFalse(event.getSuccessorParticipants().contains(alice));
        assertFalse(event.getSuccessorParticipants().contains(bob));
        assertEquals(Arrays.asList(carol, dave), event.getSuccessorParticipants());

        assertTrue(screen.redoManualEdit());
        assertEquals(0, event.getPairs().size());
        assertTrue(event.getSuccessorParticipants().contains(alice));
        assertTrue(event.getSuccessorParticipants().contains(bob));
    }

    @Test
    @DisplayName("Manual pair add, undo, and redo keep stored successors synchronized")
    void manualAddUndoAndRedoRefreshSuccessors() {
        SpinfoodEvent event = new SpinfoodEvent(new Location(0.0, 0.0));
        Participant alice = participant("1", "Alice", 8.67, 50.59);
        Participant bob = participant("2", "Bob", 8.68, 50.60);
        Participant carol = participant("3", "Carol", 8.69, 50.61);

        event.setParticipants(new ArrayList<>(Arrays.asList(alice, bob, carol)));
        event.storeSuccessorParticipants();

        PairScreen screen = new PairScreen(null, "English", event, Collections.emptyList());
        Pair added = new Pair(alice, bob, FoodPreference.MEAT, false);
        added.setNumber(1);

        screen.addManualPair(added);
        assertEquals(1, event.getPairs().size());
        assertEquals(List.of(carol), event.getSuccessorParticipants());

        assertTrue(screen.undoManualEdit());
        assertEquals(0, event.getPairs().size());
        assertEquals(Arrays.asList(alice, bob, carol), event.getSuccessorParticipants());

        assertTrue(screen.redoManualEdit());
        assertEquals(1, event.getPairs().size());
        assertEquals(List.of(carol), event.getSuccessorParticipants());
    }

    @Test
    @DisplayName("Removing a pair only adds otherwise unassigned participants to successors")
    void removeManualPairDoesNotAddStillPairedParticipantToSuccessors() {
        SpinfoodEvent event = new SpinfoodEvent(new Location(0.0, 0.0));
        Participant alice = participant("1", "Alice", 8.67, 50.59);
        Participant bob = participant("2", "Bob", 8.68, 50.60);
        Participant carol = participant("3", "Carol", 8.69, 50.61);

        event.setParticipants(new ArrayList<>(Arrays.asList(alice, bob, carol)));
        Pair pair1 = new Pair(alice, bob, FoodPreference.MEAT, false);
        pair1.setNumber(1);
        Pair pair2 = new Pair(alice, carol, FoodPreference.MEAT, false);
        pair2.setNumber(2);
        event.getPairs().add(pair1);
        event.getPairs().add(pair2);
        event.storeSuccessorParticipants();

        PairScreen screen = new PairScreen(null, "English", event, Collections.emptyList());
        screen.removeManualPair(pair1);

        assertEquals(List.of(bob), event.getSuccessorParticipants());
        assertFalse(event.getSuccessorParticipants().contains(alice));
    }
}
