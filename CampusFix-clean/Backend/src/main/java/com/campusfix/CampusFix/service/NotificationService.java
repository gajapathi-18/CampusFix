package com.campusfix.CampusFix.service;

import com.campusfix.CampusFix.dto.NotificationDTO;
import com.campusfix.CampusFix.entity.Notification;
import com.campusfix.CampusFix.entity.User;
import com.campusfix.CampusFix.enums.UserRole;
import com.campusfix.CampusFix.repository.NotificationRepository;
import com.campusfix.CampusFix.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    public Notification sendNotification(
            User recipient, String title, String message, String type, Long complaintId) {
        if (recipient == null) return null;
        Notification notification = new Notification(
                recipient, title, message, type, complaintId);
        return notificationRepository.save(notification);
    }

    public void notifyAdmins(String title, String message, String type, Long complaintId) {
        List<User> admins = userRepository.findByRoleAndActiveTrue(UserRole.ADMIN);
        for (User admin : admins) {
            sendNotification(admin, title, message, type, complaintId);
        }
    }

    public void notifyDepartmentStaff(Long departmentId, String title, String message, String type, Long complaintId) {
        List<User> staffList = userRepository.findByDepartmentIdAndRoleAndActiveTrue(
                departmentId, UserRole.MAINTENANCE);
        for (User staff : staffList) {
            sendNotification(staff, title, message, type, complaintId);
        }
    }

    @Transactional(readOnly = true)
    public List<NotificationDTO> getUserNotifications(String authenticatedEmail) {
        User user = userRepository.findByEmail(authenticatedEmail.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("User not found"));
        return notificationRepository.findTop20ByRecipientIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(NotificationDTO::new)
                .toList();
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(String authenticatedEmail) {
        User user = userRepository.findByEmail(authenticatedEmail.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("User not found"));
        return notificationRepository.countByRecipientIdAndReadFalse(user.getId());
    }

    public void markAsRead(Long notificationId, String authenticatedEmail) {
        User user = userRepository.findByEmail(authenticatedEmail.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("User not found"));
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new RuntimeException("Notification not found"));
        if (!notification.getRecipient().getId().equals(user.getId())) {
            throw new IllegalArgumentException("Cannot update notification belonging to another user");
        }
        notification.setRead(true);
        notificationRepository.save(notification);
    }

    public int markAllAsRead(String authenticatedEmail) {
        User user = userRepository.findByEmail(authenticatedEmail.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("User not found"));
        return notificationRepository.markAllAsReadByRecipientId(user.getId());
    }
}
