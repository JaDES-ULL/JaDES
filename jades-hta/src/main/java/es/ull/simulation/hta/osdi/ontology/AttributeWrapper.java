package es.ull.simulation.hta.osdi.ontology;

import org.semanticweb.owlapi.model.IRI;

import es.ull.simulation.hta.osdi.exceptions.MalformedOSDiModelException;
import es.ull.simulation.hta.osdi.exceptions.UnsupportedOSDiFeatureException;

public class AttributeWrapper extends BaseModelItemWrapper {

    public AttributeWrapper(ModelWrapper modelWrapper, IRI attributeIRI) {
        super(modelWrapper, attributeIRI);
    }

    @Override
    public void doInitialize() throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        // Nothing to read: the values of an attribute are read by the population (isValueOfAttribute)
    }

    @Override
    public void doPersist() throws MalformedOSDiModelException, UnsupportedOSDiFeatureException {
        // TODO(P-44): write the item back to OSDi
    }

}
