package com.aniket.supportdesk.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(basePackages = "com.aniket.supportdesk.web")
public class WebAdvice {

    private final CommonModel commonModel;

    public WebAdvice(CommonModel commonModel) {
        this.commonModel = commonModel;
    }

    @ModelAttribute
    public void addCommonAttributes(Model model, HttpServletRequest request) {
        commonModel.add(model.asMap(), request);
    }
}
