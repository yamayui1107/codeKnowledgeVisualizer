package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import java.util.Map;

import lombok.Builder;
import lombok.Value;

/**
 * アノテーション情報。
 * 例: @Service, @Entity(name = "...") など。
 */
@Value
@Builder
public class AnnotationInfo {

    String name;
    Map<String, String> attributes;
}


