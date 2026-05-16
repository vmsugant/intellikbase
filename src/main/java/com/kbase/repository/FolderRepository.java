package com.kbase.repository;

import com.kbase.model.Folder;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FolderRepository extends JpaRepository<Folder, Long> {

    List<Folder> findAllByCreatedBy_IdOrderByNameAsc(Long createdById);

    List<Folder> findAllByOrderByNameAsc();

    Page<Folder> findAllByOrderByNameAsc(Pageable pageable);

    Optional<Folder> findByIdAndCreatedBy_Id(Long id, Long createdById);

    Optional<Folder> findFirstByNameAndCreatedBy_IdOrderByIdAsc(String name, Long createdById);
}
