package es.ull.simulation.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import es.ull.simulation.functions.TimeFunctionFactory;
import es.ull.simulation.info.ElementActionInfo;
import es.ull.simulation.info.IPieceOfInformation;
import es.ull.simulation.inforeceiver.BasicListener;
import es.ull.simulation.model.flow.ActivityFlow;

/**
 * Checks that the activity manager reviews its whole waiting queue when a resource becomes available, even if several element
 * instances of an activity that cannot be performed come before those of an activity that can (P-53).
 */
class WaitingQueueTest {

	private static final TimeUnit UNIT = TimeUnit.MINUTE;
	private static final long SERVICE = 5;

	/** Records the timestamps and the element types of the resource acquisitions */
	private static final class Recorder extends BasicListener {
		final List<String> acquisitions = new ArrayList<>();

		Recorder() {
			super("Recorder");
			addTargetInformation(ElementActionInfo.class);
		}

		@Override
		public void infoEmited(IPieceOfInformation info) {
			if (info instanceof ElementActionInfo eai && eai.getType() == ElementActionInfo.Type.ACQ) {
				acquisitions.add(eai.getTs() + " " + eai.getElement().getType().getDescription());
			}
		}
	}

	/** Creates one element of a type at each of the timestamps first, first + 1... last */
	private static void arrivals(Simulation sim, String type, ActivityFlow flow, long first, long last) {
		final SimulationPeriodicCycle cycle = new SimulationPeriodicCycle(UNIT, new TimeStamp(UNIT, first),
			TimeFunctionFactory.getInstance("ConstantVariate", 1.0), new TimeStamp(UNIT, last + 1));
		new TimeDrivenElementGenerator(sim, 1, new ElementType(sim, type), flow, cycle);
	}

	@Test
	void elementsOfAFeasibleActivityAreServedBehindElementsOfAnUnfeasibleOne() {
		final Simulation sim = new Simulation(0, "Waiting queue", UNIT);
		final ResourceType rt = new ResourceType(sim, "R");
		// A single resource, available from t = 10
		new Resource(sim, "R1")
			.newTimeTableOrCancelEntriesAdder(rt)
			.withDuration(SimulationPeriodicCycle.newDailyCycle(UNIT, 10), 200)
			.addTimeTableEntry();
		final ActivityFlow big = new ActivityFlow(sim, "Big");
		big.newWorkGroupAdder(new WorkGroup(sim, rt, 2)).withDelay(SERVICE).add();
		final ActivityFlow small = new ActivityFlow(sim, "Small");
		small.newWorkGroupAdder(new WorkGroup(sim, rt, 1)).withDelay(SERVICE).add();
		// The queue is Big (t = 0), Big (t = 1), Small (t = 2), Small (t = 3): Big never fits with a single resource
		arrivals(sim, "Big", big, 0, 1);
		arrivals(sim, "Small", small, 2, 3);
		final Recorder recorder = new Recorder();
		sim.registerListener(recorder);
		sim.run(0, 300);

		// The first Small takes the resource as soon as it is available, and the second one when the first one releases it
		assertEquals(List.of("10 Small", "15 Small"), recorder.acquisitions);
	}
}
