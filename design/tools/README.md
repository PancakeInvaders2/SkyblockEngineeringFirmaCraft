# Java design tools

The Java tools import the extracted mod data into the design database, calculate
resource reachability, and provide a local Vue web app for editing scenario
starting resources through a Spring JSON API. The importer models whether resources and capabilities can
be obtained; it is not a full simulation of recipe quantities, item state, loot
probabilities, or runtime conditions.

## Data flow

`GameDataLoader` reads these classpath directories under
`src/main/resources/extracted_json_data`:

- `recipes/`
- `loot_tables/`
- `tags/item/`
- `tags/fluid/`

`DataImportApplication` parses recipes and loot tables into `ParsedProcess` values,
collects their resources, creates persisted processes, links apparatus processes to
technologies, then replaces the imported database data. `DataImporter` runs this
replacement in a transaction. On subsequent imports it snapshots each scenario's
starting resources (including infinite flags) and progression exclusions, rebuilds
the graph, then restores those links only for resources present in the new import.
Links to removed resources are discarded; scenario choices for retained resources
survive. The initial import still assigns the default `vanilla_tfc` starting
resources. Newly imported resources are not automatically added to existing
scenarios.

### Keeping imported data aligned with KubeJS

The importer reads the checked-in `extracted_json_data` snapshot; it does not
execute KubeJS scripts. Runtime dumps are written to the test instance's
`kubejs/debug` directory, which is intentionally excluded from Packwiz. The
`zz_dump_loot_tables.js` and `zz_dump_recipes.js` scripts are named to run after
the corresponding data-modifying scripts (KubeJS loads server scripts in
alphabetical order), so their outputs reflect those changes. Keep any future
loot-table or recipe modifications ordered before these dump scripts.

After starting the test world or reloading server scripts, preview the generated
data changes only after the KubeJS log reports completion for the loot tables,
recipes, item tags, and fluid tags (`[LootDump] Finished writing
post-modification loot tables`, `[RecipeDump] Wrote ...`, `[TagDump] Wrote ...`,
and `[FluidTagDump] Wrote ...`):

```bash
python3 modpack/tools/sync-design-data.py
```

The command validates all JSON and reports additions, updates, and removals
without changing files. To update the checked-in importer snapshot after
reviewing the preview, run:

```bash
python3 modpack/tools/sync-design-data.py --apply
```

The sync mirrors the four generated trees: loot tables, recipes, item tags, and
fluid tags. It does not import data into PostgreSQL. Running
`DataImportApplication` afterward replaces the imported graph while preserving
scenario starting resources and exclusions for resource IDs that remain present.

`ReachabilityTesterApplication` runs reachability from the command line.
`ScenarioBuilderApplication` serves a local Vue UI for selecting existing
scenarios, adding/removing their starting resources, marking those resources
finite or infinite, and managing progression exclusions. Its `/api/scenarios`
endpoints return JSON for scenario snapshots, searches, graph data, and edits.
The graph colors reachable resources and technologies green
and blocked nodes gray, with nearby process and requirement-group context.

Run the web UI from `design/tools`:

```bash
mvn spring-boot:run \
  -Dspring-boot.run.main-class=com.pancake.tfc.skyblock.design.scenariobuilder.ScenarioBuilderApplication
```

Maven builds the Vue frontend with Vite before packaging it into Spring Boot.
For frontend development with Vite's fast refresh, start the Spring application
as above, then in another terminal run:

```bash
cd design/tools/frontend
npm ci
npm run dev
```

