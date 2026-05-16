package com.kbase.repository;

import com.kbase.model.Article;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ArticleRepository extends JpaRepository<Article, Long> {

    List<Article> findAllByCreatedBy_IdOrderByUpdatedAtDesc(Long createdById);

    List<Article> findAllByOrderByUpdatedAtDesc();

    Page<Article> findAllByOrderByUpdatedAtDesc(Pageable pageable);

    Optional<Article> findByIdAndCreatedBy_Id(Long id, Long createdById);

    long countByFolder_Id(Long folderId);

    Optional<Article> findFirstByTitleAndCreatedBy_IdOrderByIdAsc(String title, Long createdById);
}
