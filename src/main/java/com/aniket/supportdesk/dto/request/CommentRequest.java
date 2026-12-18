package com.aniket.supportdesk.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CommentRequest {

    @NotBlank(message = "Comment message is required")
    @Size(max = 5000, message = "Comment must not exceed 5000 characters")
    private String message;

    private Boolean internalNote = false;

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public Boolean getInternalNote() { return internalNote; }
    public void setInternalNote(Boolean internalNote) { this.internalNote = internalNote; }
}