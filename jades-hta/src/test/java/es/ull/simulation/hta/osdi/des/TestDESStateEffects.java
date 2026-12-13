package es.ull.simulation.hta.osdi.des;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;

import es.ull.simulation.hta.Patient;
import es.ull.simulation.hta.osdi.des.DESTestSupport.Run;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.ontology.OSDiTest;
import es.ull.simulation.hta.progression.DiseaseProgression;

/**
 * Checks the general effects on parameters that depend on the state of the patient in the discrete event simulation (P-20; ontology
 * OSDi_test_des.ttl): the effects of the disease and of the progressions in the state of the patient apply while the patient has the disease
 * or presents the progression, combined with those of the intervention in the order replace, multiply, subtract.
 */
@OSDiTest
@DisplayName("Effects of the disease and the progressions on parameters in the discrete event simulation (P-20)")
@TestInstance(Lifecycle.PER_CLASS)
public class TestDESStateEffects {
	private static final double TOLERANCE = 1e-6;

	private Run d32;
	private Run d33;

	@BeforeAll
	public void setUp() throws Exception {
		d32 = DESTestSupport.run("D32");
		d33 = DESTestSupport.run("D33");
	}

	/**
	 * Returns the time of onset of a progression in years, or the years lived if the patient never presents it
	 */
	private static double onsetOrEnd(Run run, Patient pat, DiseaseProgression progression) {
		final double lived = DESTestSupport.yearsLived(run.model(), pat);
		final long onset = pat.getTimeToDiseaseProgression(progression);
		return (onset == Long.MAX_VALUE) ? lived : Math.min(lived, DESTestSupport.toYears(run.model(), pat, onset));
	}

	@Test
	@DisplayName("D32. The effects of the disease and of a manifestation apply while the patient has them, combined with those of the intervention")
	public void appliesTheEffectsWhileInTheState() {
		final DiseaseProgression manX = d32.model().getDiseaseProgression("TD_D32_ManX");
		assertAll("Cost of each patient",
			() -> {
				// ManY: 100 doubled by the disease; disease: 1000, multiplied by 1.5 from the onset of ManX
				for (Patient pat : d32.comparatorPatients()) {
					final double lived = DESTestSupport.yearsLived(d32.model(), pat);
					final double beforeX = onsetOrEnd(d32, pat, manX);
					final double expected = 200.0 * lived + 1000.0 * beforeX + 1500.0 * (lived - beforeX);
					assertEquals(expected, d32.costs()[d32.comparator().ordinal()][pat.getIdentifier()], TOLERANCE, "Cost of patient " + pat.getIdentifier() + " without intervention");
				}
			},
			() -> {
				// Disease: replaced by 800, multiplied by 1.5 from the onset of ManX, minus 100
				for (Patient pat : d32.assessedPatients()) {
					final double lived = DESTestSupport.yearsLived(d32.model(), pat);
					final double beforeX = onsetOrEnd(d32, pat, manX);
					final double expected = 200.0 * lived + 700.0 * beforeX + 1100.0 * (lived - beforeX);
					assertEquals(expected, d32.costs()[d32.assessed().ordinal()][pat.getIdentifier()], TOLERANCE, "Cost of patient " + pat.getIdentifier() + " with the intervention");
				}
			});
	}

	@Test
	@DisplayName("D32. Some patients present ManX within the time horizon, and some do not")
	public void presentsManXSometimes() {
		final DiseaseProgression manX = d32.model().getDiseaseProgression("TD_D32_ManX");
		long withX = 0;
		for (Patient pat : d32.comparatorPatients()) {
			if (pat.getTimeToDiseaseProgression(manX) != Long.MAX_VALUE) {
				withX++;
			}
		}
		assertTrue(withX > 0 && withX < d32.comparatorPatients().length, "Patients with ManX: " + withX);
	}

	@Test
	@DisplayName("D33. A manifestation multiplies the risk of another one from its onset")
	public void modifiesARiskFromTheOnset() {
		final DiseaseProgression manA = d33.model().getDiseaseProgression("TD_D33_ManA");
		final DiseaseProgression manB = d33.model().getDiseaseProgression("TD_D33_ManB");
		// Hazard of ManB before and after the onset of ManA: events over the time at risk
		double timeBefore = 0.0;
		double timeAfter = 0.0;
		int eventsBefore = 0;
		int eventsAfter = 0;
		for (Patient pat : d33.comparatorPatients()) {
			final double lived = DESTestSupport.yearsLived(d33.model(), pat);
			final double a = onsetOrEnd(d33, pat, manA);
			final double b = onsetOrEnd(d33, pat, manB);
			final boolean hasB = b < lived;
			if (b <= a) {
				timeBefore += b;
				if (hasB) {
					eventsBefore++;
				}
			}
			else {
				timeBefore += a;
				timeAfter += b - a;
				if (hasB) {
					eventsAfter++;
				}
			}
		}
		final double rate = -Math.log(0.9);
		assertEquals(rate, eventsBefore / timeBefore, rate * 0.1, "Hazard of ManB without ManA");
		assertEquals(3.0 * rate, eventsAfter / timeAfter, 3.0 * rate * 0.1, "Hazard of ManB with ManA");
	}

	@Test
	@DisplayName("D33. The effects of an acute manifestation on parameters are ignored with a warning")
	public void ignoresTheEffectsOfAcuteManifestations() {
		assertTrue(d33.containsWarning("The acute manifestation TD_D33_AcuteZ defines the effect TD_D33_AcuteZ_Effect, which is ignored"), "Messages: " + d33.messages());
	}

	@Test
	@DisplayName("D34. Two effects that may replace the same parameter at the same time are rejected")
	public void rejectsSeveralReplacements() throws Exception {
		DESTestSupport.assertRejected("D34", MalformedOSDiModelException.class, "At most one effect may replace a parameter");
	}
}
