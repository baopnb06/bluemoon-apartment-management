package com.example.demo.controller;

import com.example.demo.dto.VehicleDtos.Detail;
import com.example.demo.dto.VehicleDtos.EndRegistration;
import com.example.demo.dto.VehicleDtos.HouseholdOption;
import com.example.demo.dto.VehicleDtos.Listing;
import com.example.demo.dto.VehicleDtos.MembershipOption;
import com.example.demo.dto.VehicleDtos.Registration;
import com.example.demo.dto.VehicleDtos.Status;
import com.example.demo.enums.VehicleType;
import com.example.demo.service.VehicleService;
import jakarta.validation.Valid;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;

@RestController
@RequestMapping("/api/admin/vehicles")
public class AdminVehicleController {
    private final VehicleService vehicles;

    public AdminVehicleController(VehicleService vehicles) {
        this.vehicles = vehicles;
    }

    @GetMapping
    public Listing list(@RequestParam(required = false) String licensePlate,
                        @RequestParam(required = false) VehicleType vehicleType,
                        @RequestParam(required = false) Long householdId,
                        @RequestParam(required = false) Status status,
                        @RequestParam(defaultValue = "0") int page,
                        @RequestParam(defaultValue = "20") int size) {
        return vehicles.list(licensePlate, vehicleType, householdId, status, page, size);
    }

    @GetMapping("/{id}")
    public Detail get(@PathVariable long id) {
        return vehicles.get(id);
    }

    @GetMapping("/households")
    public List<HouseholdOption> householdOptions() {
        return vehicles.householdOptions();
    }

    @GetMapping("/households/{id}/memberships")
    public List<MembershipOption> membershipOptions(@PathVariable long id) {
        return vehicles.membershipOptions(id);
    }

    @PostMapping
    public ResponseEntity<Detail> create(@Valid @RequestBody Registration request) {
        Detail created = vehicles.create(request);
        var location = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public Detail update(@PathVariable long id, @Valid @RequestBody Registration request) {
        return vehicles.update(id, request);
    }

    @PutMapping("/{id}/end-registration")
    public Detail endRegistration(@PathVariable long id, @Valid @RequestBody EndRegistration request) {
        return vehicles.endRegistration(id, request.registeredUntil());
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail handleBusinessError(ResponseStatusException error) {
        return error.getBody();
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentNotValidException.class,
            MethodArgumentTypeMismatchException.class})
    ProblemDetail handleInvalidInput() {
        return ProblemDetail.forStatusAndDetail(BAD_REQUEST, "Vui lòng kiểm tra các trường bắt buộc và định dạng dữ liệu.");
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    ProblemDetail handleConcurrentWrite() {
        return ProblemDetail.forStatusAndDetail(CONFLICT, "Đăng ký đang được cập nhật đồng thời. Vui lòng thử lại.");
    }
}
