package com.kbase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbase.api.dto.ArticleResponseDTO;
import com.kbase.api.request.ArticleRequest;
import com.kbase.kafka.ArticleEventProducer;
import com.kbase.model.Article;
import com.kbase.model.Folder;
import com.kbase.model.Tag;
import com.kbase.model.User;
import com.kbase.repository.ArticleRepository;
import com.kbase.repository.FolderRepository;
import com.kbase.repository.TagRepository;
import com.kbase.repository.UserRepository;
import com.kbase.security.CurrentUserService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ArticleServiceTest {

    @Mock private ArticleRepository articleRepository;
    @Mock private FolderRepository folderRepository;
    @Mock private UserRepository userRepository;
    @Mock private TagRepository tagRepository;
    @Mock private ArticleEventProducer articleEventProducer;

    private ArticleService articleService;

    private User user1;
    private Instant fixedInstant;

    /** Avoids mocking {@link CurrentUserService} (Mockito inline agent issues on some JDKs). */
    private static final class FixedUserIdService extends CurrentUserService {
        private final long userId;

        FixedUserIdService(long userId) {
            this.userId = userId;
        }

        @Override
        public Long requireUserId() {
            return userId;
        }
    }

    @BeforeEach
    void setUp() {
        articleService =
                new ArticleService(
                        articleRepository,
                        folderRepository,
                        userRepository,
                        tagRepository,
                        new FixedUserIdService(1L),
                        articleEventProducer);
        fixedInstant = Instant.parse("2026-01-15T12:00:00Z");
        user1 = new User();
        user1.setEmail("a@b.com");
        user1.setPasswordHash("hash");
        ReflectionTestUtils.setField(user1, "id", 1L);
        ReflectionTestUtils.setField(user1, "createdAt", fixedInstant);
        ReflectionTestUtils.setField(user1, "updatedAt", fixedInstant);
    }

    @Test
    void index_mapsPage() {
        Pageable pageable = PageRequest.of(0, 20);
        Article a = articleWithId(10L, user1, null, "T", "C");
        when(articleRepository.findAllByOrderByUpdatedAtDesc(pageable))
                .thenReturn(new PageImpl<>(List.of(a), pageable, 1));

        Page<ArticleResponseDTO> page = articleService.index(pageable);

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().getFirst().getTitle()).isEqualTo("T");
        assertThat(page.getContent().getFirst().getId()).isEqualTo(10L);
    }

    @Test
    void get_returnsDtoWhenFound() {
        Article a = articleWithId(5L, user1, null, "Hello", "Body");
        when(articleRepository.findById(5L)).thenReturn(Optional.of(a));

        ArticleResponseDTO dto = articleService.get(5L);

        assertThat(dto.getId()).isEqualTo(5L);
        assertThat(dto.getTitle()).isEqualTo("Hello");
        assertThat(dto.getContent()).isEqualTo("Body");
        assertThat(dto.getCreatedById()).isEqualTo(1L);
    }

    @Test
    void get_throws404WhenMissing() {
        when(articleRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> articleService.get(99L))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);
    }

    @Test
    void create_persistsArticleWithoutFolderOrTags() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user1));
        when(articleRepository.save(any(Article.class)))
                .thenAnswer(
                        inv -> {
                            Article a = inv.getArgument(0);
                            stampArticleTimestamps(a);
                            if (a.getId() == null) {
                                ReflectionTestUtils.setField(a, "id", 100L);
                            }
                            return a;
                        });

        ArticleRequest req = new ArticleRequest();
        req.setTitle("  Title  ");
        req.setContent("content");
        req.setFolderId(null);
        req.setTags(null);

        ArticleResponseDTO dto = articleService.create(req);

        assertThat(dto.getTitle()).isEqualTo("Title");
        assertThat(dto.getContent()).isEqualTo("content");
        assertThat(dto.getFolderId()).isNull();
        verify(articleRepository, times(2)).save(any(Article.class));
        verify(folderRepository, never()).findByIdAndCreatedBy_Id(any(), any());
    }

    @Test
    void create_throwsWhenUserMissing() {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        ArticleRequest req = new ArticleRequest();
        req.setTitle("t");
        req.setContent("c");

        assertThatThrownBy(() -> articleService.create(req))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);
        verify(articleRepository, never()).save(any());
    }

    @Test
    void create_resolvesFolderWhenFolderIdPresent() {
        Folder folder = folderWithId(7L, user1, "F");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user1));
        when(folderRepository.findByIdAndCreatedBy_Id(7L, 1L)).thenReturn(Optional.of(folder));
        when(articleRepository.save(any(Article.class)))
                .thenAnswer(
                        inv -> {
                            Article a = inv.getArgument(0);
                            stampArticleTimestamps(a);
                            if (a.getId() == null) {
                                ReflectionTestUtils.setField(a, "id", 200L);
                            }
                            return a;
                        });

        ArticleRequest req = new ArticleRequest();
        req.setTitle("t");
        req.setContent("c");
        req.setFolderId(7L);

        ArticleResponseDTO dto = articleService.create(req);

        assertThat(dto.getFolderId()).isEqualTo(7L);
    }

    @Test
    void create_throwsWhenFolderNotOwned() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user1));
        when(folderRepository.findByIdAndCreatedBy_Id(7L, 1L)).thenReturn(Optional.empty());

        ArticleRequest req = new ArticleRequest();
        req.setTitle("t");
        req.setContent("c");
        req.setFolderId(7L);

        assertThatThrownBy(() -> articleService.create(req))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);
    }

    @Test
    void create_resolvesNewTag() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user1));
        when(tagRepository.findByName("alpha")).thenReturn(Optional.empty());
        when(tagRepository.save(any(Tag.class)))
                .thenAnswer(
                        inv -> {
                            Tag t = inv.getArgument(0);
                            ReflectionTestUtils.setField(t, "id", 50L);
                            ReflectionTestUtils.setField(t, "createdAt", fixedInstant);
                            ReflectionTestUtils.setField(t, "updatedAt", fixedInstant);
                            return t;
                        });
        when(articleRepository.save(any(Article.class)))
                .thenAnswer(
                        inv -> {
                            Article a = inv.getArgument(0);
                            stampArticleTimestamps(a);
                            if (a.getId() == null) {
                                ReflectionTestUtils.setField(a, "id", 300L);
                            }
                            return a;
                        });

        ArticleRequest req = new ArticleRequest();
        req.setTitle("t");
        req.setContent("c");
        req.setTags(List.of("alpha"));

        ArticleResponseDTO dto = articleService.create(req);

        assertThat(dto.getTags()).containsExactly("alpha");
        verify(tagRepository).save(any(Tag.class));
    }

    @Test
    void update_throwsWhenNotOwner() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user1));
        when(articleRepository.findByIdAndCreatedBy_Id(5L, 1L)).thenReturn(Optional.empty());

        ArticleRequest req = new ArticleRequest();
        req.setTitle("n");
        req.setContent("b");

        assertThatThrownBy(() -> articleService.update(5L, req))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);
    }

    @Test
    void update_persistsChanges() {
        Article existing = articleWithId(5L, user1, null, "old", "oldc");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user1));
        when(articleRepository.findByIdAndCreatedBy_Id(5L, 1L)).thenReturn(Optional.of(existing));
        when(articleRepository.save(eq(existing))).thenReturn(existing);

        ArticleRequest req = new ArticleRequest();
        req.setTitle("new");
        req.setContent("newc");

        ArticleResponseDTO dto = articleService.update(5L, req);

        assertThat(dto.getTitle()).isEqualTo("new");
        assertThat(existing.getTitle()).isEqualTo("new");
        assertThat(existing.getContent()).isEqualTo("newc");
        verify(articleRepository).save(existing);
    }

    @Test
    void delete_throwsWhenNotOwner() {
        when(articleRepository.findByIdAndCreatedBy_Id(5L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> articleService.delete(5L))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);
        verify(articleRepository, never()).delete(any());
    }

    @Test
    void delete_removesArticle() {
        Article existing = articleWithId(5L, user1, null, "t", "c");
        when(articleRepository.findByIdAndCreatedBy_Id(5L, 1L)).thenReturn(Optional.of(existing));

        articleService.delete(5L);

        verify(articleRepository).delete(existing);
    }

    private Article articleWithId(long id, User user, Folder folder, String title, String content) {
        Article a = new Article();
        a.setCreatedBy(user);
        a.setUpdatedBy(user);
        a.setFolder(folder);
        a.setTitle(title);
        a.setContent(content);
        ReflectionTestUtils.setField(a, "id", id);
        stampArticleTimestamps(a);
        return a;
    }

    private Folder folderWithId(long id, User user, String name) {
        Folder f = new Folder();
        f.setName(name);
        f.setCreatedBy(user);
        f.setUpdatedBy(user);
        ReflectionTestUtils.setField(f, "id", id);
        ReflectionTestUtils.setField(f, "createdAt", fixedInstant);
        ReflectionTestUtils.setField(f, "updatedAt", fixedInstant);
        return f;
    }

    private void stampArticleTimestamps(Article a) {
        ReflectionTestUtils.setField(a, "createdAt", fixedInstant);
        ReflectionTestUtils.setField(a, "updatedAt", fixedInstant);
    }
}
