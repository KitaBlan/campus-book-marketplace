package com.campusbook.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campusbook.entity.Notification;

public interface NotificationService {
    void createNotification(Long userId, String type, String title, String content, Long relatedId);
    IPage<Notification> getNotifications(Long userId, int page, int pageSize);
    int getUnreadCount(Long userId);
    void markAsRead(Long id, Long userId);
}
