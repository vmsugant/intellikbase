package com.kbase.service;

import com.kbase.api.dto.FolderResponseDTO;
import com.kbase.api.request.FolderRequest;
import com.kbase.model.Folder;
import com.kbase.model.User;
import com.kbase.repository.ArticleRepository;
import com.kbase.repository.FolderRepository;
import com.kbase.repository.UserRepository;
import com.kbase.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class FolderService {

    private final FolderRepository folderRepository;
    private final ArticleRepository articleRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;

    @Transactional(readOnly = true)
    public Page<FolderResponseDTO> list(Pageable pageable) {
        return folderRepository.findAllByOrderByNameAsc(pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public FolderResponseDTO get(Long folderId) {
        Folder f = folderRepository
                .findById(folderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Folder not found"));
        return toResponse(f);
    }

    @Transactional
    public FolderResponseDTO create(FolderRequest req) {
        Long userId = currentUserService.requireUserId();
        User user = userRepository
                .findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Folder folder = new Folder();
        folder.setName(req.getName().trim());
        folder.setCreatedBy(user);
        folder.setUpdatedBy(user);
        folder = folderRepository.save(folder);
        return toResponse(folder);
    }

    @Transactional
    public FolderResponseDTO update(Long folderId, FolderRequest req) {
        Long userId = currentUserService.requireUserId();
        User user = userRepository
                .findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Folder folder = folderRepository
                .findByIdAndCreatedBy_Id(folderId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Folder not found"));
        folder.setName(req.getName().trim());
        folder.setUpdatedBy(user);
        folder = folderRepository.save(folder);
        return toResponse(folder);
    }

    @Transactional
    public void delete(Long folderId) {
        Long userId = currentUserService.requireUserId();
        Folder toDelete = folderRepository
                .findByIdAndCreatedBy_Id(folderId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Folder not found"));
        if (articleRepository.countByFolder_Id(folderId) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Folder still contains articles");
        }
        folderRepository.delete(toDelete);
    }

    private FolderResponseDTO toResponse(Folder f) {
        FolderResponseDTO dto = new FolderResponseDTO();
        dto.setId(f.getId());
        dto.setName(f.getName());
        dto.setCreatedById(f.getCreatedBy().getId());
        dto.setUpdatedById(f.getUpdatedBy().getId());
        dto.setCreatedAt(f.getCreatedAt());
        dto.setUpdatedAt(f.getUpdatedAt());
        return dto;
    }
}
