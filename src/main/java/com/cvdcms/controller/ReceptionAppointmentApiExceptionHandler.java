package com.cvdcms.controller;

import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestControllerAdvice(assignableTypes = ReceptionAppointmentRestController.class)
public class ReceptionAppointmentApiExceptionHandler {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> validation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getAllErrors().stream()
                .map(DefaultMessageSourceResolvable::getDefaultMessage)
                .filter(value -> value != null && !value.isBlank())
                .findFirst().orElse("Thông tin lịch hẹn không hợp lệ.");
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> status(ResponseStatusException ex) {
        int code = ex.getStatusCode().value();
        String fallback = switch (code) {
            case 401 -> "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.";
            case 403 -> "Bạn không có quyền truy cập dữ liệu lịch hẹn của chi nhánh này.";
            case 404 -> "Không tìm thấy thông tin lịch hẹn yêu cầu.";
            default -> "Không thể xử lý lịch hẹn.";
        };
        String message = (ex.getReason() == null || ex.getReason().isBlank()) ? fallback : ex.getReason();
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of(
                "status", code,
                "error", ex.getStatusCode().toString(),
                "message", message
        ));
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<Map<String, String>> lockConflict(PessimisticLockingFailureException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("message", com.cvdcms.service.AppointmentSlotService.SLOT_TAKEN_CONCURRENT_MESSAGE));
    }
}
