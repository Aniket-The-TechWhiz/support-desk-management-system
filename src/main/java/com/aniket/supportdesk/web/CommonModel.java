package com.aniket.supportdesk.web;

import com.aniket.supportdesk.service.CurrentUserService;
import com.aniket.supportdesk.service.NotificationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.util.Map;

/** Adds the attributes every page needs (logged-in user, unread badge, current URI). */
@Component
public class CommonModel {

    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;

    public CommonModel(CurrentUserService currentUserService, NotificationService notificationService) {
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
    }

    public void add(Map<String, Object> model, HttpServletRequest request) {
        currentUserService.findCurrentUser().ifPresent(user -> {
            model.put("me", user);
            model.put("unreadCount", notificationService.countUnread(user.getId()));
        });
        model.put("uri", request.getRequestURI());
    }
}
