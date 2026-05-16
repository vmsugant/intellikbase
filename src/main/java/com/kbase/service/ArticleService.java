package com.kbase.service;

import com.kbase.api.dto.ArticleResponseDTO;
import com.kbase.api.request.ArticleRequest;
import com.kbase.kafka.ArticleEventProducer;
import com.kbase.kafka.event.ArticleDeletedEvent;
import com.kbase.model.Article;
import com.kbase.model.Folder;
import com.kbase.model.User;
import com.kbase.model.Tag;
import com.kbase.repository.ArticleRepository;
import com.kbase.repository.FolderRepository;
import com.kbase.repository.TagRepository;
import com.kbase.repository.UserRepository;
import com.kbase.security.CurrentUserService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ArticleService {

    private final ArticleRepository articleRepository;
    private final FolderRepository folderRepository;
    private final UserRepository userRepository;
    private final TagRepository tagRepository;
    private final CurrentUserService currentUserService;
    private final ArticleEventProducer articleEventProducer;

    @Transactional(readOnly = true)
    public Page<ArticleResponseDTO> index(Pageable pageable) {
        return articleRepository.findAllByOrderByUpdatedAtDesc(pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public ArticleResponseDTO get(Long articleId) {
        Article a = articleRepository
                .findById(articleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Article not found"));
        return toResponse(a);
    }

    @Transactional
    public ArticleResponseDTO create(ArticleRequest req) {
        Long userId = currentUserService.requireUserId();
        User user = userRepository
                .findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Article article = new Article();
        article.setCreatedBy(user);
        article.setUpdatedBy(user);
        article.setTitle(req.getTitle().trim());
        article.setContent(req.getContent());
        article.setFolder(resolveFolder(userId, req.getFolderId()));
        article = articleRepository.save(article);
        article.replaceTagLinks(resolveTags(req.getTags()), user);
        article = articleRepository.save(article);
        return toResponse(article);
    }

    @Transactional
    public ArticleResponseDTO update(Long articleId, ArticleRequest req) {
        Long userId = currentUserService.requireUserId();
        User user = userRepository
                .findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Article article = articleRepository
                .findByIdAndCreatedBy_Id(articleId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Article not found"));
        article.setTitle(req.getTitle().trim());
        article.setContent(req.getContent());
        article.setFolder(resolveFolder(userId, req.getFolderId()));
        article.setUpdatedBy(user);
        article.replaceTagLinks(resolveTags(req.getTags()), user);
        article = articleRepository.save(article);
        return toResponse(article);
    }

    @Transactional
    public void delete(Long articleId) {
        Long userId = currentUserService.requireUserId();
        Article article = articleRepository
                .findByIdAndCreatedBy_Id(articleId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Article not found"));

        String title = article.getTitle();
        articleRepository.delete(article);

        // Publish after the DB delete succeeds — consumer will audit/react asynchronously.
        articleEventProducer.publishDeleted(new ArticleDeletedEvent(articleId, title, userId, Instant.now()));
    }

    /**
     * Deduped, trimmed tag strings → persisted {@link Tag} rows ({@link Tag#getCreatedAt()} is when the tag
     * first appeared in the system). Ordering preserved for link creation.
     */
    private List<Tag> resolveTags(List<String> tagStrings) {
        if (tagStrings == null || tagStrings.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        List<Tag> out = new ArrayList<>();
        for (String t : tagStrings) {
            if (t == null || t.isBlank()) {
                continue;
            }
            String v = t.trim();
            if (!seen.add(v)) {
                continue;
            }
            Tag tag = tagRepository
                    .findByName(v)
                    .orElseGet(() -> tagRepository.save(new Tag(v)));
            out.add(tag);
        }
        return out;
    }

    private Folder resolveFolder(Long userId, Long folderId) {
        if (folderId == null) {
            return null;
        }
        return folderRepository
                .findByIdAndCreatedBy_Id(folderId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Folder not found"));
    }

    private ArticleResponseDTO toResponse(Article a) {
        ArticleResponseDTO dto = new ArticleResponseDTO();
        dto.setId(a.getId());
        dto.setTitle(a.getTitle());
        dto.setContent(a.getContent());
        dto.setFolderId(a.getFolder() != null ? a.getFolder().getId() : null);
        dto.setTags(a.getTagValuesSorted());
        dto.setCreatedById(a.getCreatedBy().getId());
        dto.setUpdatedById(a.getUpdatedBy().getId());
        dto.setCreatedAt(a.getCreatedAt());
        dto.setUpdatedAt(a.getUpdatedAt());
        return dto;
    }
}
