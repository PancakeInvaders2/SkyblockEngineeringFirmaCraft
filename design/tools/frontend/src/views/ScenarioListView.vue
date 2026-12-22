<script setup>
import { onMounted, ref } from "vue";
import { RouterLink } from "vue-router";
import { getScenarios } from "@/api/scenarios";

const scenarios = ref([]);
const loading = ref(true);
const error = ref("");

onMounted(async () => {
    try {
        scenarios.value = await getScenarios();
    } catch (requestError) {
        error.value = requestError.message;
    } finally {
        loading.value = false;
    }
});
</script>

<template>
    <p v-if="loading" class="muted">Loading scenarios…</p>
    <div v-if="error" class="inconsistencies" role="alert">{{ error }}</div>
    <p v-if="!loading && scenarios.length === 0">No scenarios are present in the database.</p>
    <ul v-if="scenarios.length > 0" class="scenario-list">
        <li v-for="scenario in scenarios" :key="scenario.id">
            <RouterLink :to="{ name: 'scenario', params: { scenarioId: scenario.id } }">
                {{ scenario.name }}
            </RouterLink>
            <span class="muted"> ({{ scenario.id }})</span>
        </li>
    </ul>
</template>
