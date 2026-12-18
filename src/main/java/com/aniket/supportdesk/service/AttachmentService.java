package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.response.AttachmentResponse;
import com.aniket.supportdesk.entity.Attachment;
import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.TicketStatus;
import com.aniket.supportdesk.exception.InvalidTicketStateException;
import com.aniket.supportdesk.exception.ResourceNotFoundException;
import com.aniket.supportdesk.repository.AttachmentRepository;
import com.aniket.supportdesk.repository.TicketRepository;
import com.aniket.supportdesk.repository.UserRepository;
import com.aniket.supportdesk.util.FileStorageService;
import org.springframework.core.io.Resource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AttachmentService {

    private final AttachmentRepository attachmentRepository;
    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;

    public AttachmentService(
            AttachmentRepository attachmentRepository,
            TicketRepository ticketRepository,
            UserRepository userRepository,
            FileStorageService fileStorageService
    ) {
        this.attachmentRepository = attachmentRepository;
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.fileStorageService = fileStorageService;
    }

    @Transactional
    public AttachmentResponse uploadAttachment(Long ticketId, MultipartFile file) {
        Users currentUser = getAuthenticatedUser();

        Ticket ticket = ticketRepository.findByIdWithDetails(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + ticketId));

        if (!hasAccess(currentUser, ticket)) {
            throw new AccessDeniedException("You do not have permission to upload attachments to this ticket");
        }

        if (ticket.getStatus() == TicketStatus.CLOSED) {
            throw new InvalidTicketStateException("Cannot upload attachments to a CLOSED ticket");
        }

        String storedPath = fileStorageService.storeFile(file, ticketId);

        Attachment attachment = new Attachment();
        attachment.setTicket(ticket);
        attachment.setUploadedBy(currentUser);
        attachment.setOriginalFilename(file.getOriginalFilename());
        attachment.setStoragePath(storedPath);
        attachment.setContentType(file.getContentType());
        attachment.setFileSize(file.getSize());
        attachment.setCreatedAt(LocalDateTime.now());

        Attachment saved = attachmentRepository.save(attachment);
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<AttachmentResponse> getTicketAttachments(Long ticketId) {
        Users currentUser = getAuthenticatedUser();

        Ticket ticket = ticketRepository.findByIdWithDetails(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + ticketId));

        if (!hasAccess(currentUser, ticket)) {
            throw new AccessDeniedException("You do not have permission to view attachments for this ticket");
        }

        return attachmentRepository.findAllByTicketId(ticketId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public DownloadedAttachment downloadAttachment(Long attachmentId) {
        Users currentUser = getAuthenticatedUser();

        Attachment attachment = attachmentRepository.findByIdWithTicket(attachmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found with id: " + attachmentId));

        if (!hasAccess(currentUser, attachment.getTicket())) {
            throw new AccessDeniedException("You do not have permission to download this attachment");
        }

        Resource resource = fileStorageService.loadFileAsResource(attachment.getStoragePath());
        return new DownloadedAttachment(attachment, resource);
    }

    private boolean hasAccess(Users user, Ticket ticket) {
        Long userId = user.getId();
        boolean isCreator = ticket.getCreated_by() != null && ticket.getCreated_by().getId().equals(userId);
        boolean isAssignee = ticket.getAssigned_to() != null && ticket.getAssigned_to().getId().equals(userId);

        return switch (user.getRole()) {
            case ADMIN -> true;
            case AGENT -> isCreator || isAssignee;
            case CUSTOMER -> isCreator;
        };
    }

    private Users getAuthenticatedUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null) {
            throw new AccessDeniedException("User is not authenticated");
        }
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
    }

    private AttachmentResponse mapToResponse(Attachment attachment) {
        AttachmentResponse dto = new AttachmentResponse();
        dto.setId(attachment.getId());
        dto.setTicketId(attachment.getTicket().getId());
        dto.setUploadedById(attachment.getUploadedBy().getId());
        dto.setUploadedByName(formatFullName(attachment.getUploadedBy()));
        dto.setOriginalFilename(attachment.getOriginalFilename());
        dto.setContentType(attachment.getContentType());
        dto.setFileSize(attachment.getFileSize());
        dto.setDownloadUrl("/api/attachments/" + attachment.getId() + "/download");
        dto.setCreatedAt(attachment.getCreatedAt());
        return dto;
    }

    private String formatFullName(Users user) {
        String first = user.getFirstName() != null ? user.getFirstName().trim() : "";
        String last = user.getLastName() != null ? user.getLastName().trim() : "";
        return (first + " " + last).trim();
    }

    public record DownloadedAttachment(Attachment attachment, Resource resource) {}
}
