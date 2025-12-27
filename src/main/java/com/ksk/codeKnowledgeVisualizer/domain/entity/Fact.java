package com.ksk.codeKnowledgeVisualizer.domain.entity;

import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactMetadata;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.FactData;

import lombok.Builder;
import lombok.Value;

/**
 * 静的解析で抽出された1つのFactを表すドメインエンティティ。
 */
@Value
@Builder
public class Fact {

    String id;
    FactType type;
    SourceLocation sourceLocation;
    FactData data;
    FactMetadata metadata;
}


