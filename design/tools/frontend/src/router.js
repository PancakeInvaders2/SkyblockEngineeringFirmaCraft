import { createRouter, createWebHistory } from "vue-router";
import ScenarioListView from "@/views/ScenarioListView.vue";
import ScenarioView from "@/views/ScenarioView.vue";

export default createRouter({
    history: createWebHistory(),
    routes: [
        { path: "/", name: "scenarios", component: ScenarioListView },
        {
            path: "/scenarios/:scenarioId",
            name: "scenario",
            component: ScenarioView,
            props: true
        }
    ]
});
