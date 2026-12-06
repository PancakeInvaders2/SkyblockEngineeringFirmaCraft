(() => {
    function renderScenarioGraph() {
        const container = document.getElementById("scenario-graph-container");
        const canvas = document.getElementById("scenario-graph");
        const payload = container?.querySelector('script[type="application/json"]');
        if (!container || !canvas || !payload || typeof cytoscape === "undefined") {
            return;
        }

        if (canvas._cy) {
            canvas._cy.destroy();
        }

        const graph = JSON.parse(payload.textContent);
        canvas._cy = cytoscape({
            container: canvas,
            elements: graph.elements,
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
                {
                    selector: "node.resource",
                    style: { shape: "round-rectangle" }
                },
                {
                    selector: "node.process",
                    style: { shape: "diamond" }
                },
                {
                    selector: "node.technology",
                    style: { shape: "hexagon" }
                },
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
                    style: {
                        "border-width": 4,
                        "border-color": "#bf8700"
                    }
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
        });

        canvas._cy.on("tap", "node", event => {
            const node = event.target;
            const selection = document.getElementById("graph-selection");
            if (selection) {
                selection.textContent = `${node.data("label")} — ${node.id()}`;
            }
        });

        canvas._cy.on("tap", "node.resource", event => {
            const resourceId = event.target.id().slice("resource:".length);
            if (resourceId === graph.focusResourceId) {
                return;
            }
            const scenarioId = container.dataset.scenarioId;
            const target = document.getElementById("scenario-graph-container");
            if (scenarioId && target && window.htmx) {
                const url = `/scenarios/${encodeURIComponent(scenarioId)}/graph`
                    + `?focusId=${encodeURIComponent(resourceId)}`;
                window.htmx.ajax("GET", url, { target, swap: "outerHTML" });
            }
        });
    }

    document.addEventListener("DOMContentLoaded", renderScenarioGraph);
    document.addEventListener("htmx:afterSettle", renderScenarioGraph);
})();
