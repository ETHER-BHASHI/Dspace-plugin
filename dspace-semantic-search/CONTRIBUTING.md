# Contributing Upstream to DSpace

This module is structured to match the upstream [DSpace/DSpace](https://github.com/DSpace/DSpace) Maven layout so you can submit it cleanly as a Pull Request.

## 1. Copy Files Into Your DSpace Fork

```bash
git clone https://github.com/<your-username>/DSpace.git
cd DSpace
git checkout -b feat/semantic-discovery-faiss
cp -r /path/to/dspace-semantic-search/dspace-api/* dspace-api/
cp -r /path/to/dspace-semantic-search/dspace-server-webapp/* dspace-server-webapp/
cp -r /path/to/dspace-semantic-search/dspace/* dspace/
```

## 2. Verify Unit Tests & Checkstyle

Upstream DSpace PRs must pass unit tests and Maven Checkstyle checks:

```bash
mvn test -pl dspace-api -Dtest=HybridSemanticSearchServiceImplTest
mvn checkstyle:check -pl dspace-api,dspace-server-webapp
```

## 3. DSpace PR Checklist

- [x] Apache-2.0 DSpace license header on every Java, XML, and TypeScript file
- [x] Opt-in by default (`semantic.enabled = false` in `semantic-search.cfg`)
- [x] Preserves `ResourcePolicy` read permissions via Solr `read:(g0 OR ...)` ACL check
- [x] Graceful degradation when FAISS sidecar is offline (logs warning, never blocks `index-discovery`)
- [x] JUnit 5 + Mockito unit tests included (`HybridSemanticSearchServiceImplTest`)
