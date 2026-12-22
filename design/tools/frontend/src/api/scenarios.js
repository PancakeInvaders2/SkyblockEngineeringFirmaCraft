async function request(path, options = {}) {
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
}

function scenarioPath(scenarioId, suffix = "") {
    return `/api/scenarios/${encodeURIComponent(scenarioId)}${suffix}`;
}

export function getScenarios() {
    return request("/api/scenarios");
}

export function getScenario(scenarioId) {
    return request(scenarioPath(scenarioId));
}

export function searchResources(scenarioId, query) {
    return request(`${scenarioPath(scenarioId, "/resource-search")}?q=${encodeURIComponent(query)}`);
}

export function searchStartingResources(scenarioId, query) {
    return request(`${scenarioPath(scenarioId, "/starting-resource-search")}?q=${encodeURIComponent(query)}`);
}

export function searchExclusionCandidates(scenarioId, query) {
    return request(`${scenarioPath(scenarioId, "/exclusion-search")}?q=${encodeURIComponent(query)}`);
}

export function searchExcludedResources(scenarioId, query) {
    return request(`${scenarioPath(scenarioId, "/excluded-resource-search")}?q=${encodeURIComponent(query)}`);
}

export function addStartingResource(scenarioId, resourceId, infinite) {
    return request(scenarioPath(scenarioId, "/resources"), {
        method: "POST",
        body: JSON.stringify({ resourceId, infinite })
    });
}

export function updateStartingResource(scenarioId, resourceId, infinite) {
    return request(scenarioPath(scenarioId, "/resources/infinite"), {
        method: "POST",
        body: JSON.stringify({ resourceId, infinite })
    });
}

export function removeStartingResource(scenarioId, resourceId) {
    return request(
        `${scenarioPath(scenarioId, "/resources")}?resourceId=${encodeURIComponent(resourceId)}`,
        { method: "DELETE" }
    );
}

export function excludeResource(scenarioId, resourceId) {
    return request(scenarioPath(scenarioId, "/exclusions"), {
        method: "POST",
        body: JSON.stringify({ resourceId })
    });
}

export function includeResource(scenarioId, resourceId) {
    return request(
        `${scenarioPath(scenarioId, "/exclusions")}?resourceId=${encodeURIComponent(resourceId)}`,
        { method: "DELETE" }
    );
}

export function getScenarioGraph(scenarioId, focusId) {
    const query = focusId ? `?focusId=${encodeURIComponent(focusId)}` : "";
    return request(`${scenarioPath(scenarioId, "/graph")}${query}`);
}
