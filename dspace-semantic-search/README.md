# DSpace Semantic Search Plugin (Local FAISS + Hybrid RRF)

An open-source plugin for [DSpace](https://github.com/DSpace/DSpace) (8.x / 7.6) that adds conceptual semantic search and hybrid Reciprocal Rank Fusion (RRF) without requiring any external API keys.

## Architecture

- **`VectorIndexClient` (`dspace-api`)**: Provider-agnostic SPI for dense vector upsert, deletion, and similarity search.
- **`FaissVectorIndexClient` (`dspace-api`)**: Default local implementation calling the bundled FastAPI + FAISS (`IndexFlatIP` / `IndexHNSWFlat`) + `sentence-transformers/all-MiniLM-L6-v2` microservice.
- **`SemanticDiscoveryIndexPlugin` (`dspace-api`)**: Implements DSpace's `SolrServiceIndexPlugin` to sync archived `Item` metadata (`dc.title`, `dc.description.abstract`, `dc.subject`, `dc.contributor.author`) during `dspace index-discovery` and remove withdrawn items.
- **`HybridSemanticSearchServiceImpl` (`dspace-api`)**: Combines standard DSpace Discovery lexical results with FAISS vector hits via Reciprocal Rank Fusion while enforcing DSpace `ResourcePolicy` read permissions (`read:(g0 OR eUser OR gGroup)`).
- **`SemanticSearchRestController` (`dspace-server-webapp`)**: Exposes `GET /api/discover/semantic?query=...&mode=hybrid|semantic|lexical`.

## Quick Start

1. Start the local FAISS vector service:
   ```bash
   docker compose -f docker-compose.faiss.yml up -d
   ```
2. Copy the `dspace-api`, `dspace-server-webapp`, and `dspace/config` directories into your DSpace source tree.
3. Enable semantic search in `[dspace]/config/modules/semantic-search.cfg`:
   ```properties
   semantic.enabled = true
   ```
4. Build DSpace and run Discovery indexing:
   ```bash
   mvn -U clean package -Dmirage2.on=false
   [dspace]/bin/dspace index-discovery -b
   ```
5. Query the endpoint:
   ```bash
   curl "http://localhost:8080/server/api/discover/semantic?query=drought+yield+forecast&mode=hybrid"
   ```

## License

Apache License 2.0 — compatible with upstream DSpace (`http://www.dspace.org/license/`).
