package com.foodcheck.foodcheck.analysis;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

/** 분석 API 오류를 화면에서 그대로 보여줄 수 있는 {"message": ...} 형태로 돌려준다. */
@RestControllerAdvice(assignableTypes = AnalysisApiController.class)
public class AnalysisApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(AnalysisApiExceptionHandler.class);

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> handle(ResponseStatusException e) {
        String message = e.getReason() == null ? "분석 중 오류가 발생했습니다." : e.getReason();
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("message", message));
    }

    @ExceptionHandler(InvalidImageException.class)
    ResponseEntity<Map<String, String>> handle(InvalidImageException e) {
        return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }

    // 예상하지 못한 오류는 내부 내용을 숨기고 로그에만 남긴다
    @ExceptionHandler(RuntimeException.class)
    ResponseEntity<Map<String, String>> handle(RuntimeException e) {
        log.error("분석 처리 중 오류", e);
        return ResponseEntity.internalServerError().body(Map.of("message", "분석 중 오류가 발생했습니다."));
    }
}
