package es.ull.simulation.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import es.ull.simulation.functions.TimeFunctionFactory;
import es.ull.simulation.info.ElementActionInfo;
import es.ull.simulation.info.ElementInfo;
import es.ull.simulation.info.IPieceOfInformation;
import es.ull.simulation.inforeceiver.BasicListener;
import es.ull.simulation.model.flow.ActivityFlow;

/**
 * End-to-end check that a single-server queue actually serves its elements: they acquire
 * the server, hold it for the service time and finish.
 */
class SimpleQueueServiceTest {

	private static final TimeUnit UNIT = TimeUnit.MINUTE;
	private static final long SERVICE = 5;
	private static final double INTERARRIVAL = 10.0;
	private static final long LAST_ARRIVAL_BOUND = 100;

	/** Records the timestamps of the resource acquisitions and of the element ends. */
	private static final class Recorder extends BasicListener {
		final List<Long> acquisitions = new ArrayList<>();
		final List<Long> finishes = new ArrayList<>();

		Recorder() {
			super("Recorder");
			addTargetInformation(ElementActionInfo.class);
			addTargetInformation(ElementInfo.class);
		}

		@Override
		public void infoEmited(IPieceOfInformation info) {
			if (info instanceof ElementActionInfo eai && eai.getType() == ElementActionInfo.Type.ACQ) {
				acquisitions.add(eai.getTs());
			}
			else if (info instanceof ElementInfo ei && ei.getType() == ElementInfo.Type.FINISH) {
				finishes.add(ei.getTs());
			}
		}
	}

	private static Recorder runQueue(long serverStart) {
		final Simulation sim = new Simulation(0, "Single server queue", UNIT);
		final ResourceType serverType = new ResourceType(sim, "Server type");
		new Resource(sim, "Server")
			.newTimeTableOrCancelEntriesAdder(serverType)
			.withDuration(SimulationPeriodicCycle.newDailyCycle(UNIT, serverStart), 200)
			.addTimeTableEntry();
		final ActivityFlow service = new ActivityFlow(sim, "Service");
		service.newWorkGroupAdder(new WorkGroup(sim, serverType, 1)).withDelay(SERVICE).add();
		final SimulationPeriodicCycle arrivals = new SimulationPeriodicCycle(UNIT, new TimeStamp(UNIT, 0),
			TimeFunctionFactory.getInstance("ConstantVariate", INTERARRIVAL), new TimeStamp(UNIT, LAST_ARRIVAL_BOUND));
		new TimeDrivenElementGenerator(sim, 1, new ElementType(sim, "Customer"), service, arrivals);
		final Recorder recorder = new Recorder();
		sim.registerListener(recorder);
		sim.run(0, 300);
		return recorder;
	}

	@Test
	void everyCustomerIsServedOnArrivalWhenTheServerIsIdle() {
		final Recorder recorder = runQueue(0);

		final List<Long> expectedAcquisitions = new ArrayList<>();
		final List<Long> expectedFinishes = new ArrayList<>();
		for (long t = 0; t < LAST_ARRIVAL_BOUND; t += (long) INTERARRIVAL) {
			expectedAcquisitions.add(t);
			expectedFinishes.add(t + SERVICE);
		}
		assertEquals(expectedAcquisitions, recorder.acquisitions);
		assertEquals(expectedFinishes, recorder.finishes);
	}

	@Test
	void customersWaitingForTheServerAreServedWhenItBecomesAvailable() {
		// The server starts at t = 20: the customers of t = 0 and t = 10 wait for it and
		// are served one after the other; the customer of t = 30 waits until t = 35
		final Recorder recorder = runQueue(20);

		assertEquals(List.of(20L, 25L, 30L, 35L, 40L), recorder.acquisitions.subList(0, 5));
		assertEquals(10, recorder.acquisitions.size());
		assertEquals(10, recorder.finishes.size());
	}
}
