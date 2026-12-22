<script setup>
import cytoscape from "cytoscape";
import { computed, onBeforeUnmount, onMounted, ref, watch } from "vue";
import { getScenarioGraph } from "@/api/scenarios";

const props = defineProps({
    scenarioId: { type: String, required: true },
    graph: { type: Object, required: true }
});
const emit = defineEmits(["update:graph", "error"]);
const container = ref(null);
const selection = ref("");
let cy;

const processSummary = computed(() => {
    const { adjacentProcessCount, displayedProcessCount, focusResourceId } = props.graph;
    const processes = adjacentProcessCount === displayedProcessCount
        ? `Showing all ${displayedProcessCount} adjacent processes.`
        : `Showing ${displayedProcessCount} of ${adjacentProcessCount} adjacent processes.`;
    return `${processes} Focus: ${focusResourceId ?? "none"}`;
});

async function focus(resourceId) {
    if (resourceId === props.graph.focusResourceId) {
        return;
    }
    try {
        emit("update:graph", await getScenarioGraph(props.scenarioId, resourceId));
    } catch (error) {
        emit("error", error.message);
    }
}

async function resetFocus() {
    try {
        emit("update:graph", await getScenarioGraph(props.scenarioId));
    } catch (error) {
        emit("error", error.message);
    }
}

function renderGraph() {
    if (!container.value) {
        return;
    }
    cy?.destroy();
    cy = cytoscape({
        container: container.value,
        elements: props.graph.elements,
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
            { selector: "node.starting", style: { "border-width": 4, "border-color": "#bf8700" } },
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
    cy.on("tap", "node", event => {
        const node = event.target;
        selection.value = `${node.data("label")} — ${node.id()}`;
    });
    cy.on("tap", "node.resource", event => {
        focus(event.target.id().slice("resource:".length));
    });
    selection.value = processSummary.value;
}

onMounted(renderGraph);
watch(() => props.graph, renderGraph, { deep: true });
onBeforeUnmount(() => cy?.destroy());
</script>

<template>
    <div>
        <div ref="container" id="scenario-graph"></div>
        <div id="graph-selection" class="muted">{{ selection }}</div>
        <button type="button" class="reset-focus" @click="resetFocus">Reset focus</button>
    </div>
</template>
