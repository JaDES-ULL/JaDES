package es.ull.WFP;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import es.ull.simulation.info.ElementActionInfo;
import es.ull.simulation.info.IPieceOfInformation;
import es.ull.simulation.inforeceiver.BasicListener;

/**
 * Checks what characterizes the structured partial join of {@link WFP30Simulation} (2 out of 3 branches), beyond the generic checks of
 * {@link TestWFP}: the activity after the join is requested once per element, when the second branch ends (P-53).
 */
class WFP30Test {

	/** Records, for each element, when its branches end and when it requests the activity after the join */
	private static final class Recorder extends BasicListener {
		final Map<Integer, List<Long>> branchEnds = new TreeMap<>();
		final Map<Integer, List<Long>> joinRequests = new TreeMap<>();

		Recorder() {
			super("Recorder");
			addTargetInformation(ElementActionInfo.class);
		}

		@Override
		public void infoEmited(IPieceOfInformation info) {
			if (info instanceof ElementActionInfo eai) {
				final int elem = eai.getElement().getIdentifier();
				final String activity = eai.getActivity().getDescription();
				if (eai.getType() == ElementActionInfo.Type.END && activity.equals("AprobarCuenta")) {
					branchEnds.computeIfAbsent(elem, k -> new ArrayList<>()).add(eai.getTs());
				}
				else if (eai.getType() == ElementActionInfo.Type.REQ && activity.equals("ExpedirCheque")) {
					joinRequests.computeIfAbsent(elem, k -> new ArrayList<>()).add(eai.getTs());
				}
			}
		}
	}

	@Test
	@Disabled("P-65: the successor of a structured flow is requested when every branch ends")
	void activityAfterTheJoinStartsWhenTheSecondBranchEnds() {
		final WFP30Simulation model = new WFP30Simulation(0, new TestWFP.TestWFPArguments());
		final Recorder recorder = new Recorder();
		model.registerListener(recorder);
		model.run();

		int joined = 0;
		for (Map.Entry<Integer, List<Long>> entry : recorder.branchEnds.entrySet()) {
			final List<Long> ends = entry.getValue();
			final List<Long> requests = recorder.joinRequests.getOrDefault(entry.getKey(), List.of());
			if (ends.size() < 2) {
				assertTrue(requests.isEmpty(), "Element " + entry.getKey() + " requested the activity after the join with fewer than 2 branches");
				continue;
			}
			// The third branch does not request it again
			assertEquals(List.of(ends.get(1)), requests, "Requests of the activity after the join of element " + entry.getKey());
			joined++;
		}
		assertTrue(joined > 0, "No element went through the join");
	}
}
