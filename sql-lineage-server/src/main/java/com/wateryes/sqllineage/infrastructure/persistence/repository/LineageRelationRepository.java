package com.wateryes.sqllineage.infrastructure.persistence.repository;

import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LineageRelationRepository extends JpaRepository<LineageRelationEntity, Long> {

    List<LineageRelationEntity> findByAnalysisId(Long analysisId);

    void deleteByAnalysisId(Long analysisId);
}
