package com.example.demo.controller;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import java.sql.SQLException;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = {AdminParkingLotController.class, AdminParkingRentalController.class})
public class ParkingExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail handleBusinessError(ResponseStatusException error) {
        return error.getBody();
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentNotValidException.class,
            MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    ProblemDetail handleInvalidInput() {
        return ProblemDetail.forStatusAndDetail(BAD_REQUEST, "Vui lòng kiểm tra các trường bắt buộc và định dạng dữ liệu.");
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    ProblemDetail handleConcurrentWrite() {
        return ProblemDetail.forStatusAndDetail(CONFLICT, "Dữ liệu đang được cập nhật đồng thời. Vui lòng thử lại.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleConstraint(DataIntegrityViolationException error) {
        if (error.getMostSpecificCause() instanceof SQLException sql) {
            if (sql.getErrorCode() == 1062) {
                String message = sql.getMessage().contains("uq_parking_lots_code")
                        ? "Mã vị trí đỗ đã tồn tại."
                        : "Vị trí hoặc xe đã có hợp đồng mở.";
                return ProblemDetail.forStatusAndDetail(CONFLICT, message);
            }
            if (sql.getErrorCode() == 1451 || sql.getErrorCode() == 1452) {
                return ProblemDetail.forStatusAndDetail(CONFLICT, "Dữ liệu liên quan đã thay đổi hoặc có hợp đồng tham chiếu.");
            }
        }
        return ProblemDetail.forStatusAndDetail(INTERNAL_SERVER_ERROR, "Không thể lưu dữ liệu đỗ xe.");
    }
}
