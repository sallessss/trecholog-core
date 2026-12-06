package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.dto.health.SaudeResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class SaudeController {

    @GetMapping("/health")
    public SaudeResponse consultar() {
        return new SaudeResponse("UP");
    }
}
