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
@RestControllerAdvice(assignableTypes = {
        AdminFeeTypeController.class,
        AdminFeeCampaignController.class,
        AdminBillController.class,
        AdminInvoiceController.class,
        AdminPaymentController.class,
        ResidentBillingController.class,
        NotificationController.class
})
public class FeeExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail handleBusinessError(ResponseStatusException error) {
        return error.getBody();
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentNotValidException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class
    })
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
                String msg = sql.getMessage();
                if (msg != null && msg.contains("uq_fee_campaigns_code")) {
                    return ProblemDetail.forStatusAndDetail(CONFLICT, "Mã đợt thu đã tồn tại.");
                }
                if (msg != null && msg.contains("uq_fee_campaigns_monthly")) {
                    return ProblemDetail.forStatusAndDetail(
                            CONFLICT,
                            "Mỗi loại phí bắt buộc chỉ được có một đợt thu trong cùng tháng."
                    );
                }
                return ProblemDetail.forStatusAndDetail(CONFLICT, "Dữ liệu bị trùng khóa nghiệp vụ.");
            }
            if (sql.getErrorCode() == 1451 || sql.getErrorCode() == 1452) {
                return ProblemDetail.forStatusAndDetail(CONFLICT, "Dữ liệu tham chiếu không hợp lệ hoặc đang được sử dụng.");
            }
        }
        return ProblemDetail.forStatusAndDetail(INTERNAL_SERVER_ERROR, "Không thể lưu dữ liệu đợt thu/loại phí.");
    }
}
