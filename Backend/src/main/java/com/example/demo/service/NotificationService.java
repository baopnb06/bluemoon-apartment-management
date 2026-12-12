package com.example.demo.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.Invoice;
import com.example.demo.entity.Notification;
import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.enums.NotificationDeliveryStatus;
import com.example.demo.repository.MembershipRepository;
import com.example.demo.repository.NotificationRepository;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NotificationService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private ResidentRepository residentRepository;
    
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MembershipRepository membershipRepository;

    @Autowired
    private SystemResident systemResident;

    public void createNotification(Long residentId, String message, String linkHeader, String linkAPI) {
        createNotification(residentId, null, message, linkHeader, linkAPI);
    }

    void notifyDemoPayment(Long residentId, String receiptNumber) {
        createNotification(residentId, "Thanh toán mô phỏng",
                "Đã ghi nhận thanh toán mô phỏng. Biên nhận " + receiptNumber + ".",
                "Xem thông báo", "/user/billing");
    }

    private void createNotification(Long residentId, String title, String message, String linkHeader, String linkAPI) {
        Resident resident = residentRepository.findById(residentId)
                .orElseThrow(() -> new RuntimeException("Resident not found with id: " + residentId));

        Notification notification = new Notification();
        notification.setResident(resident);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setRead(false);
        notification.setLinkHeader(linkHeader);
        notification.setLinkAPI(linkAPI);
        notification.setCreatedAt(LocalDateTime.now(BUSINESS_ZONE));

        notificationRepository.save(notification);
    }

    @Transactional
    public int notifyBillIssued(Bill bill, FeeCampaign campaign) {
        if (bill == null || bill.getId() == null || bill.getHouseholdId() == null) {
            return 0;
        }
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        List<MembershipRepository.HouseholdResidentOption> members =
                membershipRepository.findCurrentResidentsByHouseholdId(bill.getHouseholdId(), today);
        if (members.isEmpty()) {
            return 0;
        }
        Set<Long> existingResidentIds = notificationRepository.findResidentIdsByBillId(bill.getId());
        Set<Long> targetResidentIds = new LinkedHashSet<>();
        long systemId = systemResident.idOrZero();
        for (var member : members) {
            if (member.getId() != null && member.getId() != systemId && !existingResidentIds.contains(member.getId())) {
                targetResidentIds.add(member.getId());
            }
        }
        if (targetResidentIds.isEmpty()) {
            return 0;
        }

        String campaignLabel = campaign != null && campaign.getName() != null
                ? campaign.getName()
                : (campaign != null ? campaign.getFeeTypeCode() : "Khoản thu");
        if (campaign != null && com.example.demo.enums.ApartmentChargeType.owns(campaign.getFeeTypeCode())) {
            campaignLabel = bill.getDescription();
        }
        String amountText = bill.getAmountDue() != null
                ? String.format(java.util.Locale.forLanguageTag("vi-VN"), "%,.0f đ", bill.getAmountDue())
                : "Đóng góp tự nguyện";
        String dueText = bill.getDueDate() != null ? " Hạn thu: " + bill.getDueDate().format(DATE_FORMAT) + "." : "";
        String title = ("Khoản thu mới: " + campaignLabel);
        if (title.length() > 255) {
            title = title.substring(0, 255);
        }
        String message = String.format(
                "Căn hộ %s có khoản thu mới (%s): %s.%s",
                bill.getApartmentNumber(),
                campaignLabel,
                amountText,
                dueText
        );
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);

        List<Notification> created = new ArrayList<>();
        for (Long residentId : targetResidentIds) {
            Notification notification = new Notification();
            notification.setResident(residentRepository.getReferenceById(residentId));
            notification.setBillId(bill.getId());
            notification.setCampaignId(bill.getCampaignId());
            notification.setTitle(title);
            notification.setMessage(message);
            notification.setLinkHeader("Bill: " + bill.getId());
            notification.setLinkAPI("/user/billing");
            notification.setRead(false);
            notification.setReadAt(null);
            notification.setCreatedAt(now);
            notification.setDeliveryStatus(NotificationDeliveryStatus.PENDING);
            notification.setSentAt(null);
            created.add(notification);
        }
        notificationRepository.saveAll(created);
        return created.size();
    }

    @Transactional
    public int notifyInvoiceIssued(Invoice invoice, String apartmentNumber) {
        if (invoice == null || invoice.getId() == null || invoice.getHouseholdId() == null) {
            return 0;
        }
        String dedupKey = "Invoice: " + invoice.getInvoiceNumber();
        BigDecimal total = invoice.getTotalAmount() != null ? invoice.getTotalAmount() : BigDecimal.ZERO;
        String dueText = invoice.getDueDate() != null ? " Hạn thanh toán: " + invoice.getDueDate().format(DATE_FORMAT) + "." : "";
        String aptLabel = apartmentNumber != null && !apartmentNumber.isBlank() ? apartmentNumber : ("Hộ #" + invoice.getHouseholdId());
        String title = "Hóa đơn mới " + compactInvoiceNumber(invoice.getInvoiceNumber());
        String message = String.format(java.util.Locale.forLanguageTag("vi-VN"),
                "Căn hộ %s có hóa đơn %s đã phát hành. Tổng tiền %,.0f đ.%s",
                aptLabel, compactInvoiceNumber(invoice.getInvoiceNumber()), total, dueText);
        return notifyHousehold(invoice.getHouseholdId(), dedupKey, title, message);
    }

    @Transactional
    public int notifyInvoiceCancelled(Invoice invoice) {
        String number = compactInvoiceNumber(invoice.getInvoiceNumber());
        return notifyHousehold(invoice.getHouseholdId(), "Hủy hóa đơn #" + invoice.getId(), "Đã hủy hóa đơn " + number,
                "Hóa đơn " + number + " đã được hủy. Các khoản thu còn hiệu lực vẫn cần được thanh toán khi có hóa đơn mới.");
    }

    @Transactional
    public int notifyBillCancelled(Bill bill) {
        return notifyHousehold(bill.getHouseholdId(), "Hủy khoản thu #" + bill.getId(), "Đã hủy khoản thu",
                "Khoản thu [#" + bill.getId() + "] của căn hộ " + bill.getApartmentNumber()
                        + " đã được hủy. Lý do: " + bill.getCancellationReason());
    }

    private static String compactInvoiceNumber(String number) {
        return number.length() > 20 ? number.substring(0, 12) + "…" + number.substring(number.length() - 6) : number;
    }

    private int notifyHousehold(Long householdId, String dedupKey, String title, String message) {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        List<MembershipRepository.HouseholdResidentOption> members =
                membershipRepository.findCurrentResidentsByHouseholdId(householdId, today);
        if (members.isEmpty()) {
            return 0;
        }
        Set<Long> existingResidentIds = notificationRepository.findResidentIdsByLinkHeader(dedupKey);
        Set<Long> targetResidentIds = new LinkedHashSet<>();
        long systemId = systemResident.idOrZero();
        for (var member : members) {
            if (member.getId() != null && member.getId() != systemId && !existingResidentIds.contains(member.getId())) {
                targetResidentIds.add(member.getId());
            }
        }
        if (targetResidentIds.isEmpty()) {
            return 0;
        }

        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);

        List<Notification> created = new ArrayList<>();
        for (Long residentId : targetResidentIds) {
            Notification notification = new Notification();
            notification.setResident(residentRepository.getReferenceById(residentId));
            notification.setTitle(title);
            notification.setMessage(message);
            notification.setLinkHeader(dedupKey);
            notification.setLinkAPI("/user/billing");
            notification.setRead(false);
            notification.setReadAt(null);
            notification.setCreatedAt(now);
            notification.setDeliveryStatus(NotificationDeliveryStatus.PENDING);
            notification.setSentAt(null);
            created.add(notification);
        }
        notificationRepository.saveAll(created);
        return created.size();
    }

    @Transactional(readOnly = true)
    public List<Notification> listForResident(Long residentId) {
        if (residentId == null) {
            return List.of();
        }
        return notificationRepository.findByResidentIdOrderByCreatedAtDescIdDesc(residentId);
    }

    @Transactional
    public Notification markAsReadForResident(Long notificationId, Long residentId) {
        if (residentId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản chưa liên kết hồ sơ cư dân.");
        }
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy thông báo."));
        Long ownerId = notification.getResident() != null ? notification.getResident().getId() : null;
        if (!Objects.equals(ownerId, residentId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Không có quyền truy cập thông báo này.");
        }
        if (!notification.isRead()) {
            LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
            if (notification.getCreatedAt() != null && now.isBefore(notification.getCreatedAt())) {
                now = notification.getCreatedAt();
            }
            notification.setRead(true);
            notification.setReadAt(now);
            notification = notificationRepository.save(notification);
        }
        return notification;
    }

    @Transactional
    public int markAllAsReadForResident(Long residentId) {
        if (residentId == null) {
            return 0;
        }
        return notificationRepository.markAllAsReadByResidentId(residentId, LocalDateTime.now(BUSINESS_ZONE));
    }

    @Transactional
    public void deleteForResident(Long notificationId, Long residentId) {
        if (residentId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản chưa liên kết hồ sơ cư dân.");
        }
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy thông báo."));
        Long ownerId = notification.getResident() != null ? notification.getResident().getId() : null;
        if (!Objects.equals(ownerId, residentId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Không có quyền xóa thông báo này.");
        }
        notificationRepository.delete(notification);
    }

    public List<Notification> getResidentNotifications(Resident resident) {
        return notificationRepository.findByResidentOrderByCreatedAtDesc(resident);
    }

    public int getUnreadCount(Resident resident) {
        return notificationRepository.countByResidentAndReadFalse(resident);
    }

    public void markAllAsRead(Resident resident) {
        notificationRepository.markAllAsRead(resident, LocalDateTime.now());
    }
    
    public boolean sendNotificationToUser(Long userId, String message) {
        try {
            User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + userId));
            
            Long residentId = user.getResidentId();
            if (residentId == null) {
                return false;
            }
            
            createNotification(residentId, message, null, null);
            return true;
        } catch (Exception e) {
            System.err.println("Lỗi khi gửi thông báo.");
            return false;
        }
    }

    public List<Notification> findByResidentAndReadFalse(Resident resident) {
        return notificationRepository.findByResidentAndReadFalse(resident);
    }

    public void saveAll(List<Notification> unreadNotifications) {
        notificationRepository.saveAll(unreadNotifications);
    }
    public void deleteNotificationById(Long notificationId) {
        if (!notificationRepository.existsById(notificationId)) {
            throw new RuntimeException("Notification not found with id: " + notificationId);
        }
        notificationRepository.deleteById(notificationId);
    }
    public void markAsReadById(Long notificationId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new RuntimeException("Notification not found with id: " + notificationId));

        if (!notification.isRead()) {
            notification.setRead(true);
            notificationRepository.save(notification);
        }
    }
    
}
