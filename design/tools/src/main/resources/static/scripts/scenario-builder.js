(() => {
    const app = Vue.createApp({
        data() {
            const route = window.location.pathname.match(/^\/scenarios\/(.+)$/);
            return {
                scenarios: [],
                scenarioId: route ? decodeURIComponent(route[1]) : null,
                snapshot: null,
                loading: false,
                error: null,
                resourceQuery: "",
                resourceResults: [],
                startingResourceQuery: "",
                startingResourceResults: [],
                exclusionQuery: "",
                exclusionCandidates: [],
                excludedResourceQuery: "",
                excludedResourceResults: [],
                infiniteSelections: {},
                graphSelection: "",
                searchTimers: {},
                searchVersions: {},
                graph: null
            };
        },
        computed: {
            displayedStartingResources() {
                return this.startingResourceQuery.trim()
                    ? this.startingResourceResults
                    : this.snapshot?.startingResources ?? [];
            },
            displayedExcludedResources() {
                return this.excludedResourceQuery.trim()
                    ? this.excludedResourceResults
                    : this.snapshot?.excludedResources ?? [];
            }
        },
        watch: {
            "snapshot.graph": {
                deep: true,
                handler() {
                    this.$nextTick(() => this.renderGraph());
                }
            }
        },
        async mounted() {
            window.addEventListener("popstate", this.handlePopState);
            await this.load();
        },
        beforeUnmount() {
            window.removeEventListener("popstate", this.handlePopState);
            Object.values(this.searchTimers).forEach(clearTimeout);
            this.graph?.destroy();
        },
        methods: {
            async request(path, options = {}) {
                const response = await fetch(path, {
                    ...options,
                    headers: {
                        ...(options.body ? { "Content-Type": "application/json" } : {}),
                        ...options.headers
                    }
                });
                const body = response.headers.get("content-type")?.includes("application/json")
                    ? await response.json()
                    : null;
                if (!response.ok) {
                    throw new Error(body?.message || response.statusText);
                }
                return body;
            },
            async load() {
                this.loading = true;
                this.error = null;
                try {
                    this.scenarios = await this.request("/api/scenarios");
                    if (this.scenarioId) {
                        await this.loadScenario();
                    }
                } catch (error) {
                    this.error = error.message;
                } finally {
                    this.loading = false;
                }
            },
            async loadScenario() {
                this.loading = true;
                this.error = null;
                try {
                    this.snapshot = await this.request(
                        `/api/scenarios/${encodeURIComponent(this.scenarioId)}`
                    );
                    this.graphSelection = this.graphSummary(this.snapshot.graph);
                } catch (error) {
                    this.snapshot = null;
                    this.error = error.message;
                } finally {
                    this.loading = false;
                }
            },
            selectScenario(scenarioId) {
                this.scenarioId = scenarioId;
                this.snapshot = null;
                this.graph?.destroy();
                this.graph = null;
                window.history.pushState(
                    {},
                    "",
                    `/scenarios/${encodeURIComponent(scenarioId)}`
                );
                this.resetSearches();
                this.loadScenario();
            },
            showScenarios() {
                this.scenarioId = null;
                this.snapshot = null;
                this.graph?.destroy();
                this.graph = null;
                window.history.pushState({}, "", "/");
            },
            handlePopState() {
                const route = window.location.pathname.match(/^\/scenarios\/(.+)$/);
                this.scenarioId = route ? decodeURIComponent(route[1]) : null;
                this.snapshot = null;
                this.graph?.destroy();
                this.graph = null;
                this.resetSearches();
                if (this.scenarioId) {
                    this.loadScenario();
                }
            },
            resetSearches() {
                Object.values(this.searchTimers).forEach(clearTimeout);
                this.searchVersions = Object.fromEntries(
                    Object.entries(this.searchVersions).map(([key, version]) => [key, version + 1])
                );
                this.resourceQuery = "";
                this.resourceResults = [];
                this.startingResourceQuery = "";
                this.startingResourceResults = [];
                this.exclusionQuery = "";
                this.exclusionCandidates = [];
                this.excludedResourceQuery = "";
                this.excludedResourceResults = [];
                this.infiniteSelections = {};
            },
            search(key, endpoint, query, resultProperty) {
                clearTimeout(this.searchTimers[key]);
                const version = (this.searchVersions[key] ?? 0) + 1;
                this.searchVersions[key] = version;
                if (!query.trim()) {
                    this[resultProperty] = [];
                    return;
                }
                this.searchTimers[key] = setTimeout(async () => {
                    const url = `/api/scenarios/${encodeURIComponent(this.scenarioId)}`
                        + `/${endpoint}?q=${encodeURIComponent(query)}`;
                    try {
                        const results = await this.request(url);
                        if (this.searchVersions[key] === version) {
                            this[resultProperty] = results;
                        }
                    } catch (error) {
                        this.error = error.message;
                    }
                }, 250);
            },
            searchResources() {
                this.search("resources", "resource-search", this.resourceQuery, "resourceResults");
            },
            searchStartingResources() {
                this.search(
                    "starting",
                    "starting-resource-search",
                    this.startingResourceQuery,
                    "startingResourceResults"
                );
            },
            searchExclusionCandidates() {
                this.search(
                    "exclusionCandidates",
                    "exclusion-search",
                    this.exclusionQuery,
                    "exclusionCandidates"
                );
            },
            searchExcludedResources() {
                this.search(
                    "excluded",
                    "excluded-resource-search",
                    this.excludedResourceQuery,
                    "excludedResourceResults"
                );
            },
            async mutate(path, method, payload) {
                this.error = null;
                try {
                    this.snapshot = await this.request(path, {
                        method,
                        ...(payload ? { body: JSON.stringify(payload) } : {})
                    });
                    this.graphSelection = this.graphSummary(this.snapshot.graph);
                } catch (error) {
                    this.error = error.message;
                    return false;
                }
                return true;
            },
            scenarioPath(suffix) {
                return `/api/scenarios/${encodeURIComponent(this.scenarioId)}${suffix}`;
            },
            async refreshSearches(...searches) {
                await Promise.all(searches.map(search => search.call(this)));
            },
            async addResource(resourceId) {
                const succeeded = await this.mutate(this.scenarioPath("/resources"), "POST", {
                    resourceId,
                    infinite: Boolean(this.infiniteSelections[resourceId])
                });
                if (succeeded) {
                    await this.refreshSearches(
                        this.searchResources,
                        this.searchStartingResources
                    );
                }
            },
            async setInfinite(resourceId, infinite) {
                const succeeded = await this.mutate(
                    this.scenarioPath("/resources/infinite"),
                    "POST",
                    { resourceId, infinite }
                );
                if (succeeded) {
                    await this.refreshSearches(this.searchStartingResources);
                }
            },
            async removeResource(resourceId) {
                const succeeded = await this.mutate(
                    `${this.scenarioPath("/resources")}?resourceId=${encodeURIComponent(resourceId)}`,
                    "DELETE"
                );
                if (succeeded) {
                    await this.refreshSearches(
                        this.searchResources,
                        this.searchStartingResources
                    );
                }
            },
            async excludeResource(resourceId) {
                const succeeded = await this.mutate(
                    this.scenarioPath("/exclusions"),
                    "POST",
                    { resourceId }
                );
                if (succeeded) {
                    await this.refreshSearches(
                        this.searchExclusionCandidates,
                        this.searchExcludedResources
                    );
                }
            },
            async includeResource(resourceId) {
                const succeeded = await this.mutate(
                    `${this.scenarioPath("/exclusions")}?resourceId=${encodeURIComponent(resourceId)}`,
                    "DELETE"
                );
                if (succeeded) {
                    await this.refreshSearches(
                        this.searchExclusionCandidates,
                        this.searchExcludedResources
                    );
                }
            },
            graphSummary(graph) {
                const processCount = graph.adjacentProcessCount === graph.displayedProcessCount
                    ? `Showing all ${graph.displayedProcessCount} adjacent processes.`
                    : `Showing ${graph.displayedProcessCount} of ${graph.adjacentProcessCount} adjacent processes.`;
                return `${processCount} Focus: ${graph.focusResourceId ?? "none"}`;
            },
            async focusGraph(resourceId) {
                if (resourceId === this.snapshot.graph.focusResourceId) {
                    return;
                }
                try {
                    const url = `${this.scenarioPath("/graph")}?focusId=${encodeURIComponent(resourceId)}`;
                    this.snapshot.graph = await this.request(url);
                    this.graphSelection = this.graphSummary(this.snapshot.graph);
                } catch (error) {
                    this.error = error.message;
                }
            },
            async resetGraphFocus() {
                try {
                    this.snapshot.graph = await this.request(this.scenarioPath("/graph"));
                    this.graphSelection = this.graphSummary(this.snapshot.graph);
                } catch (error) {
                    this.error = error.message;
                }
            },
            renderGraph() {
                const container = document.getElementById("scenario-graph");
                if (!container || !this.snapshot || typeof cytoscape === "undefined") {
                    return;
                }
                this.graph?.destroy();
                const graphData = this.snapshot.graph;
                this.graph = Vue.markRaw(cytoscape({
                    container,
                    elements: graphData.elements,
                    minZoom: 0.08,
                    maxZoom: 3,
                    wheelSensitivity: 0.18,
                    style: [
                        {
                            selector: "node",
                            style: {
                                label: "data(label)",
                                "font-size": 10,
                                color: "#24292f",
                                "text-wrap": "wrap",
                                "text-max-width": 130,
                                "text-valign": "center",
                                "text-halign": "center",
                                "background-color": "#d0d7de",
                                "border-width": 1,
                                "border-color": "#57606a",
                                width: "label",
                                height: "label",
                                padding: "9px"
                            }
                        },
                        { selector: "node.resource", style: { shape: "round-rectangle" } },
                        { selector: "node.process", style: { shape: "diamond" } },
                        { selector: "node.technology", style: { shape: "hexagon" } },
                        {
                            selector: "node.reachable, node.available",
                            style: {
                                "background-color": "#1a7f37",
                                color: "#ffffff",
                                "border-color": "#116329"
                            }
                        },
                        {
                            selector: "node.blocked",
                            style: {
                                "background-color": "#afb8c1",
                                color: "#24292f",
                                "border-color": "#6e7781"
                            }
                        },
                        {
                            selector: "node.starting",
                            style: { "border-width": 4, "border-color": "#bf8700" }
                        },
                        {
                            selector: "node.infinite",
                            style: {
                                "border-width": 3,
                                "border-color": "#0969da",
                                "border-style": "dashed"
                            }
                        },
                        {
                            selector: "edge",
                            style: {
                                label: "data(label)",
                                "font-size": 7,
                                "text-rotation": "autorotate",
                                "curve-style": "bezier",
                                "line-color": "#8c959f",
                                "target-arrow-color": "#8c959f",
                                "target-arrow-shape": "triangle",
                                width: 1
                            }
                        }
                    ],
                    layout: {
                        name: "cose",
                        animate: false,
                        fit: true,
                        padding: 28,
                        nodeRepulsion: 4500,
                        idealEdgeLength: 100
                    }
                }));
                this.graph.on("tap", "node", event => {
                    const node = event.target;
                    this.graphSelection = `${node.data("label")} — ${node.id()}`;
                });
                this.graph.on("tap", "node.resource", event => {
                    this.focusGraph(event.target.id().slice("resource:".length));
                });
            }
        }
    });

    app.mount("#app");
})();
