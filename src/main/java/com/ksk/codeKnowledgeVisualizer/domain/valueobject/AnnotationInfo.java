package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import java.util.Map;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import lombok.Builder;
import lombok.Value;

/**
 * アノテーション情報。
 * 例: @Service, @Entity(name = "...") など。
 */
@Value
@Builder
@JsonDeserialize(builder = AnnotationInfo.AnnotationInfoBuilder.class)
public class AnnotationInfo {

    String name;
    Map<String, String> attributes;

    @JsonPOJOBuilder(withPrefix = "")
    public static class AnnotationInfoBuilder {
    }
}



