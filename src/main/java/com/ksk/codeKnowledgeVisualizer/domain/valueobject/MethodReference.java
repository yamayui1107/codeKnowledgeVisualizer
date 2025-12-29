package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import lombok.Builder;
import lombok.Value;

/**
 * メソッド参照（呼び出し元・呼び出し先）を表す値オブジェクト。
 */
@Value
@Builder
@JsonDeserialize(builder = MethodReference.MethodReferenceBuilder.class)
public class MethodReference {

    String className;
    String methodName;

    @JsonPOJOBuilder(withPrefix = "")
    public static class MethodReferenceBuilder {
    }
}



