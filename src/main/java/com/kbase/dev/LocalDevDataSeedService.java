package com.kbase.dev;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kbase.config.KbaseSeedProperties;
import com.kbase.model.Article;
import com.kbase.model.Folder;
import com.kbase.model.Tag;
import com.kbase.model.User;
import com.kbase.repository.ArticleRepository;
import com.kbase.repository.FolderRepository;
import com.kbase.repository.TagRepository;
import com.kbase.repository.UserRepository;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@Profile("local")
@RequiredArgsConstructor
public class LocalDevDataSeedService {

    private static final Logger log = LoggerFactory.getLogger(LocalDevDataSeedService.class);

    private static final List<String> DEFAULT_SEED_TAG_NAMES = List.of("seed", "readme");

    private final KbaseSeedProperties seedProperties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final FolderRepository folderRepository;
    private final ArticleRepository articleRepository;
    private final TagRepository tagRepository;
    private final ResourceLoader resourceLoader;
    private final ObjectMapper objectMapper;

    @Transactional
    public void seedIfNeeded() {
        User user = ensureDemoUser();
        List<ArticleSeedSpec> specs = loadArticleSpecs();
        for (ArticleSeedSpec spec : specs) {
            Folder folder = ensureFolder(user, effectiveFolderName(spec));
            ensureArticle(user, folder, spec);
        }
    }

    private List<ArticleSeedSpec> loadArticleSpecs() {
        String location = seedProperties.getArticlesFile();
        Resource resource = resourceLoader.getResource(location);
        if (!resource.exists()) {
            throw new IllegalStateException(
                    "kbase.seed.articles-file not found or not readable: " + location);
        }
        try (InputStream in = resource.getInputStream()) {
            List<ArticleSeedSpec> list = objectMapper.readValue(in, new TypeReference<List<ArticleSeedSpec>>() {});
            return list != null ? list : List.of();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to parse seed articles JSON: " + location, e);
        }
    }

    private String effectiveFolderName(ArticleSeedSpec spec) {
        if (spec.folderName() != null && !spec.folderName().isBlank()) {
            return spec.folderName().trim();
        }
        return seedProperties.getFolderName().trim();
    }

    private User ensureDemoUser() {
        String email = seedProperties.getDemoEmail().trim();
        return userRepository
                .findByEmailIgnoreCase(email)
                .orElseGet(
                        () -> {
                            User u = new User();
                            u.setEmail(email);
                            u.setPasswordHash(passwordEncoder.encode(seedProperties.getDemoPassword()));
                            User saved = userRepository.save(u);
                            log.info("Seeded demo user: {}", email);
                            return saved;
                        });
    }

    private Folder ensureFolder(User user, String folderName) {
        String name = folderName.trim();
        return folderRepository
                .findFirstByNameAndCreatedBy_IdOrderByIdAsc(name, user.getId())
                .orElseGet(
                        () -> {
                            Folder f = new Folder();
                            f.setName(name);
                            f.setCreatedBy(user);
                            f.setUpdatedBy(user);
                            Folder saved = folderRepository.save(f);
                            log.info("Seeded folder '{}' for user {}", name, user.getId());
                            return saved;
                        });
    }

    private void ensureArticle(User user, Folder folder, ArticleSeedSpec spec) {
        String title = spec.title() == null ? "" : spec.title().trim();
        if (title.isEmpty()) {
            log.warn("Skipping seed article row with blank title");
            return;
        }
        if (articleRepository.findFirstByTitleAndCreatedBy_IdOrderByIdAsc(title, user.getId()).isPresent()) {
            return;
        }
        String content = spec.content() == null ? "" : spec.content().trim();
        Article article = new Article();
        article.setCreatedBy(user);
        article.setUpdatedBy(user);
        article.setTitle(title);
        article.setContent(content);
        article.setFolder(folder);
        article = articleRepository.save(article);
        List<String> tagNames =
                spec.tags() == null || spec.tags().isEmpty() ? DEFAULT_SEED_TAG_NAMES : spec.tags();
        article.replaceTagLinks(resolveTags(tagNames), user);
        articleRepository.save(article);
        log.info("Seeded article '{}' for user {}", title, user.getId());
    }

    /** Same pattern as {@link com.kbase.service.ArticleService#resolveTags}: trim, dedupe, get-or-create {@link Tag}. */
    private List<Tag> resolveTags(List<String> tagStrings) {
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
            Tag tag = tagRepository.findByName(v).orElseGet(() -> tagRepository.save(new Tag(v)));
            out.add(tag);
        }
        return out;
    }
}
