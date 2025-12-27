package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import lombok.Builder;
import lombok.Value;

/**
 * メソッド参照（呼び出し元・呼び出し先）を表す値オブジェクト。
 */
@Value
@Builder
public class MethodReference {

    String className;
    String methodName;
}


