# Code Knowledge Visualizer

Java ソースコードから静的解析で「事実（Fact）」を抽出し、Fact の分類・グルーピング・LLM による意味づけを行って **IR（中間表現）** を生成するツールです。  
設計書が存在しないレガシー Java システムの引き継ぎを楽にし、「何を聞けばいいか」を明確にすることを目的としています。

---

## 機能概要

- **Java 静的解析による Fact 抽出**
  - パッケージ / クラス / インターフェース / 列挙型
  - メソッド呼び出し / コンストラクタ呼び出し / static 呼び出し
  - フィールド / 引数 / 戻り値 / JPA エンティティ
  - JDBC / JPA / REST Client / ファイル I/O / MQ などの境界
  - `@Transactional` / `try-catch` などの制約
- **Fact 分類**
  - `FactType` を 5 つの `FactCategory`（STRUCTURE / INVOCATION / DATA / BOUNDARY / CONSTRAINT）にルールベースで分類
- **Fact グルーピング**
  - 呼び出しグラフに基づき、Controller などのエントリポイントを起点に「人が理解できる単位」の `FactGroup` を形成
  - グループ名付与・グループ間依存関係の設定
- **LLM による意味づけ・質問生成**
  - 各 `FactGroup` ごとに責務の要約（`Summary`）と「確認すべき質問（`Question`）」を生成
  - 現在は **Ollama** を LLM プロバイダとして利用
- **IR（Intermediate Representation）生成**
  - Fact ベース情報（構成要素 / 境界 / 制約 / 依存関係 / factIds）と LLM 生成情報（responsibility, behavior, intent, risks, questions）を統合した `IR` を生成
- **JSON ファイルによる永続化**
  - `JsonFileFactRepository` による Fact の保存
  - `JsonFileIRRepository` による IR の保存

---

## アーキテクチャ

- **クリーンアーキテクチャ風 4 レイヤ**
  - `domain`: `Fact`, `FactGroup`, `IR` などのドメインエンティティと `FactType` / `FactCategory` 等の値オブジェクト
  - `application`: `IRGenerator` や `LanguageParserPort` / `LLMServicePort` などのユースケース・ポート
  - `infrastructure`: JavaParser ベースの静的解析、ルールベース分類、グルーピング、Ollama 連携、JSON ストレージなどの具象実装
  - `presentation`: CLI エントリポイント `AnalyzerCLI`
- **主な外部ライブラリ**
  - Spring Boot 3.x
  - JavaParser
  - Jackson（`jackson-databind` + `jackson-datatype-jsr310`）
  - jqwik（Property-based Testing）
  - Lombok

詳細な設計は `.kiro/specs/code-knowledge-visualizer/design.md` を参照してください。

---

## 前提環境

- **Java**: 17
- **Maven**: 3.x
- **Ollama**（任意・推奨）
  - ローカルで `ollama serve` が起動していること
  - `llm.ollama.model` で指定したモデルが pull 済みであること

---

## セットアップ

```bash
git clone <this-repo>
cd codeKnowledgeVisualizer

# 依存関係の取得とビルド（テストも実行）
mvn clean test
```

テストがすべて通ることを確認してください（jqwik からの警告ログは仕様です）。

---

## 設定

`src/main/resources/application.properties` で LLM プロバイダと Ollama の設定を行います。

```properties
spring.application.name=codeKnowledgeVisualizer

# LLM configuration
llm.provider=ollama
llm.ollama.base-url=http://localhost:11434
llm.ollama.model=gemma3:12b
```

- **llm.provider**
  - 現状は `ollama` のみ実装済み（`OllamaAdapter`）。将来的に `openai` / `claude` などを追加予定。
- **llm.ollama.base-url**
  - Ollama サーバの URL（デフォルトは `http://localhost:11434` を想定）
- **llm.ollama.model**
  - 使用するモデル名（例: `llama3`, `gemma3:12b` など）

Fact / IR の保存先パスはプロパティで変更可能です（デフォルトでは `docs.root-dir/data/` 配下に保存されます）。

```properties
docs.root-dir=docs
```

---

## 使い方（CLI）

本プロジェクトは Spring Boot の CLI アプリケーションとして動作します。  
エントリポイントは `presentation/cli/AnalyzerCLI` です。

### ビルド

```bash
mvn clean package -DskipTests
```

生成される JAR（例: `target/codeKnowledgeVisualizer-0.0.1-SNAPSHOT.jar`）を使用します。

### 解析の実行（基本コマンド）

```bash
java -jar target/codeKnowledgeVisualizer-0.0.1-SNAPSHOT.jar <sourceDir> [docsDir]
```

