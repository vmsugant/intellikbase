package com.kbase.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ArticleRequest {

    @NotBlank
    @Size(max = 500)
    private String title;

    @NotBlank
    private String content;

    private Long folderId;

    private List<@Size(max = 100) String> tags;
}
