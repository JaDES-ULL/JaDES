package es.ull.simulation.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import es.ull.simulation.condition.AbstractCondition;
import es.ull.simulation.functions.TimeFunctionFactory;
import es.ull.simulation.info.ElementInfo;
import es.ull.simulation.info.IPieceOfInformation;
import es.ull.simulation.inforeceiver.BasicListener;
import es.ull.simulation.model.flow.ActivityFlow;

/**
 * Checks when the simulation engine fires a condition-driven generator (P-53): the conditions are checked once at each timestamp with
 * events, after executing them, and the events of the elements created are executed at the same timestamp.
 */
class ConditionDrivenGenerationTest {

	private static final TimeUnit UNIT = TimeUnit.MINUTE;

	/** Records the timestamps when the elements of a type start */
	private static final class Recorder extends BasicListener {
		private final String type;
		final List<Long> starts = new ArrayList<>();

		Recorder(String type) {
			super("Recorder");
			this.type = type;
			addTargetInformation(ElementInfo.class);
		}

		@Override
		public void infoEmited(IPieceOfInformation info) {
			if (info instanceof ElementInfo ei && ei.getType() == ElementInfo.Type.START
					&& ei.getElement().getType().getDescription().equals(type)) {
				starts.add(ei.getTs());
			}
		}
	}

	@Test
	void generatorFiresAtTheFirstTimestampWithEventsAfterItsConditionHolds() {
		final Simulation sim = new Simulation(0, "Condition-driven generation", UNIT);
		final ActivityFlow wait = new ActivityFlow(sim, "Wait");
		// Elements every 10 minutes, so that there are events at 0, 10, 20...
		final SimulationPeriodicCycle cycle = new SimulationPeriodicCycle(UNIT, new TimeStamp(UNIT, 0),
			TimeFunctionFactory.getInstance("ConstantVariate", 10.0), new TimeStamp(UNIT, 100));
		new TimeDrivenElementGenerator(sim, 1, new ElementType(sim, "Periodic"), wait, cycle);
		// A condition that holds from t = 55 on, and only once
		final AbstractCondition<ElementInstance> fromT55 = new AbstractCondition<ElementInstance>() {
			private boolean fired = false;

			@Override
			public boolean check(ElementInstance ei) {
				if (!fired && sim.getSimulationEngine().getTs() >= 55) {
					fired = true;
					return true;
				}
				return false;
			}
		};
		final ElementType triggered = new ElementType(sim, "Triggered");
		final ConditionDrivenGenerator<StandardElementGenerationInfo> generator =
			new ConditionDrivenGenerator<StandardElementGenerationInfo>(sim, 1, fromT55) {
				@Override
				public Element createEventSource(int ind, StandardElementGenerationInfo info) {
					return new Element(sim, info);
				}
			};
		generator.add(new StandardElementGenerationInfo(triggered, wait, 0, null, 1.0));
		final Recorder recorder = new Recorder("Triggered");
		sim.registerListener(recorder);
		sim.run(0, 200);

		// No event at 55: the condition is checked again at 60, and the element starts at that same timestamp
		assertEquals(List.of(60L), recorder.starts);
	}
}