- `<sourceDir>`: 解析対象の **Java ソースコードディレクトリ** のパス  
  - 例: `./example-project/src/main/java`
- `[docsDir]` (任意): 生成される Markdown ドキュメントの出力先（デフォルト: `./docs`）

実行すると、内部で次のステップが走ります（AnalyzerCLI のメインフロー）。

1. `LanguageParserPort`（`JavaParserAdapter`）による **Fact 抽出**
2. `RuleBasedFactClassifier` による **Fact 分類**
3. `CallGraphBasedGrouper` による **Fact グルーピング**
4. `LLMServicePort`（`OllamaAdapter`）による **要約・質問生成**
5. `IRGenerator` による **IR 生成** と `JsonFileIRRepository` への保存

標準出力には、以下のような進捗ログが出力されます。

```text
=== CodeKnowledgeVisualizer CLI ===
Source directory: /path/to/src
[1/5] Extracting Facts...
Extracted N facts
[2/5] Classifying Facts...
[3/5] Grouping Facts into FactGroups...
[4/5] Generating summaries and questions via LLM...
[5/5] Stored M IRs
Analysis pipeline finished.
Exporting IR documents to: /path/to/docs
IR document export finished.
```

---

### サブコマンド一覧

`AnalyzerCLI` には、解析以外にもいくつかのサブコマンドがあります。

- **IR ドキュメントの再生成（レイヤーA）**

  ```bash
  java -jar target/codeKnowledgeVisualizer-0.0.1-SNAPSHOT.jar export-docs [docsDir]
  ```

  - 既存の `facts.json` / `irs.json` を読み込み、`docs/group-*.md` を再生成します。
  - 解析は行わず、IR からドキュメントだけを作り直したいときに使います。

- **Dify ナレッジベースへの登録**

  ```bash
  java -jar target/codeKnowledgeVisualizer-0.0.1-SNAPSHOT.jar push-to-dify [docsDir]
  ```

  - `docs/group-*.md` を読み込み、`KnowledgeBaseRegistrationService` 経由で Dify に登録します。
  - `application.properties` で `knowledge.dify.*` を設定し、`knowledge.dify.enabled=true` にしておく必要があります。

- **構造化コードインデックスの生成（レイヤーB）**

  ```bash
  java -jar target/codeKnowledgeVisualizer-0.0.1-SNAPSHOT.jar export-index [docsDir]
  ```

  - `facts.json` / `irs.json` から:
    - `docs/index/classes.md`
    - `docs/index/flows.md`
    を生成します。
  - クラス一覧やフロー一覧を見ながらコードを読み進めたいときに利用します。

- **コードスニペットドキュメントの生成（レイヤーC）**

  ```bash
  java -jar target/codeKnowledgeVisualizer-0.0.1-SNAPSHOT.jar export-snippets [docsDir]
  ```

  - 事前にメインの解析コマンドを実行しておくと、`facts.json` / `irs.json` から
    `SourceLocation.filePath` 情報を使って `docs/snippets/Class-<FQCN>.md` を生成します。
    - `filePath` は解析時のパス（相対／絶対）をそのまま利用するため、`export-snippets` では **ソースディレクトリの指定は不要** です。
  - `snippet.llm.enabled=true` の場合、各スニペットに LLM による短いサマリも付与されます。

- **生成物のクリーンアップ**

  ```bash
  java -jar target/codeKnowledgeVisualizer-0.0.1-SNAPSHOT.jar clean [docsDir]
  ```

  - 生成済みの JSON / Markdown をまとめて削除します。
    - JSON: `<docs.root-dir>/data/**`
    - Markdown: `<docs.root-dir>/groups/**`, `<docs.root-dir>/index/**`, `<docs.root-dir>/snippets/**`
  - 解析をやり直したいときや、別プロジェクトを解析する前に成果物をリセットしたいときに使います。

---

## 出力ファイル

- **Fact JSON**
  - デフォルトパス: `<docs.root-dir>/data/facts.json`
  - 内容: `List<Fact>` を Jackson でシリアライズした JSON
- **IR JSON**
  - デフォルトパス: `<docs.root-dir>/data/irs.json`
  - 内容: `List<IR>` を Jackson でシリアライズした JSON

IR には、以下のような情報が含まれます（抜粋）。

- グループ基本情報: `id`, `groupId`, `name`, `version`, `createdAt` など
- LLM 意味情報: `responsibility`, `behavior`, `intent`, `risks`
- 構成情報: `components`, `boundaries`, `constraints`
- 依存関係: `dependencies`
- Fact との対応: `factIds`
- QA 情報: `questions`
- RAG 用テキスト: `embeddingText`

