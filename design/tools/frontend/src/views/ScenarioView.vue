<script setup>
import { onMounted, ref, watch } from "vue";
import { RouterLink } from "vue-router";
import ExcludedResources from "@/components/ExcludedResources.vue";
import ReachabilityGraph from "@/components/ReachabilityGraph.vue";
import ResourceSearch from "@/components/ResourceSearch.vue";
import StartingResources from "@/components/StartingResources.vue";
import {
    addStartingResource,
    excludeResource,
    getScenario,
    includeResource,
    removeStartingResource,
    updateStartingResource
} from "@/api/scenarios";

const props = defineProps({
    scenarioId: { type: String, required: true }
});

const snapshot = ref(null);
const loading = ref(true);
const error = ref("");
const refreshKey = ref(0);

async function loadScenario() {
    loading.value = true;
    error.value = "";
    snapshot.value = null;
    try {
        snapshot.value = await getScenario(props.scenarioId);
    } catch (requestError) {
        error.value = requestError.message;
    } finally {
        loading.value = false;
    }
}

async function updateScenario(update) {
    error.value = "";
    try {
        snapshot.value = await update();
        refreshKey.value++;
    } catch (requestError) {
        error.value = requestError.message;
    }
}

function showError(message) {
    error.value = message;
}

onMounted(loadScenario);
watch(() => props.scenarioId, loadScenario);
</script>

<template>
    <p v-if="loading" class="muted">Loading scenario…</p>
    <div v-if="error" class="inconsistencies" role="alert">{{ error }}</div>

    <section v-if="snapshot" class="scenario-panel">
        <RouterLink :to="{ name: 'scenarios' }">All scenarios</RouterLink>
        <h2>{{ snapshot.name }}</h2>
        <p class="muted">Scenario ID: {{ snapshot.id }}</p>

        <section v-if="snapshot.inconsistencies.length" class="inconsistencies">
            <h2>Scenario inconsistencies</h2>
            <p>
                Excluded resources cannot also be starting resources. Resolve these settings;
                excluded resources are omitted from progression.
            </p>
            <p v-for="message in snapshot.inconsistencies" :key="message">{{ message }}</p>
        </section>

        <div class="summary">
            <span>{{ snapshot.startingResourceCount }} starting resources</span>
            <span>{{ snapshot.reachableCount }} reachable</span>
            <span>{{ snapshot.infinitelyReachableCount }} infinitely reachable</span>
            <span>{{ snapshot.unreachableCount }} unreachable</span>
            <span>{{ snapshot.excludedResourceCount }} excluded</span>
        </div>

        <div class="workspace">
            <section class="controls">
                <h2>Starting resources</h2>
                <p>Add or remove resources; the graph updates with every change.</p>
                <ResourceSearch
                    :scenario-id="scenarioId"
                    mode="starting"
                    :refresh-key="refreshKey"
                    @add="(resourceId, infinite) => updateScenario(
                        () => addStartingResource(scenarioId, resourceId, infinite)
                    )"
                    @error="showError"
                />
                <StartingResources
                    :scenario-id="scenarioId"
                    :resources="snapshot.startingResources"
                    :total="snapshot.startingResourceCount"
                    :refresh-key="refreshKey"
                    @set-infinite="(resourceId, infinite) => updateScenario(
                        () => updateStartingResource(scenarioId, resourceId, infinite)
                    )"
                    @remove="resourceId => updateScenario(
                        () => removeStartingResource(scenarioId, resourceId)
                    )"
                    @error="showError"
                />

                <section class="excluded-controls">
                    <h2>Excluded from progression</h2>
                    <p>Excluded resources are omitted from the graph and reachability lists.</p>
                    <ResourceSearch
                        :scenario-id="scenarioId"
                        mode="exclusion"
                        :refresh-key="refreshKey"
                        @exclude="resourceId => updateScenario(
                            () => excludeResource(scenarioId, resourceId)
                        )"
                        @error="showError"
                    />
                    <ExcludedResources
                        :scenario-id="scenarioId"
                        :resources="snapshot.excludedResources"
                        :total="snapshot.excludedResourceCount"
                        :refresh-key="refreshKey"
                        @include="resourceId => updateScenario(
                            () => includeResource(scenarioId, resourceId)
                        )"
                        @error="showError"
                    />
                </section>
            </section>

            <section class="graph-panel">
                <h2>Reachability graph</h2>
                <p>
                    Green nodes are reachable or available; gray nodes are blocked. Blue outlines
                    mark resources infinitely reachable from infinite starts. Input and requirement
                    groups allow alternatives within a group, but all groups are required. Click a
                    resource to re-center; Reset focus returns to the scenario's default resource.
                    The graph limits context to 40 adjacent processes.
                </p>
                <ReachabilityGraph
                    :scenario-id="scenarioId"
                    :graph="snapshot.graph"
                    @update:graph="snapshot.graph = $event"
                    @error="showError"
                />
            </section>
        </div>

        <div class="resource-lists">
            <details>
                <summary>Reachable resources ({{ snapshot.reachableCount }})</summary>
                <ul>
                    <li v-for="resourceId in snapshot.reachableResources" :key="resourceId">
                        {{ resourceId }}
                    </li>
                </ul>
                <p v-if="snapshot.reachableCount > snapshot.reachableResources.length" class="muted">
                    Showing {{ snapshot.reachableResources.length }} of {{ snapshot.reachableCount }};
                    use resource search to inspect more.
                </p>
            </details>
            <details>
                <summary>Unreachable resources ({{ snapshot.unreachableCount }})</summary>
                <ul>
                    <li v-for="resourceId in snapshot.unreachableResources" :key="resourceId">
                        {{ resourceId }}
                    </li>
                </ul>
                <p v-if="snapshot.unreachableCount > snapshot.unreachableResources.length" class="muted">
                    Showing {{ snapshot.unreachableResources.length }} of {{ snapshot.unreachableCount }};
                    use resource search to inspect more.
                </p>
            </details>
        </div>
    </section>
</template>
