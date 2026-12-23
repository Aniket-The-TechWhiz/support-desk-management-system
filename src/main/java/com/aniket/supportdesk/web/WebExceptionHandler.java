package com.aniket.supportdesk.web;

import com.aniket.supportdesk.exception.DuplicateResourceException;
import com.aniket.supportdesk.exception.InvalidTicketStateException;
import com.aniket.supportdesk.exception.ResourceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.ModelAndView;

/** Renders friendly HTML error pages for the Thymeleaf UI. */
@ControllerAdvice(basePackages = "com.aniket.supportdesk.web")
public class WebExceptionHandler {

    private final CommonModel commonModel;

    public WebExceptionHandler(CommonModel commonModel) {
        this.commonModel = commonModel;
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ModelAndView forbidden(AccessDeniedException ex, HttpServletRequest request) {
        return view(HttpStatus.FORBIDDEN, "You do not have permission to do that.", request);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ModelAndView notFound(ResourceNotFoundException ex, HttpServletRequest request) {
        return view(HttpStatus.NOT_FOUND, ex.getMessage(), request);
    }

    @ExceptionHandler({DuplicateResourceException.class, InvalidTicketStateException.class})
    public ModelAndView conflict(RuntimeException ex, HttpServletRequest request) {
        return view(HttpStatus.CONFLICT, ex.getMessage(), request);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ModelAndView locking(ObjectOptimisticLockingFailureException ex, HttpServletRequest request) {
        return view(HttpStatus.CONFLICT,
                "This ticket was modified by someone else. Please go back, refresh and try again.", request);
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, MethodArgumentTypeMismatchException.class,
            IllegalArgumentException.class})
    public ModelAndView badRequest(Exception ex, HttpServletRequest request) {
        return view(HttpStatus.BAD_REQUEST, "The request contained an invalid value.", request);
    }

    @ExceptionHandler(Exception.class)
    public ModelAndView unexpected(Exception ex, HttpServletRequest request) {
        return view(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong. Please try again later.", request);
    }

    private ModelAndView view(HttpStatus status, String message, HttpServletRequest request) {
        ModelAndView mv = new ModelAndView("error");
        mv.setStatus(status);
        mv.addObject("status", status.value());
        mv.addObject("error", status.getReasonPhrase());
        mv.addObject("message", message);
        commonModel.add(mv.getModel(), request);
        return mv;
    }
}