Open the Vite URL it prints (normally <http://localhost:5173>). Its `/api`
requests proxy to the Spring server on port 8080.

The frontend lives in `frontend/src`: `views` are routed pages, `components`
are reusable UI pieces, and `api/scenarios.js` contains the JSON requests.
Each `.vue` file is a Vue single-file component with its template, JavaScript,
and optional styles together. `router.js` maps browser URLs to page components.
Open <http://localhost:8080> for the production-built frontend. The Spring
server binds to `127.0.0.1`; it edits the
configured database's `scenario_resource` rows directly. The reachability
calculation honors OR alternatives within each process-input or
technology-requirement group and requires every group to have a reachable
resource. Zero-input source processes remain valid.
The imported resource/process/technology graph is cached in memory on first use;
restart the web application after running the importer to load refreshed data.

## Scenario-builder decisions

- The first version edits existing scenarios only; it does not create or delete
  scenarios. Starting-resource changes are persisted directly to the selected
  scenario's `scenario_resource` rows.
- Scenario exclusions are stored separately in `scenario_resource_exclusion`.
  Excluded resources do not seed reachability, are not produced by processes,
  and are omitted from the graph and reachable/unreachable lists. Their inputs
  and technology requirements therefore count as unavailable, while other OR
  alternatives in the same requirement group remain usable. Exclusions have a
  separate management list so they can be restored. An excluded resource that
  is also configured as a starting resource is reported as an inconsistency;
  neither setting is silently changed.
- A starting resource marked **infinite** seeds a separate reachability pass.
  Resources produced from those seeds through available processes are considered
  infinitely reachable. Process technologies are determined by ordinary
  reachability, so a technology can remain available even when its unlocking
  resources are finite. This models renewable access, not production quantities.
- The graph is a focused neighborhood around one resource rather than the entire
  database graph. It includes at most 40 adjacent processes and shows the total
  adjacent-process count; resource search returns at most 40 matches, and the
  starting-resource and reachable/unreachable lists show at most 100 entries
  each. These limits keep page responses manageable. Clicking a resource
  re-centers the graph; **Reset focus** returns to the scenario's default
  resource.
- The UI binds to localhost and edits the configured database. It is intended as
  a local design tool, not a multi-user or public-facing application.
- Scenario-builder code is organized by responsibility: `web` handles JSON API
  routes and serves the Vue app shell, `application` owns scenario use cases and
  page data, and `graph` projects the model into graph elements. The frontend is
  served from `src/main/resources/static` and loads Vue and Cytoscape from WebJars.

Apply the scenario-exclusion schema change through the usual Liquibase workflow
before starting the updated application.

## Modeling conventions

- `ProcessType` values correspond to exact recipe type IDs. Add types as the
  extracted data requires them; do not introduce catch-all `MOD_RECIPE` or generic
  apparatus types. `ProcessSubtype` distinguishes meaningful variants such as
  crafting grid size, temperature, or tier.
- `ParsedProcess.inputGroups` uses **AND between groups** and **OR within a group**.
  Keep interchangeable ingredients in one group; separate simultaneously required
  ingredients into separate groups.
- Zero-input processes are valid sources, such as custom rainwater collection.
- Model resource reachability, not item quantities or state. The parsers ignore
  counts, item components/traits, and other metadata that do not change resource
  identity. Loot-table parsers treat found item/tag references as possible outputs;
  they do not evaluate conditions or probabilities.
- Every apparatus process type needs its actual apparatus technology. For a simple
  craftable machine, use its crafted item resource; for a multiblock, use the
  structure's required component resources. Verify IDs against extracted recipes,
  tags, and (where needed) the mod's registration or structure data. Several recipe
  types for one physical apparatus may share that apparatus's technology.
- Technology requirement groups follow the same alternative pattern: each separate
  multiblock component is required, while alternatives for one apparatus belong in
  one group. Missing requirement resources should fail explicitly rather than
  silently weakening a technology.
- Recipe type IDs are not necessarily apparatus item IDs. For example, Oritech
  centrifuge recipes use type `oritech:centrifuge`, while the crafted machine
  resource is `oritech:centrifuge_block`.
- Create is curated out of gameplay by
  `modpack/kubejs/server_scripts/create_mod_curation.js`. The importer skips
  Create-owned recipes and recipes whose type is `create:*`, including cross-mod
  compatibility recipes using Create process types. Do not reintroduce those
  processes unless the pack's curation changes.
- `TagUtils` resolves the requested tag first, then checks the other `tfc`/`c`
  namespace for a tag with the same name. An unresolved tag is not an empty
  ingredient: `RecipeImporter` logs and skips that recipe, so check warnings when
  reviewing import counts.

## Supporting new extracted data

1. Inspect the extracted JSON and tags to confirm the recipe shape, item IDs, and
   ingredient semantics. Do not infer machine item IDs from recipe type IDs.
2. Add the exact recipe type to `ProcessType`. Route it through the generic parser
   only when its JSON fields fit that parser's path-based rules; otherwise add
   explicit parsing logic.
3. Add focused parser/importer tests for the newly supported shape. Keep unsupported
   data and missing tags visible through explicit errors or warnings; do not
   silently fabricate inputs or outputs.
4. If the process uses an apparatus, add its specific technology mapping using
   source-backed obtainable item or structure-component IDs.
5. Run the focused tests, then run the importer and inspect its resource/process
   counts, warnings, and first failing type or resource.

## Running and validating

Apply the database schema first, following the commands in
[`design/README.md`](../README.md). Run commands from the indicated directory:

```bash
# From design/tools: run the importer.
mvn spring-boot:run \
  -Dspring-boot.run.main-class=com.pancake.tfc.skyblock.design.dataimport.DataImportApplication

# From design/tools: focused parser/importer tests.
mvn -Dtest=RcpParserTest,RecipeImporterTest test

# From design/tools: calculate reachability after importing.
mvn spring-boot:run \
  -Dspring-boot.run.main-class=com.pancake.tfc.skyblock.design.reachability.ReachabilityTesterApplication
```

The packaged executable JAR starts `ScenarioBuilderApplication`. The explicit
main-class option on the importer and reachability commands is still required
because the Maven module contains multiple applications. Check the `java.version`
in `pom.xml` rather than assuming the Minecraft mod-development Java version also
applies to these tools.

**Database caution:** importing replaces resource/process/technology data. On
subsequent imports, scenario starting-resource links and progression exclusions
are restored for resource IDs that remain in the imported data; links to removed
resources are dropped. The first import seeds the `vanilla_tfc` starting resources.
Verify the connection target before running it.

The Java evaluator compares resource IDs and honors the AND-between-groups,
OR-within-a-group semantics for both process inputs and technology requirements.
