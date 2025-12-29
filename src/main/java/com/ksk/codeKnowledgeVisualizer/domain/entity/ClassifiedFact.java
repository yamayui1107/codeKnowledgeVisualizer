package com.ksk.codeKnowledgeVisualizer.domain.entity;

import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactCategory;

import lombok.Builder;
import lombok.Value;

/**
 * 分類済みのFact。
 */
@Value
@Builder
public class ClassifiedFact {

    Fact fact;
    FactCategory category;
    double confidence;
}





