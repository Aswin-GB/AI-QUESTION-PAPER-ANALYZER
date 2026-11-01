package com.paperiq.repository;

import com.paperiq.domain.PaperAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface PaperAnalysisRepository extends JpaRepository<PaperAnalysis, UUID> {
    List<PaperAnalysis> findTop8ByOrderByAnalyzedAtDesc();
    List<PaperAnalysis> findByPaperNameContainingIgnoreCaseOrderByAnalyzedAtDesc(String paperName);
}
