package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import lombok.Builder;
import lombok.Value;

/**
 * IR内での依存関係情報。
 * 現時点ではシンプルに依存先グループIDと説明のみを持つ。
 */
@Value
@Builder
@JsonDeserialize(builder = DependencyInfo.DependencyInfoBuilder.class)
public class DependencyInfo {

    String targetGroupId;
    String description;

    @JsonPOJOBuilder(withPrefix = "")
    public static class DependencyInfoBuilder {
    }
}


