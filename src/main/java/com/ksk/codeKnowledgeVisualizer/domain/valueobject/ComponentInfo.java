package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import lombok.Builder;
import lombok.Value;

/**
 * IR内でのコンポーネント情報。
 */
@Value
@Builder
@JsonDeserialize(builder = ComponentInfo.ComponentInfoBuilder.class)
public class ComponentInfo {

    String name;
    ComponentType type;
    String role;
    SpringComponentType springComponentType;

    @JsonPOJOBuilder(withPrefix = "")
    public static class ComponentInfoBuilder {
    }
}


