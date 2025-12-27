package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import java.time.LocalDateTime;

import lombok.Builder;
import lombok.Value;

/**
 * Factに付随するメタデータ。
 */
@Value
@Builder
public class FactMetadata {

    LocalDateTime extractedAt;
    String language;
    String version;
}


