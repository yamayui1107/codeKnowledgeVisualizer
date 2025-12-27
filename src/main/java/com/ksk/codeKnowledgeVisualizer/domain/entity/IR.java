package com.ksk.codeKnowledgeVisualizer.domain.entity;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.BoundaryInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ComponentInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ConstraintInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.DependencyInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Question;

import lombok.Builder;
import lombok.Value;

/**
 * Factグループから生成されたIR（中間表現）。
 */
@Value
@Builder
@JsonDeserialize(builder = IR.IRBuilder.class)
public class IR {

    String id;
    String version;
    LocalDateTime createdAt;
    LocalDateTime updatedAt;

    // 基本情報
    String groupId;
    String name;

    // 意味情報（LLM生成）
    String responsibility;
    String behavior;
    String intent;
    List<String> risks;

    // 構成情報（Factベース）
    List<ComponentInfo> components;
    List<BoundaryInfo> boundaries;
    List<ConstraintInfo> constraints;

    // 関連情報
    List<DependencyInfo> dependencies;

    // 元データ参照
    List<String> factIds;

    // QA情報
    List<Question> questions;
    List<String> qaEntryIds;

    // RAG用
    String embeddingText;

    @JsonPOJOBuilder(withPrefix = "")
    public static class IRBuilder {
    }
}


