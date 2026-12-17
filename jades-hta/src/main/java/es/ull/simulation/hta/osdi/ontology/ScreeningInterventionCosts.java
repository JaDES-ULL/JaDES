package es.ull.simulation.hta.osdi.ontology;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import es.ull.simulation.hta.osdi.OSDiLogger;
import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;

/**
 * Classifies the own costs of a screening intervention by their categories, so that decision trees and discrete event simulation models use the
 * same ones (P-25, decision 6):
 * <ul>
 * <li>A cost with the category ScreeningCat is a cost of the screening, which applies with each screening test.</li>
 * <li>A cost with the category DiagnosisCat is ignored, with a warning: it belongs to the diagnosis strategy of the arm.</li>
 * <li>A cost without category is assumed to be a cost of the screening, with a warning.</li>
 * <li>A cost with any other category is used as an ordinary cost of the intervention (once or annually, as any other cost), with a warning, since
 * its category may be a mistake.</li>
 * </ul>
 * @param screening The costs of the screening, which apply with each screening test
 * @param other The costs with other categories, which apply as ordinary costs of the intervention
 */
public record ScreeningInterventionCosts(List<ParameterWrapper> screening, List<ParameterWrapper> other) {

    /**
     * Classifies the own costs of a screening intervention by their categories
     * @param wrapper The OSDi wrapper
     * @param intervention The screening intervention
     * @param log The logger where the warnings are written
     * @return The costs of the screening and the ordinary costs of the intervention
     * @throws MalformedOSDiModelException If the ontology is malformed
     * @throws UnsupportedOSDiFeatureException If an unsupported OSDi feature is encountered
     */
    public static ScreeningInterventionCosts of(OSDiWrapper wrapper, InterventionWrapper intervention, OSDiLogger log) throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        final List<ParameterWrapper> costs = new ArrayList<>();
        final List<ParameterWrapper> other = new ArrayList<>();
        for (ParameterWrapper cost : intervention.getCosts()) {
            final Set<ResourceUsageSKOSCategory> categories = wrapper.getInferredSKOSCategories(cost.getIndividualIRI());
            if (categories.contains(ResourceUsageSKOSCategory.SCREENING)) {
                costs.add(cost);
            }
            else if (categories.contains(ResourceUsageSKOSCategory.DIAGNOSIS)) {
                log.warn("The cost " + cost.getShortName() + " of the screening intervention " + intervention.getShortName() + " is a diagnosis cost (DiagnosisCat), which is ignored: "
                    + "declare it in the diagnosis strategy of the arm of the intervention.");
            }
            else if (categories.isEmpty()) {
                log.warn("The cost " + cost.getShortName() + " of the screening intervention " + intervention.getShortName() + " has no category, so it is assumed to be a cost of the "
                    + "screening (ScreeningCat), which applies with each screening test.");
                costs.add(cost);
            }
            else {
                log.warn("The cost " + cost.getShortName() + " of the screening intervention " + intervention.getShortName() + " has the categories " + categories
                    + ", which are not those of a screening. It is used as an ordinary cost of the intervention, but its category may be a mistake.");
                other.add(cost);
            }
        }
        return new ScreeningInterventionCosts(List.copyOf(costs), List.copyOf(other));
    }
}
