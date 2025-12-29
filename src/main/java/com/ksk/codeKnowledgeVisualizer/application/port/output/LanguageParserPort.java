package com.ksk.codeKnowledgeVisualizer.application.port.output;

import java.nio.file.Path;
import java.util.List;

import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;

/**
 * ソースコードを解析して Fact を生成するための言語パーサーポート。
 * 設計ドキュメントの LanguageParserPort に対応。
 */
public interface LanguageParserPort {

    /**
     * 対応する言語ID（例: "java"）。
     */
    String getLanguageId();

    /**
     * 指定されたソースコードディレクトリを解析し、Fact の一覧を返す。
     */
    List<Fact> parse(Path sourcePath);
}





