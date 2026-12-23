package com.aniket.supportdesk.controller;

import com.aniket.supportdesk.dto.request.CommentRequest;
import com.aniket.supportdesk.dto.response.CommentResponse;
import com.aniket.supportdesk.service.CommentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tickets/{id}/comments")
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @PostMapping
    public ResponseEntity<CommentResponse> addComment(
            @PathVariable("id") Long ticketId,
            @Valid @RequestBody CommentRequest request) {
        CommentResponse response = commentService.addComment(ticketId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<CommentResponse>> getComments(@PathVariable("id") Long ticketId) {
        return ResponseEntity.ok(commentService.getComments(ticketId));
    }
}
