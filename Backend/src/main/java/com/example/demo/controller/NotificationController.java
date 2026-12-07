package com.example.demo.controller;

import com.example.demo.dto.ResidentBillingDtos.NotificationFeed;
import com.example.demo.dto.ResidentBillingDtos.NotificationItem;
import com.example.demo.entity.Notification;
import com.example.demo.security.AccountPrincipal;
import com.example.demo.service.NotificationService;
import com.example.demo.service.ResidentBillingService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping
public class NotificationController {
    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/api/notifications/check")
    public NotificationFeed check(@AuthenticationPrincipal AccountPrincipal account) {
        requireActive(account);
        if (account.residentId() == null) {
            return new NotificationFeed(List.of(), List.of(), 0);
        }
        List<Notification> rows = notificationService.listForResident(account.residentId());
        List<NotificationItem> unread = new ArrayList<>();
        List<NotificationItem> read = new ArrayList<>();
        for (Notification row : rows) {
            NotificationItem item = ResidentBillingService.toNotificationItem(row);
            if (item.read()) {
                read.add(item);
            } else {
                unread.add(item);
            }
        }
        return new NotificationFeed(unread, read, unread.size());
    }

    @PostMapping("/api/notifications/mark-as-read")
    public Map<String, Object> markAllAsReadLegacy(@AuthenticationPrincipal AccountPrincipal account) {
        requireActive(account);
        int updated = notificationService.markAllAsReadForResident(account.residentId());
        return Map.of("updatedCount", updated);
    }

    @PutMapping("/api/notifications/mark-as-read/{id}")
    public NotificationItem markAsReadLegacy(
            @AuthenticationPrincipal AccountPrincipal account,
            @PathVariable long id
    ) {
        requireActive(account);
        return ResidentBillingService.toNotificationItem(
                notificationService.markAsReadForResident(id, account.residentId())
        );
    }

    @DeleteMapping("/api/notifications/delete/{id}")
    public Map<String, String> deleteLegacy(
            @AuthenticationPrincipal AccountPrincipal account,
            @PathVariable long id
    ) {
        requireActive(account);
        notificationService.deleteForResident(id, account.residentId());
        return Map.of("status", "deleted");
    }

    @GetMapping("/api/user/notifications")
    public List<NotificationItem> listForUser(
            @AuthenticationPrincipal AccountPrincipal account,
            @RequestParam(defaultValue = "false") boolean unreadOnly
    ) {
        requireActive(account);
        if (account.residentId() == null) {
            return List.of();
        }
        return notificationService.listForResident(account.residentId()).stream()
                .filter(n -> !unreadOnly || !n.isRead())
                .map(ResidentBillingService::toNotificationItem)
                .toList();
    }

    @PostMapping("/api/user/notifications/{id}/read")
    public NotificationItem markReadForUser(
            @AuthenticationPrincipal AccountPrincipal account,
            @PathVariable long id
    ) {
        requireActive(account);
        return ResidentBillingService.toNotificationItem(
                notificationService.markAsReadForResident(id, account.residentId())
        );
    }

    @PostMapping("/api/user/notifications/read-all")
    public Map<String, Object> markAllReadForUser(@AuthenticationPrincipal AccountPrincipal account) {
        requireActive(account);
        int updated = notificationService.markAllAsReadForResident(account.residentId());
        return Map.of("updatedCount", updated);
    }

    private static void requireActive(AccountPrincipal account) {
        if (account == null || !account.active()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Tài khoản chưa xác thực hoặc đã bị vô hiệu.");
        }
    }
}
