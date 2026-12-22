<script setup>
import { onBeforeUnmount, ref, watch } from "vue";
import { searchExclusionCandidates, searchResources } from "@/api/scenarios";

const props = defineProps({
    scenarioId: { type: String, required: true },
    mode: { type: String, required: true },
    refreshKey: { type: Number, default: 0 }
});
const emit = defineEmits(["add", "exclude", "error"]);

const query = ref("");
const results = ref([]);
const infiniteByResource = ref({});
let timer;
let requestVersion = 0;

async function search() {
    clearTimeout(timer);
    const version = ++requestVersion;
    if (!query.value.trim()) {
        results.value = [];
        return;
    }
    timer = setTimeout(async () => {
        try {
            const searchMethod = props.mode === "starting"
                ? searchResources
                : searchExclusionCandidates;
            const nextResults = await searchMethod(props.scenarioId, query.value);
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
        :placeholder="mode === 'starting' ? 'Search resource IDs' : 'Search resources to exclude'"
        autocomplete="off"
        @input="search"
    >
    <div class="search-results">
        <p v-if="!query.trim()" class="muted">Type part of a resource ID to search.</p>
        <p v-else-if="results.length === 0" class="muted">
            {{ mode === "starting" ? "No available resources match that search." : "No resources match that search." }}
        </p>
        <div v-for="resourceId in results" :key="resourceId" class="search-result">
            <span>{{ resourceId }}</span>
            <template v-if="mode === 'starting'">
                <label>
                    <input v-model="infiniteByResource[resourceId]" type="checkbox">
                    Infinite
                </label>
                <button type="button" @click="emit('add', resourceId, Boolean(infiniteByResource[resourceId]))">
                    Add
                </button>
            </template>
            <button v-else type="button" @click="emit('exclude', resourceId)">Exclude</button>
        </div>
    </div>
</template>
