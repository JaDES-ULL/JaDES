package es.ull.simulation.model.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import es.ull.simulation.model.Resource;
import es.ull.simulation.model.Simulation;

class ResourceListTest {
    private Simulation simulation;
    private ResourceList list;

    @BeforeEach
    void setUp() {
        simulation = new Simulation(1, "Test Simulation");
        simulation.setSimulationEngine(new SimulationEngine(1, simulation));
        list = new ResourceList();
    }

    @Test
    void shouldCountRepeatedAdditions_andRemoveOnlyWhenCountReachesZero() {
        final Resource res = new Resource(simulation, "Resource");
        list.add(res);
        list.add(res);

        assertEquals(1, list.size());
        assertEquals(2, list.getCounter(0));
        assertFalse(list.remove(res));
        assertEquals(1, list.getCounter(0));
        assertTrue(list.remove(res));
        assertEquals(0, list.size());
    }

    @Test
    void shouldThrowIllegalState_whenRemovingAResourceNotInTheList() {
        final Resource res = new Resource(simulation, "Resource");

        assertThrows(IllegalStateException.class, () -> list.remove(res));
    }
}
