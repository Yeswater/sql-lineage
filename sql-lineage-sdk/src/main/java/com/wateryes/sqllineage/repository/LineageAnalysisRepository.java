package com.wateryes.sqllineage.repository;

import com.wateryes.sqllineage.entity.LineageAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LineageAnalysisRepository extends JpaRepository<LineageAnalysis, Long> {

    List<LineageAnalysis> findAllByOrderByCreatedAtDesc();
}
