package com.urlshorter.controller;

import com.urlshorter.dto.AiChatRequest;
import com.urlshorter.dto.AiChatResponse;
import com.urlshorter.dto.AiStatusResponse;
import com.urlshorter.dto.AnalyzeUrlRequest;
import com.urlshorter.dto.LinkAnalysisResponse;
import com.urlshorter.dto.RagAskRequest;
import com.urlshorter.dto.RagAskResponse;
import com.urlshorter.model.AppUser;
import com.urlshorter.service.AiLinkService;
import com.urlshorter.service.AuditService;
import com.urlshorter.service.CurrentUserService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiLinkService aiLinkService;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    public AiController(
            AiLinkService aiLinkService,
            CurrentUserService currentUserService,
            AuditService auditService) {
        this.aiLinkService = aiLinkService;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    @GetMapping("/status")
    public AiStatusResponse status() {
        return aiLinkService.getStatus();
    }

    @PostMapping("/analyze")
    @SecurityRequirement(name = "bearerAuth")
    public LinkAnalysisResponse analyze(
            @Valid @RequestBody AnalyzeUrlRequest request,
            HttpServletRequest servletRequest) {
        AppUser owner = currentUserService.requireCurrentUser();
        LinkAnalysisResponse response = aiLinkService.analyzeUrl(request.originalUrl());
        auditService.record("AI_ANALYZE", "SUCCESS", owner.getId(), owner.getUsername(),
                "URL", request.originalUrl(), servletRequest.getRemoteAddr(), "Analyzed URL metadata");
        return response;
    }

    @PostMapping("/ask")
    @SecurityRequirement(name = "bearerAuth")
    public RagAskResponse ask(
            @Valid @RequestBody RagAskRequest request,
            HttpServletRequest servletRequest) {
        AppUser owner = currentUserService.requireCurrentUser();
        String baseUrl = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        RagAskResponse response = aiLinkService.askOverLinks(owner, request.question(), request.topK(), baseUrl);
        auditService.record("AI_RAG_ASK", "SUCCESS", owner.getId(), owner.getUsername(),
                "RAG", "sources=" + response.sources().size(), servletRequest.getRemoteAddr(), "RAG question answered");
        return response;
    }

    @PostMapping("/chat")
    @SecurityRequirement(name = "bearerAuth")
    public AiChatResponse chat(
            @Valid @RequestBody AiChatRequest request,
            HttpServletRequest servletRequest) {
        AppUser owner = currentUserService.requireCurrentUser();
        String baseUrl = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        AiChatResponse response = aiLinkService.chatWithTools(
                owner, request.message(), request.conversationId(), baseUrl);
        String conversationId = (request.conversationId() == null || request.conversationId().isBlank())
                ? "default" : request.conversationId().trim();
        auditService.record("AI_CHAT", "SUCCESS", owner.getId(), owner.getUsername(),
                "SESSION", conversationId, servletRequest.getRemoteAddr(),
                "relatedLinks=" + response.relatedLinks().size());
        return response;
    }
}
