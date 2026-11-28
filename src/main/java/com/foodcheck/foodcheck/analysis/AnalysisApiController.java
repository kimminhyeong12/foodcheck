package com.foodcheck.foodcheck.analysis;

import java.security.Principal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class AnalysisApiController {
    private final AnalysisService analysisService;

    public AnalysisApiController(AnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    @PostMapping("/api/analyses")
    public AnalysisResult analyze(Principal principal,
                                  @RequestParam("image") MultipartFile image,
                                  @RequestParam(value = "preview", required = false) MultipartFile preview) {
        return analysisService.analyze(principal.getName(), image, preview);
    }
}
