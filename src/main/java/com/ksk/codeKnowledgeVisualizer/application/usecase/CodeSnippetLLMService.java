package com.ksk.codeKnowledgeVisualizer.application.usecase;

/**
 * コードスニペット（クラス／メソッド単位）の自然言語サマリを生成するユースケース。
 *
 * 入力にはコード本体と、関連する IR / Fact 由来の構造情報のみを渡し、
 * ビジネス的な解釈や事実の生成は LLM に任せすぎないようにすることを想定する。
 */
public interface CodeSnippetLLMService {

    /**
     * コードスニペットの短い自然言語サマリを生成する。
     *
     * @param fqcn           対象クラス／メソッドの FQCN（メソッドの場合は Class#method など）
     * @param code           対象のソースコード断片
     * @param groupName      所属グループ名（存在しない場合は空文字可）
     * @param componentType  コンポーネント種別（Controller/Service/...）
     * @param boundaryTypes  関連する境界種別（DB/REST/MQ 等）をカンマ区切りで表現した文字列
     * @return               2〜5 行程度の日本語サマリ
     */
    String summarizeSnippet(String fqcn, String code, String groupName, String componentType, String boundaryTypes);
}




