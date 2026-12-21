package com.pancake.tfc.skyblock.design.scenariobuilder.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ScenarioBuilderPageController {

    @GetMapping("/scenarios/{scenarioId}")
    public String scenarioPage() {
        return "forward:/index.html";
    }
}
