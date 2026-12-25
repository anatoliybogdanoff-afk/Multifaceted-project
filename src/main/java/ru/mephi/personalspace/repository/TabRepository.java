package ru.mephi.personalspace.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mephi.personalspace.domain.Tab;
import java.util.List;

public interface TabRepository extends JpaRepository<Tab, Long> {
    List<Tab> findByVersion_IdOrderByPositionAscIdAsc(Long versionId);
    List<Tab> findByVersion_IdAndHiddenFalseOrderByPositionAscIdAsc(Long versionId);
}
