# ADR-013: The OSDi repository is the reference; JaDES uses an identical copy of a published version

- **Date:** 2026-11-25
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

`jades-hta` reads OSDi from a local copy, `jades-hta/src/main/resources/es/ull/simulation/hta/osdi/ontology/OSDi.ttl`, and the ontology is published in its own repository (`ontologies-ULL/OSDi`) and resolved through w3id. During phases 2 to 18 of the OSDi 1.3 design, the ontology was changed in the copy of JaDES, which kept declaring version 1.2 without being it: the same version IRI meant two different files, and whoever used OSDi without JaDES saw something else.

## Decision

**Option A: OSDi is pinned to a published version.**

- The OSDi repository is the reference. `jades-hta/src/main/resources/es/ull/simulation/hta/osdi/ontology/OSDi.ttl` is an identical copy of a published version.
- **Changes to the ontology** are published in the OSDi repository: X.Y.Z if they are additive, X.(Y+1) if they change the meaning of something published.
- **Drafts.** If a phase of JaDES needs the ontology before publishing it, the copy becomes a draft with its own version (e.g., `owl:versionInfo "1.5-dev"`, `owl:versionIRI <…/OSDi/1.5>`), never that of a published version, and the imports of the test ontologies, the examples and their catalogs change at the same time.
- **Check.** `TestOSDiPublishedCopy` checks the header (version and a single `owl:priorVersion`), compares the SHA-256 fingerprint of the copy (with LF line endings) with the one recorded for its version in `PUBLISHED_SHA256`, and requires every test ontology and example to import the version of the copy. A draft skips the fingerprint. When a version is published, the fingerprint of the published file is recorded.
- **Publication.** In the OSDi repository, on a `release-X.Y` branch: `OSDi.ttl` copied unchanged from JaDES, `individuals/PBD.ttl` and `individuals/T1DM.ttl` (copies of the test ones), the examples of `examples/` and the `## OSDi X.Y` section of `CHANGELOG.md`. When it reaches `main`, `generate_doc.yml` generates the documentation (`docs/X.Y`), the `vX.Y` tag and the release. Each version is published with its own push, waiting for the workflow before the next one: it only runs on the last commit. w3id resolves the X.Y and X.Y.Z versions.
- **Order of adoption.** A new version is declared first in JaDES and then copied to the OSDi repository, so both copies are identical from the start. `OSDiWrapper.Builder.build` resolves locally the version that its copy declares, so JaDES does not need to wait for the publication.

## Consequences

**Positive:**
- Each version IRI means one single file, in JaDES and outside it.
- Any local edit of the copy is detected by a test.
- The examples published in the OSDi repository are the same that JaDES validates.

**Negative:**
- Changing the ontology and the code that reads it can no longer go in the same commit: the ontology needs a draft and, eventually, a publication.
- Publishing requires steps in three repositories (JaDES, OSDi and the w3id fork).

**Neutral:**
- The fingerprint is that of the `OSDi.ttl` at the root of the OSDi repository; the `ontology.ttl` that w3id serves is re-serialized by Widoco and has another one.

## Alternatives considered

1. **Option B, the copy of JaDES as the development of the next version:** the ontology would keep changing in `jades-hta`, and the OSDi repository would receive each version when published. Its advantage was that the ontology and the code that reads it change in the same commit. Rejected: the copy of JaDES would always be an unpublished version, the test ontologies and the examples would import a version that does not exist outside JaDES, and the transfer would depend on remembering to do it.

## References

- `docs/archive/osdi-1.3-transfer.md`, section 5 (decision) and "Pasos para publicar la 1.3"
- Commit `1ae15c2` (adoption of OSDi 1.3 before publishing it, `TestOSDiPublishedCopy`)
- Published versions: 1.3 (2026-11-26), 1.3.1 and 1.4 (2026-12-06)
