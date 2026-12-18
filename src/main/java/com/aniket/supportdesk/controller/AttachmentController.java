package com.aniket.supportdesk.controller;

import com.aniket.supportdesk.dto.response.AttachmentResponse;
import com.aniket.supportdesk.service.AttachmentService;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api")
public class AttachmentController {

    private final AttachmentService attachmentService;

    public AttachmentController(AttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @PostMapping(value = "/tickets/{id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AttachmentResponse> uploadAttachment(
            @PathVariable("id") Long ticketId,
            @RequestParam("file") MultipartFile file) {
        AttachmentResponse response = attachmentService.uploadAttachment(ticketId, file);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/tickets/{id}/attachments")
    public ResponseEntity<List<AttachmentResponse>> getAttachments(@PathVariable("id") Long ticketId) {
        return ResponseEntity.ok(attachmentService.getTicketAttachments(ticketId));
    }

    @GetMapping("/attachments/{attachmentId}/download")
    public ResponseEntity<Resource> downloadAttachment(@PathVariable Long attachmentId) {
        AttachmentService.DownloadedAttachment downloaded = attachmentService.downloadAttachment(attachmentId);
        String contentType = downloaded.attachment().getContentType() != null
                ? downloaded.attachment().getContentType()
                : MediaType.APPLICATION_OCTET_STREAM_VALUE;

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + downloaded.attachment().getOriginalFilename() + "\"")
                .body(downloaded.resource());
    }
}
