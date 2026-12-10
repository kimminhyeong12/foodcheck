package com.foodcheck.foodcheck.analysis;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** 사용자가 고른 영역. EXIF 회전을 적용한 사진 기준 (x, y, 너비, 높이) 0~1 비율 */
public record RegionBox(double x, double y, double width, double height) {
    private static final double TOLERANCE = 1e-6;

    /** 네 값이 모두 없으면 null(사진 전체 분석), 일부만 있거나 범위를 벗어나면 400 */
    public static RegionBox of(Double x, Double y, Double width, Double height) {
        if (x == null && y == null && width == null && height == null) {
            return null;
        }
        if (x == null || y == null || width == null || height == null
                || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(width) || !Double.isFinite(height)
                || x < 0 || y < 0 || width <= 0 || height <= 0
                || x + width > 1 + TOLERANCE || y + height > 1 + TOLERANCE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "선택 영역을 다시 지정해주세요.");
        }
        return new RegionBox(x, y, width, height);
    }
}
