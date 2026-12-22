<script setup>
import { computed, onBeforeUnmount, ref, watch } from "vue";
import { searchStartingResources } from "@/api/scenarios";

const props = defineProps({
    scenarioId: { type: String, required: true },
    resources: { type: Array, required: true },
    total: { type: Number, required: true },
    refreshKey: { type: Number, default: 0 }
});
const emit = defineEmits(["set-infinite", "remove", "error"]);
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
            const nextResults = await searchStartingResources(props.scenarioId, query.value);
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
        placeholder="Search starting resources"
        autocomplete="off"
        @input="search"
    >
    <p v-if="!query.trim() && total > resources.length" class="muted">
        Showing {{ resources.length }} of {{ total }}; search to manage other starting resources.
    </p>
    <div class="search-results">
        <p v-if="displayedResources.length === 0" class="muted">No starting resources match.</p>
        <ul v-else class="starting-resources">
            <li v-for="resource in displayedResources" :key="resource.resourceId" class="starting-resource">
                <span>{{ resource.resourceId }}</span>
                <label class="infinite-control">
                    <input
                        type="checkbox"
                        :checked="resource.infinite"
                        @change="emit('set-infinite', resource.resourceId, $event.target.checked)"
                    >
                    Infinite
                </label>
                <button
                    type="button"
                    class="remove-button"
                    @click="emit('remove', resource.resourceId)"
                >
                    Remove
                </button>
            </li>
        </ul>
    </div>
</template>
