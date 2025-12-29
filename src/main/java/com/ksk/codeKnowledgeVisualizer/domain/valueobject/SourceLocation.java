package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import lombok.Builder;
import lombok.Value;

/**
 * ソースコード上の位置情報。
 */
@Value
@Builder
@JsonDeserialize(builder = SourceLocation.SourceLocationBuilder.class)
public class SourceLocation {

    String filePath;
    int startLine;
    int endLine;
    String className;
    String methodName;

    @JsonPOJOBuilder(withPrefix = "")
    public static class SourceLocationBuilder {
    }
}



