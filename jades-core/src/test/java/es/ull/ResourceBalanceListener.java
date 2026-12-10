package es.ull;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import es.ull.simulation.info.ElementInfo;
import es.ull.simulation.info.IPieceOfInformation;
import es.ull.simulation.info.ResourceUsageInfo;
import es.ull.simulation.inforeceiver.BasicListener;

/**
 * Test listener that checks the use of resources by the elements: a resource is never caught twice
 * without being released in between, and it records how many elements started and finished and how
 * many resources each flow caught and released.
 */
public class ResourceBalanceListener extends BasicListener {
	/** Resources currently caught, by identifier */
	private final Set<Integer> inUse = new HashSet<>();
	/** Number of resources caught by each flow, by description */
	private final Map<String, Integer> caughtByFlow = new HashMap<>();
	/** Number of resources released by each flow, by description */
	private final Map<String, Integer> releasedByFlow = new HashMap<>();
	private int started = 0;
	private int finished = 0;

	public ResourceBalanceListener() {
		super("Resource balance checker");
		addTargetInformation(ResourceUsageInfo.class);
		addTargetInformation(ElementInfo.class);
	}

	@Override
	public void infoEmited(IPieceOfInformation info) {
		if (info instanceof ResourceUsageInfo rui) {
			final int resId = rui.getResource().getIdentifier();
			final String flow = rui.getActivity().getDescription();
			switch (rui.getType()) {
				case CAUGHT -> {
					assertFalse(inUse.contains(resId), rui.getResource() + " caught while already in use");
					inUse.add(resId);
					caughtByFlow.merge(flow, 1, Integer::sum);
				}
				case RELEASED -> {
					assertTrue(inUse.contains(resId), rui.getResource() + " released without being caught");
					inUse.remove(resId);
					releasedByFlow.merge(flow, 1, Integer::sum);
				}
				default -> { /* nothing to check */ }
			}
		}
		else if (info instanceof ElementInfo ei) {
			switch (ei.getType()) {
				case START -> started++;
				case FINISH -> finished++;
			}
		}
	}

	/** @return The number of resources currently caught */
	public int getResourcesInUse() {
		return inUse.size();
	}

	/** @return The number of resources caught by the flow with this description */
	public int getCaught(String flow) {
		return caughtByFlow.getOrDefault(flow, 0);
	}

	/** @return The number of resources released by the flow with this description */
	public int getReleased(String flow) {
		return releasedByFlow.getOrDefault(flow, 0);
	}

	/** @return The number of elements that started */
	public int getStarted() {
		return started;
	}

	/** @return The number of elements that finished */
	public int getFinished() {
		return finished;
	}
}
