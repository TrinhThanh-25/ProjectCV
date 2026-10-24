package com.example.demo.media.repository;

import com.example.demo.media.entity.ImageUpload;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface ImageUploadRepository extends JpaRepository<ImageUpload, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ImageUpload> findForUpdateById(Long imageId);

}
