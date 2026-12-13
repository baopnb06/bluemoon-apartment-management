package com.example.demo.controller;

import com.example.demo.dto.Res02Dtos.ApartmentDetail;
import com.example.demo.dto.Res02Dtos.ApartmentPage;
import com.example.demo.dto.Res02Dtos.ApartmentRequest;
import com.example.demo.dto.Res02Dtos.BatchApartmentStatusRequest;
import com.example.demo.dto.Res02Dtos.BatchApartmentDeleteRequest;
import com.example.demo.dto.Res02Dtos.RoomRequest;
import com.example.demo.enums.ApartmentStatus;
import com.example.demo.enums.ApartmentType;
import com.example.demo.service.AdminApartmentRoomService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;

@RestController
@RequestMapping("/api/admin/apartments")
public class AdminApartmentController {
    private final AdminApartmentRoomService service;

    public AdminApartmentController(AdminApartmentRoomService service) {
        this.service = service;
    }

    @GetMapping
    public ApartmentPage list(@RequestParam(required = false) String query,
                              @RequestParam(required = false) ApartmentStatus status,
                              @RequestParam(required = false) Integer floor,
                              @RequestParam(required = false) ApartmentType type,
                              @RequestParam(required = false) Double minArea,
                              @RequestParam(required = false) Double maxArea,
                              @RequestParam(defaultValue = "0") int page,
                              @RequestParam(defaultValue = "20") int size) {
        return service.list(query, status, floor, type, minArea, maxArea, page, size);
    }

    @GetMapping("/{id}")
    public ApartmentDetail get(@PathVariable long id) {
        return service.get(id);
    }

    @PostMapping
    public ResponseEntity<ApartmentDetail> create(@Valid @RequestBody ApartmentRequest request) {
        return ResponseEntity.status(201).body(service.create(request));
    }

    @PutMapping("/{id}")
    public ApartmentDetail update(@PathVariable long id, @Valid @RequestBody ApartmentRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/batch-update-status")
    public Map<String, Integer> updateStatuses(@Valid @RequestBody BatchApartmentStatusRequest request) {
        return Map.of("updatedCount", service.updateStatuses(request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/batch-delete")
    public Map<String, Integer> deleteBatch(@Valid @RequestBody BatchApartmentDeleteRequest request) {
        return Map.of("deletedCount", service.deleteBatch(request.ids()));
    }

    @PostMapping("/{id}/rooms")
    public ResponseEntity<ApartmentDetail> addRoom(@PathVariable long id, @Valid @RequestBody RoomRequest request) {
        return ResponseEntity.status(201).body(service.addRoom(id, request));
    }

    @PutMapping("/{id}/rooms/{roomId}")
    public ApartmentDetail updateRoom(@PathVariable long id,
                                      @PathVariable long roomId,
                                      @Valid @RequestBody RoomRequest request) {
        return service.updateRoom(id, roomId, request);
    }

    @DeleteMapping("/{id}/rooms/{roomId}")
    public ApartmentDetail deleteRoom(@PathVariable long id, @PathVariable long roomId) {
        return service.deleteRoom(id, roomId);
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail handleBusinessError(ResponseStatusException error) {
        ProblemDetail detail = error.getBody();
        detail.setTitle("Yêu cầu không hợp lệ");
        return detail;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail handleValidation(MethodArgumentNotValidException error) {
        String message = error.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(fe -> fe.getDefaultMessage())
                .orElse("Dữ liệu đầu vào không hợp lệ.");
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(BAD_REQUEST, message);
        detail.setTitle("Lỗi kiểm tra dữ liệu");
        return detail;
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleIntegrity(DataIntegrityViolationException error) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(CONFLICT, "Dữ liệu bị trùng lặp hoặc đang được tham chiếu.");
        detail.setTitle("Xung đột dữ liệu");
        return detail;
    }
}
