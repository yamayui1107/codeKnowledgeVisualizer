package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import java.time.LocalDateTime;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import lombok.Builder;
import lombok.Value;

/**
 * Factに付随するメタデータ。
 */
@Value
@Builder
@JsonDeserialize(builder = FactMetadata.FactMetadataBuilder.class)
public class FactMetadata {

    LocalDateTime extractedAt;
    String language;
    String version;

    @JsonPOJOBuilder(withPrefix = "")
    public static class FactMetadataBuilder {
    }
}



