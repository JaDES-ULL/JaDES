package es.ull.simulation.ontology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyCreationException;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.model.parameters.Imports;
import org.semanticweb.owlapi.util.DefaultPrefixManager;

class IndividualQueryTest {
    private static final String NS = "http://example.org/query#";

    @Test
    void assertedTypesOfTheLocalOntologyIncludeItsSuperclasses() throws OWLOntologyCreationException {
        final OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
        final OWLDataFactory df = manager.getOWLDataFactory();
        final OWLOntology ontology = manager.createOntology(IRI.create("http://example.org/query"));
        final OWLClass disease = df.getOWLClass(IRI.create(NS + "Disease"));
        final OWLClass rareDisease = df.getOWLClass(IRI.create(NS + "RareDisease"));
        final OWLNamedIndividual individual = df.getOWLNamedIndividual(IRI.create(NS + "aDisease"));
        manager.addAxiom(ontology, df.getOWLSubClassOfAxiom(rareDisease, disease));
        manager.addAxiom(ontology, df.getOWLClassAssertionAxiom(rareDisease, individual));

        final IndividualQuery query = new IndividualQuery(new OntologyContext(new LoadedOntology(ontology, manager, df), new DefaultPrefixManager(), null));

        assertEquals(Set.of(rareDisease.getIRI()), query.getAssertedTypes(individual.getIRI(), true, Imports.EXCLUDED));
        assertEquals(Set.of(rareDisease.getIRI(), disease.getIRI()), query.getAssertedTypes(individual.getIRI(), false, Imports.EXCLUDED));
        assertEquals(Set.of(rareDisease.getIRI(), disease.getIRI()), query.getAssertedTypes(individual.getIRI(), false, Imports.INCLUDED));
    }
}
