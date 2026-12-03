package com.example.demo.controller;

import com.example.demo.dto.ParkingFeeDtos.Preview;
import com.example.demo.service.ParkingFeeService;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.YearMonth;
import java.util.regex.Pattern;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

@RestController
@RequestMapping("/api/admin/parking-fees")
public class AdminParkingFeeController {
    private static final Pattern MONTH = Pattern.compile("[1-9][0-9]{3}-(0[1-9]|1[0-2])");
    private static final String INVALID_MONTH = "Kỳ thu phải theo định dạng YYYY-MM, từ 1000-01 đến 9999-12.";

    private final ParkingFeeService fees;

    public AdminParkingFeeController(ParkingFeeService fees) {
        this.fees = fees;
    }

    @GetMapping("/preview")
    public Preview preview(@RequestParam("month") String month) {
        if (!MONTH.matcher(month).matches()) {
            throw new ResponseStatusException(BAD_REQUEST, INVALID_MONTH);
        }
        return fees.preview(YearMonth.parse(month));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail handleBusinessError(ResponseStatusException error) {
        return error.getBody();
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ProblemDetail handleMissingMonth() {
        return ProblemDetail.forStatusAndDetail(BAD_REQUEST, INVALID_MONTH);
    }
}
