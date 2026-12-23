package com.aniket.supportdesk.web;

import com.aniket.supportdesk.exception.DuplicateResourceException;
import com.aniket.supportdesk.exception.InvalidTicketStateException;
import com.aniket.supportdesk.exception.ResourceNotFoundException;
import org.springframework.validation.BindingResult;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Small helpers shared by the Thymeleaf controllers. */
public final class WebSupport {

    private WebSupport() {
    }

    /**
     * Runs a POST action. Business-rule violations are shown as a flash error message
     * instead of an error page (the user is redirected back to where they came from).
     */
    public static boolean run(RedirectAttributes ra, Runnable action, String successMessage) {
        try {
            action.run();
            ra.addFlashAttribute("success", successMessage);
            return true;
        } catch (InvalidTicketStateException | DuplicateResourceException | ResourceNotFoundException ex) {
            ra.addFlashAttribute("error", ex.getMessage());
            return false;
        }
    }

    public static String firstError(BindingResult result) {
        return result.getAllErrors().isEmpty()
                ? "Invalid input"
                : result.getAllErrors().get(0).getDefaultMessage();
    }
}
