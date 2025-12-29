package com.ksk.codeKnowledgeVisualizer.domain.repository;

import java.util.List;
import java.util.Optional;

import com.ksk.codeKnowledgeVisualizer.domain.entity.IR;

public interface IRRepository {

    void save(IR ir);

    Optional<IR> findById(String id);

    List<IR> findAll();
}





