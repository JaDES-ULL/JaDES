package es.ull.simulation.model.location;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LocationWaitingOrderTest {
    /** The names of the entities in the order they entered the full location */
    private final List<String> notified = new ArrayList<>();

    private final class Entity implements IMovable {
        private final String name;
        private final int priority;
        private ILocation location;

        Entity(String name, int priority) {
            this.name = name;
            this.priority = priority;
        }

        @Override
        public int getCapacity() {
            return 1;
        }

        @Override
        public ILocation getLocation() {
            return location;
        }

        @Override
        public void setLocation(ILocation location) {
            this.location = location;
        }

        @Override
        public void notifyLocationAvailable(ILocation location) {
            // As elements and resources do, the entity enters the location at once
            notified.add(name);
            ((Location) location).enter(this);
        }
    }

    private Node full;
    private Node other;
    private Entity occupant;

    @BeforeEach
    void setUp() {
        full = new Node("Full", 1);
        other = new Node("Other");
        occupant = new Entity("Occupant", 0);
        full.enter(occupant);
    }

    /** Makes the waiting entities wait in that order, and then frees the location once per entity */
    private void waitAndFree(Entity... waiting) {
        for (Entity entity : waiting) {
            full.waitFor(entity);
        }
        free(waiting.length);
    }

    /** Frees the location (of capacity 1) several times, moving out the entity inside */
    private void free(int times) {
        for (int i = 0; i < times; i++) {
            final IMovable inside = full.getEntitiesIn().get(0);
            other.enter(inside);
            assertEquals(1, full.getEntitiesIn().size(), "Only one entity fits into the location");
        }
    }

    @Test
    void shouldServeWaitingEntitiesInArrivalOrder_byDefault() {
        waitAndFree(new Entity("A", 3), new Entity("B", 1), new Entity("C", 2));

        assertEquals(List.of("A", "B", "C"), notified);
    }

    @Test
    void shouldServeWaitingEntitiesInTheWaitingOrder() {
        full.setWaitingOrder(Comparator.comparingInt(entity -> ((Entity) entity).priority));
        waitAndFree(new Entity("A", 3), new Entity("B", 1), new Entity("C", 2), new Entity("D", 1));

        // B and D have the same priority: they keep their order of arrival
        assertEquals(List.of("B", "D", "C", "A"), notified);
    }

    @Test
    void shouldSortTheEntitiesAlreadyWaiting_whenTheOrderIsSet() {
        full.waitFor(new Entity("A", 3));
        full.waitFor(new Entity("B", 1));
        full.setWaitingOrder(Comparator.comparingInt(entity -> ((Entity) entity).priority));
        full.waitFor(new Entity("C", 2));
        free(3);

        assertEquals(List.of("B", "C", "A"), notified);
    }
}
