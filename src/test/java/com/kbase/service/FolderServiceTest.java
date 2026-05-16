package com.kbase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbase.api.dto.FolderResponseDTO;
import com.kbase.api.request.FolderRequest;
import com.kbase.model.Folder;
import com.kbase.model.User;
import com.kbase.repository.ArticleRepository;
import com.kbase.repository.FolderRepository;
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
class FolderServiceTest {

    @Mock private FolderRepository folderRepository;
    @Mock private ArticleRepository articleRepository;
    @Mock private UserRepository userRepository;

    private FolderService folderService;

    private User user1;
    private Instant fixedInstant;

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
        folderService =
                new FolderService(
                        folderRepository, articleRepository, userRepository, new FixedUserIdService(1L));
        fixedInstant = Instant.parse("2026-01-15T12:00:00Z");
        user1 = new User();
        user1.setEmail("a@b.com");
        user1.setPasswordHash("hash");
        ReflectionTestUtils.setField(user1, "id", 1L);
        ReflectionTestUtils.setField(user1, "createdAt", fixedInstant);
        ReflectionTestUtils.setField(user1, "updatedAt", fixedInstant);
    }

    @Test
    void list_mapsPage() {
        Pageable pageable = PageRequest.of(0, 20);
        Folder f = folderWithId(3L, user1, "Docs");
        when(folderRepository.findAllByOrderByNameAsc(pageable))
                .thenReturn(new PageImpl<>(List.of(f), pageable, 1));

        Page<FolderResponseDTO> page = folderService.list(pageable);

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().getFirst().getName()).isEqualTo("Docs");
        assertThat(page.getContent().getFirst().getId()).isEqualTo(3L);
    }

    @Test
    void get_returnsDtoWhenFound() {
        Folder f = folderWithId(8L, user1, "Work");
        when(folderRepository.findById(8L)).thenReturn(Optional.of(f));

        FolderResponseDTO dto = folderService.get(8L);

        assertThat(dto.getId()).isEqualTo(8L);
        assertThat(dto.getName()).isEqualTo("Work");
        assertThat(dto.getCreatedById()).isEqualTo(1L);
    }

    @Test
    void get_throws404WhenMissing() {
        when(folderRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> folderService.get(99L))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);
    }

    @Test
    void create_persistsFolder() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user1));
        when(folderRepository.save(any(Folder.class)))
                .thenAnswer(
                        inv -> {
                            Folder folder = inv.getArgument(0);
                            ReflectionTestUtils.setField(folder, "id", 40L);
                            ReflectionTestUtils.setField(folder, "createdAt", fixedInstant);
                            ReflectionTestUtils.setField(folder, "updatedAt", fixedInstant);
                            return folder;
                        });

        FolderRequest req = new FolderRequest();
        req.setName("  My folder  ");

        FolderResponseDTO dto = folderService.create(req);

        assertThat(dto.getName()).isEqualTo("My folder");
        assertThat(dto.getId()).isEqualTo(40L);
        verify(folderRepository).save(any(Folder.class));
    }

    @Test
    void create_throwsWhenUserMissing() {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        FolderRequest req = new FolderRequest();
        req.setName("x");

        assertThatThrownBy(() -> folderService.create(req))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);
        verify(folderRepository, never()).save(any());
    }

    @Test
    void update_throwsWhenNotOwner() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user1));
        when(folderRepository.findByIdAndCreatedBy_Id(5L, 1L)).thenReturn(Optional.empty());

        FolderRequest req = new FolderRequest();
        req.setName("n");

        assertThatThrownBy(() -> folderService.update(5L, req))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);
    }

    @Test
    void update_persistsName() {
        Folder existing = folderWithId(5L, user1, "old");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user1));
        when(folderRepository.findByIdAndCreatedBy_Id(5L, 1L)).thenReturn(Optional.of(existing));
        when(folderRepository.save(eq(existing))).thenReturn(existing);

        FolderRequest req = new FolderRequest();
        req.setName("renamed");

        FolderResponseDTO dto = folderService.update(5L, req);

        assertThat(dto.getName()).isEqualTo("renamed");
        assertThat(existing.getName()).isEqualTo("renamed");
        verify(folderRepository).save(existing);
    }

    @Test
    void delete_throws409WhenFolderHasArticles() {
        Folder toDelete = folderWithId(5L, user1, "f");
        when(folderRepository.findByIdAndCreatedBy_Id(5L, 1L)).thenReturn(Optional.of(toDelete));
        when(articleRepository.countByFolder_Id(5L)).thenReturn(2L);

        assertThatThrownBy(() -> folderService.delete(5L))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.CONFLICT);
        verify(folderRepository, never()).delete(any());
    }

    @Test
    void delete_removesWhenEmpty() {
        Folder toDelete = folderWithId(5L, user1, "f");
        when(folderRepository.findByIdAndCreatedBy_Id(5L, 1L)).thenReturn(Optional.of(toDelete));
        when(articleRepository.countByFolder_Id(5L)).thenReturn(0L);

        folderService.delete(5L);

        verify(folderRepository).delete(toDelete);
    }

    @Test
    void delete_throws404WhenNotOwner() {
        when(folderRepository.findByIdAndCreatedBy_Id(5L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> folderService.delete(5L))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);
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
}
