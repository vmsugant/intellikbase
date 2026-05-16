package com.kbase.api;

import com.kbase.api.dto.FolderResponseDTO;
import com.kbase.api.request.FolderRequest;
import com.kbase.service.FolderService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/folders")
@RequiredArgsConstructor
public class FolderController {

    private final FolderService folderService;

    @GetMapping
    Page<FolderResponseDTO> list(
            @PageableDefault(size = 20, sort = "name", direction = Sort.Direction.ASC) Pageable pageable) {
        return folderService.list(pageable);
    }

    @GetMapping("/{id}")
    FolderResponseDTO get(@PathVariable("id") Long id) {
        return folderService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    FolderResponseDTO create(@Valid @RequestBody FolderRequest request) {
        return folderService.create(request);
    }

    @PutMapping("/{id}")
    FolderResponseDTO update(@PathVariable("id") Long id, @Valid @RequestBody FolderRequest request) {
        return folderService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable("id") Long id) {
        folderService.delete(id);
    }
}
