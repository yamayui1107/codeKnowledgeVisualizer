package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import lombok.Builder;
import lombok.Value;

/**
 * JPA等のカラムマッピング情報。
 */
@Value
@Builder
public class ColumnMapping {

    String tableName;
    String columnName;
    boolean id;
    boolean nullable;
}


