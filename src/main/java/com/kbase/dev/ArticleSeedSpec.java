package com.kbase.dev;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/**
 * One element of the local JSON seed file (see {@code kbase.seed.articles-file}). Rich markdown in JSON is
 * deferred to a later milestone; keep bodies short or use {@code \n} escapes as needed.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ArticleSeedSpec(String title, String content, String folderName, List<String> tags) {}