---

## ドキュメントレイヤーと Dify 連携のイメージ

本ツールが生成するドキュメントは、次の 3 レイヤーに分かれます。

- **レイヤー A: IR ベース概要ドキュメント**
  - 生成物: `<docs.root-dir>/groups/group-<groupId>.md`
  - 生成元: `IRDocumentExporter`
  - 内容: グループ単位の責務・構成要素・外部境界・制約・依存関係・確認すべき質問 など
  - 用途: 「どのグループが何をしているか」を把握する高レベルな概要。Dify では IR 単位の Q&A に利用。

- **レイヤー B: 構造化コードインデックス**
  - 生成物:
    - `<docs.root-dir>/index/classes.md` … クラス一覧（パッケージ／クラス名／所属グループ／ComponentType／主要境界）
    - `<docs.root-dir>/index/flows.md` … エントリーポイント別の簡易フローと対応する `group-*.md` へのリンク
  - 生成元: `CodeIndexExporter`（CLI: `export-index`）
  - 用途: 「どこからコードを読めば良いか」「どのクラスがどの処理フローに属するか」を素早く探すための索引。

- **レイヤー C: コードスニペットドキュメント**
  - 生成物: `<docs.root-dir>/snippets/Class-<FQCN>.md`
  - 生成元: `CodeSnippetExporter`（CLI: `export-snippets`）
  - 内容: クラス単位のコード断片とメタデータ（`filePath`, `fqcn`, 行範囲, `groupId`, `componentType`, `boundaryTypes` など）、
    およびオプションの LLM サマリ（`snippet.llm.enabled=true` の場合）
  - 用途: 「このクラス／メソッドは何をしているか？」といった細かな問いに対する参照用。

これらを Dify ナレッジベースに登録する際は、概ね次のようなメタデータを付与することを想定しています。

- **共通メタデータ例**
  - `groupId`: IR / スニペットが属するグループ ID
  - `system`: 任意のシステム名（複数システムを 1 つのナレッジベースで扱う場合）
- **レイヤー A 用**
  - `boundaryTypes`, `componentTypes`, `hasTransaction`, `hasExternalApi` など（`KnowledgeBaseRegistrationService` が付与）
- **レイヤー C 用 追加メタデータ案**
  - `filePath`, `className`, `fqcn`, `componentType`, `boundaryTypes`

典型的な質問フローとしては、例えば次のようなパターンを想定しています。

- 「◯◯API の処理全体を知りたい」  
  → レイヤー A（`group-*.md`）を中心にヒットさせ、関連するクラスや境界をレイヤー B/C で辿る。
- 「このクラス（またはメソッド）の意味を知りたい」  
  → レイヤー C のスニペットドキュメントを直接ヒットさせ、必要に応じて対応する IR（レイヤー A）やフロー索引（レイヤー B）へ誘導する。

---

## テスト

テストは **Property-based Testing（jqwik）** を中心に構成されています。

```bash
mvn test
```

- `property` パッケージ配下に、要件をカバーするプロパティテストが定義されています。
  - Fact 抽出の完全性
  - 分類の網羅性と再現可能性
  - グルーピングの完全性
  - 質問生成の完全性
  - IR 完全性 / シリアライズ・デシリアライズのラウンドトリップ
  - 言語非依存スキーマ準拠 など
- `integration/AnalyzerCLITest` では、スタブ LLM とスタブ Parser を用いた **CLI の簡易 E2E テスト** を行っています。

---

## よくあるカスタマイズ

- **Ollama を使わずにテストだけしたい**
  - `llm.provider` を未設定、または別のスタブ実装に差し替えて実行します。
  - テストコードでは、`LLMServicePort` のスタブを利用しているため、Ollama なしでも `mvn test` は実行可能です。

- **Fact / IR の保存先を変更したい**
  - `application.properties` の `docs.root-dir` を変更してください（`<docs.root-dir>/data/*.json` に保存されます）。

---

## 今後の拡張予定

- 他言語（例: Kotlin, TypeScript）向けの `LanguageParserPort` 実装追加
- OpenAI / Claude など他 LLM プロバイダの `LLMServicePort` 実装
- QA 登録機構・RAG 対話インターフェース

設計の詳細や今後のステップは以下のドキュメントを参照してください。

- 要件: `.kiro/specs/code-knowledge-visualizer/requirements.md`
- 設計: `.kiro/specs/code-knowledge-visualizer/design.md`
- 実装タスクと進捗: `.kiro/specs/code-knowledge-visualizer/tasks.md`



