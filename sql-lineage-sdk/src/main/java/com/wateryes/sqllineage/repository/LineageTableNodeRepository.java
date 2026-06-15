package com.wateryes.sqllineage.repository;

import com.wateryes.sqllineage.entity.LineageTableNodeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LineageTableNodeRepository extends JpaRepository<LineageTableNodeEntity, Long> {

    List<LineageTableNodeEntity> findByAnalysisId(Long analysisId);

    void deleteByAnalysisId(Long analysisId);
}
