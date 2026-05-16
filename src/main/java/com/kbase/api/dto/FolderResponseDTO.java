package com.kbase.api.dto;

import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class FolderResponseDTO {

    private Long id;
    private String name;
    private Long createdById;
    private Long updatedById;
    private Instant createdAt;
    private Instant updatedAt;
}
