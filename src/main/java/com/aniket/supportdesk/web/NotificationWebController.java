package com.aniket.supportdesk.web;

import com.aniket.supportdesk.dto.response.NotificationResponse;
import com.aniket.supportdesk.service.NotificationService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/notifications")
public class NotificationWebController {

    private final NotificationService notificationService;

    public NotificationWebController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("notifications", notificationService.getMyNotifications());
        return "notifications";
    }

    /** Marks the notification as read and jumps to the related ticket. */
    @PostMapping("/{id}/open")
    public String open(@PathVariable Long id) {
        NotificationResponse notification = notificationService.markAsRead(id);
        return "redirect:/tickets/" + notification.getTicketId();
    }

    @PostMapping("/read-all")
    public String readAll(RedirectAttributes ra) {
        notificationService.markAllAsRead();
        ra.addFlashAttribute("success", "All notifications marked as read");
        return "redirect:/notifications";
    }
}
