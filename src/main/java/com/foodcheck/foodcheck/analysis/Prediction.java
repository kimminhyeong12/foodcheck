package com.foodcheck.foodcheck.analysis;

public record Prediction(
        String prediction,
        double forgedScore,
        int width,
        int height,
        String heatmapDataUrl
) {
}
