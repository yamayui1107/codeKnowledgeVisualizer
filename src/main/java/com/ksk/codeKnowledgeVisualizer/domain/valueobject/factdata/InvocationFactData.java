package com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata;

import java.util.List;

import com.ksk.codeKnowledgeVisualizer.domain.valueobject.MethodReference;

import lombok.Builder;
import lombok.Value;

/**
 * 呼び出しFactデータ。
 */
@Value
@Builder
public class InvocationFactData implements FactData {

    MethodReference caller;
    MethodReference callee;
    List<String> arguments;
    boolean isStatic;
}


