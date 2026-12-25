package ru.mephi.personalspace.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mephi.personalspace.domain.ContentBlock;
import java.util.List;

public interface ContentBlockRepository extends JpaRepository<ContentBlock, Long> {
    List<ContentBlock> findByTab_IdOrderByPositionAscIdAsc(Long tabId);
}
