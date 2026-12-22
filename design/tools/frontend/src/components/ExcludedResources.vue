<script setup>
import { computed, onBeforeUnmount, ref, watch } from "vue";
import { searchExcludedResources } from "@/api/scenarios";

const props = defineProps({
    scenarioId: { type: String, required: true },
    resources: { type: Array, required: true },
    total: { type: Number, required: true },
    refreshKey: { type: Number, default: 0 }
});
const emit = defineEmits(["include", "error"]);
const query = ref("");
const results = ref([]);
const displayedResources = computed(() => query.value.trim() ? results.value : props.resources);
let timer;
let requestVersion = 0;

function search() {
    clearTimeout(timer);
    const version = ++requestVersion;
    if (!query.value.trim()) {
        results.value = [];
        return;
    }
    timer = setTimeout(async () => {
        try {
            const nextResults = await searchExcludedResources(props.scenarioId, query.value);
            if (version === requestVersion) {
                results.value = nextResults;
            }
        } catch (error) {
            emit("error", error.message);
        }
    }, 250);
}

watch(() => props.refreshKey, () => {
    if (query.value.trim()) {
        search();
    }
});

onBeforeUnmount(() => clearTimeout(timer));
</script>

<template>
    <input
        v-model="query"
        type="search"
        class="search-input"
        placeholder="Search excluded resources"
        autocomplete="off"
        @input="search"
    >
    <p v-if="!query.trim() && total > resources.length" class="muted">
        Showing {{ resources.length }} of {{ total }}; search to manage other exclusions.
    </p>
    <div class="search-results">
        <p v-if="displayedResources.length === 0" class="muted">No resources are excluded.</p>
        <ul v-else class="excluded-resources">
            <li v-for="resourceId in displayedResources" :key="resourceId" class="excluded-resource">
                <span>{{ resourceId }}</span>
                <button type="button" @click="emit('include', resourceId)">Include</button>
            </li>
        </ul>
    </div>
</template>
