package com.ksk.codeKnowledgeVisualizer.domain.repository;

import java.util.List;
import java.util.Optional;

import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;

public interface FactRepository {

    void save(Fact fact);

    void saveAll(List<Fact> facts);

    Optional<Fact> findById(String id);

    List<Fact> findBySourcePath(String sourcePath);

    List<Fact> findAll();
}





