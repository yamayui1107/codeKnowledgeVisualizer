package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import lombok.Builder;
import lombok.Value;

/**
 * ソースコード上の位置情報。
 */
@Value
@Builder
public class SourceLocation {

    String filePath;
    int startLine;
    int endLine;
    String className;
    String methodName;
}



