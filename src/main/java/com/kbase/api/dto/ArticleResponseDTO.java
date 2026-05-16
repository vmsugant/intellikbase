package com.kbase.api.dto;

import java.time.Instant;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ArticleResponseDTO {

    private Long id;
    private String title;
    private String content;
    private Long folderId;
    private List<String> tags;
    private Long createdById;
    private Long updatedById;
    private Instant createdAt;
    private Instant updatedAt;
}
