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
import com.aniket.supportdesk.util.FileStorageService;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AttachmentService {

    private final AttachmentRepository attachmentRepository;
    private final TicketRepository ticketRepository;
    private final FileStorageService fileStorageService;
    private final CurrentUserService currentUserService;
    private final TicketAccess ticketAccess;
    private final TicketMapper mapper;

    public AttachmentService(
            AttachmentRepository attachmentRepository,
            TicketRepository ticketRepository,
            FileStorageService fileStorageService,
            CurrentUserService currentUserService,
            TicketAccess ticketAccess,
            TicketMapper mapper
    ) {
        this.attachmentRepository = attachmentRepository;
        this.ticketRepository = ticketRepository;
        this.fileStorageService = fileStorageService;
        this.currentUserService = currentUserService;
        this.ticketAccess = ticketAccess;
        this.mapper = mapper;
    }

    @Transactional
    public AttachmentResponse uploadAttachment(Long ticketId, MultipartFile file) {
        Users me = currentUserService.getCurrentUser();

        Ticket ticket = ticketRepository.findByIdWithDetails(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + ticketId));

        ticketAccess.requireAccess(me, ticket, "You do not have permission to upload files to this ticket");

        if (ticket.getStatus() == TicketStatus.CLOSED) {
            throw new InvalidTicketStateException("Cannot upload attachments to a closed ticket");
        }

        String storedFilename = fileStorageService.storeFile(file, ticketId);

        Attachment attachment = new Attachment();
        attachment.setTicket(ticket);
        attachment.setUploadedBy(me);
        attachment.setOriginalFilename(file.getOriginalFilename());
        attachment.setStoragePath(storedFilename);
        attachment.setContentType(file.getContentType());
        attachment.setFileSize(file.getSize());
        attachment.setCreatedAt(LocalDateTime.now());

        return mapToResponse(attachmentRepository.save(attachment));
    }

    @Transactional(readOnly = true)
    public List<AttachmentResponse> getTicketAttachments(Long ticketId) {
        Users me = currentUserService.getCurrentUser();

        Ticket ticket = ticketRepository.findByIdWithDetails(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + ticketId));

        ticketAccess.requireAccess(me, ticket, "You do not have permission to view attachments for this ticket");

        return attachmentRepository.findAllByTicketId(ticketId).stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public DownloadedAttachment downloadAttachment(Long attachmentId) {
        Users me = currentUserService.getCurrentUser();

        Attachment attachment = attachmentRepository.findByIdWithTicket(attachmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found with id: " + attachmentId));

        ticketAccess.requireAccess(me, attachment.getTicket(),
                "You do not have permission to download this attachment");

        Resource resource = fileStorageService.loadFileAsResource(attachment.getStoragePath());
        return new DownloadedAttachment(attachment, resource);
    }

    private AttachmentResponse mapToResponse(Attachment attachment) {
        AttachmentResponse dto = new AttachmentResponse();
        dto.setId(attachment.getId());
        dto.setTicketId(attachment.getTicket().getId());
        dto.setUploadedById(attachment.getUploadedBy().getId());
        dto.setUploadedByName(mapper.fullName(attachment.getUploadedBy()));
        dto.setOriginalFilename(attachment.getOriginalFilename());
        dto.setContentType(attachment.getContentType());
        dto.setFileSize(attachment.getFileSize());
        dto.setDownloadUrl("/api/attachments/" + attachment.getId() + "/download");
        dto.setCreatedAt(attachment.getCreatedAt());
        return dto;
    }

    public record DownloadedAttachment(Attachment attachment, Resource resource) {
    }
}
