package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import java.util.Map;

import lombok.Builder;
import lombok.Value;

/**
 * ナレッジベースに登録する 1 ドキュメントを表す値オブジェクト。
 *
 * - title: ナレッジベース上のタイトル
 * - content: Markdown 等の本文
 * - metadata: RAG 用のフィルタやラベルとなるメタデータ
 */
@Value
@Builder
public class KnowledgeDocument {

    String title;
    String content;
    Map<String, String> metadata;
}




