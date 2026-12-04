# Validation examples of OSDi

Each example represents a published study in OSDi and checks that [JaDES](https://github.com/JaDES-ULL/JaDES), which generates models from OSDi, reproduces its results. Unlike the tests, which check one feature at a time with values computed by hand, an example checks a whole model against what its authors published.

Each folder has:

- the ontology of the example, named as its folder (`<case>/<case>.ttl`), which imports OSDi. Its IRI is `https://w3id.org/ontologies-ULL/OSDi/examples/<case>` (the latest version) and its version IRI, `https://w3id.org/ontologies-ULL/OSDi/<X.Y>/examples/<case>`. With a text/html request, these IRIs lead to the folder of the example in GitHub; otherwise, to its Turtle file;
- `catalog-v001.xml`, which resolves the import of OSDi with the copy at the root of the repository (e.g., in Protégé);
- a `README.md` with the citation, the decisions of representation, the assumptions of the article made explicit and the known differences with the published results;
- `expected-results.json`, with the expected values. Each value states its source: `published` (with its tolerance and where it appears in the article) or `hand` (computed by hand from the model, with a relative tolerance of 1e-8).

The examples are kept in JaDES (`jades-hta/examples/`) and copied unchanged to the repository of OSDi (`examples/`). Run the validation with `mvn -pl jades-hta -am test -Pvalidation` from the root of JaDES. It writes a report with the expected value, the value of JaDES and the difference of each example to `jades-hta/target/validation/report.md`. To generate the Excel of an example outside the tests:

```bash
java -cp <classpath> es.ull.simulation.hta.osdi.OSDiMain genExcel --osdiPath jades-hta/examples/evans1997-migraine/evans1997-migraine.ttl --osdiExperiment EVANS_Experiment --excelPath evans.xlsm
```

| Example | Reference | Health problem | Validated model types | Parts of OSDi it exercises | Status |
| --- | --- | --- | --- | --- | --- |
| [evans1997-migraine](evans1997-migraine/README.md) | Evans KW et al. *PharmacoEconomics*. 1997;12(5):565-577 | Migraine attack: oral sumatriptan versus caffeine/ergotamine | Decision tree | Acute manifestation as the target, with a duration and a one-time QALY loss; strategy replacements; strategy outcomes with an evaluation time, resolution and effects that cancel or replace the loss of the episode; a rule of alternative strategies with a null option (OSDi 1.4); relapse after the response; a calculated probability and an effect whose magnitude is a risk difference; time horizon of 48 hours; costs in Canadian dollars of 1995 | Reproduces the costs per arm and the incremental cost and utility of the article; ICER 29 363 vs. 29 366 CAD/QALY (the article uses another cost of the emergency department in one arm) |
| [coco2007-otitis](coco2007-otitis/README.md) | Coco AS. *Ann Fam Med*. 2007;5(1):29-38 | Acute otitis media in children: watchful waiting, delayed prescription, and routine amoxicillin for 5 or 7 to 10 days | Decision tree (pending) | Acute manifestation as the target, nonattendance as an outcome of each policy, strategy outcomes and resolution, evaluation time, adverse events of antibiotics, an odds ratio as the magnitude of an effect, a probability that replaces a risk, a complication through a `Pathway`, QALY losses and costs as calculated parameters, four arms | Represented; not yet generated with JaDES |
