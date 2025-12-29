# Design Document

## Overview

本システム「Code Knowledge Visualizer」は、Javaソースコードの静的解析によって得られる事実（Fact）と、LLMによる意味づけを統合し、属人化したシステム知識を可視化・継承可能にするナレッジ基盤である。

### スコープ

本フェーズでは以下をターゲットとする：
1. **静的解析によるFact抽出**
2. **Fact分類**
3. **Factグルーピング**
4. **LLMによる意味づけ・要約**
5. **IR（中間表現）生成**

※ RAG/VectorStore/QA登録機構は別フェーズで実装予定

### 処理フロー

```mermaid
flowchart TD
    A[Javaソースコード] --> B[静的解析エンジン]
    B --> C[Fact抽出]
    C --> D[Fact分類]
    D --> E[Factグルーピング]
    E --> F[LLM意味づけ・要約]
    F --> G[IR生成]
    G --> H[JSON出力]
```

### 設計原則

1. **Factと意味の分離**: 静的解析で得られる「事実」とLLMが補完する「意味・意図」を明確に分離
2. **再現可能性**: 同一入力に対して同一のFact抽出・分類結果を保証
3. **言語拡張性**: Java解析をプラグインとして実装し、将来の言語追加に備える
4. **人間可読性**: IRは人が読め、機械が扱え、RAGに適する形式

## Architecture

### システム構成図

```mermaid
graph TB
    subgraph "入力層"
        SRC[Javaソースコード]
    end
    
    subgraph "解析層"
        PARSER[Java Parser<br/>JavaParser Library]
        EXTRACTOR[Fact Extractor]
        CLASSIFIER[Fact Classifier]
        GROUPER[Fact Grouper]
    end
    
    subgraph "意味づけ層"
        LLM[LLM Service<br/>OpenAI/Claude API]
        SUMMARIZER[Summarizer]
        QG[Question Generator]
    end
    
    subgraph "出力層"
        IRGEN[IR Generator]
        FACTDB[(Fact Store<br/>JSON Files)]
        IRDB[(IR Store<br/>JSON Files)]
    end
    
    SRC --> PARSER
    PARSER --> EXTRACTOR
    EXTRACTOR --> CLASSIFIER
    CLASSIFIER --> GROUPER
    GROUPER --> LLM
    LLM --> SUMMARIZER
    LLM --> QG
    SUMMARIZER --> IRGEN
    QG --> IRGEN
    EXTRACTOR --> FACTDB
    IRGEN --> IRDB
```

### 技術スタック

| レイヤー | 技術選定 | 理由 |
|---------|---------|------|
| 言語 | Java 17 | ターゲット言語と同一、型安全性 |
| フレームワーク | Spring Boot 3.x | DI、設定管理 |
| Java解析 | JavaParser | Java製AST解析ライブラリ |
| LLM | OpenAI API / Claude API / Ollama | 汎用性、ローカル実行対応 |
| ストレージ | JSON Files | シンプル、可搬性 |
| PBTライブラリ | jqwik | Java用プロパティベーステスト |

### LLMプロバイダー設計

```mermaid
classDiagram
    class LLMServicePort {
        <<interface>>
        +summarize(FactGroup group) Summary
        +generateQuestions(FactGroup group) List~Question~
    }
    
    class OpenAIAdapter {
        -apiKey: String
        -model: String
        +summarize(FactGroup group) Summary
        +generateQuestions(FactGroup group) List~Question~
    }
    
    class ClaudeAdapter {
        -apiKey: String
        -model: String
        +summarize(FactGroup group) Summary
        +generateQuestions(FactGroup group) List~Question~
    }
    
    class OllamaAdapter {
        -baseUrl: String
        -model: String
        +summarize(FactGroup group) Summary
        +generateQuestions(FactGroup group) List~Question~
    }
    
    LLMServicePort <|.. OpenAIAdapter
    LLMServicePort <|.. ClaudeAdapter
    LLMServicePort <|.. OllamaAdapter
```

#### Ollama設定

```yaml
# application.yml
llm:
  provider: ollama  # openai, claude, ollama
  ollama:
    base-url: http://localhost:11434
    model: llama3.1  # codellama, mistral, etc.
    timeout: 120s
  openai:
    api-key: ${OPENAI_API_KEY}
    model: gpt-4o
  claude:
    api-key: ${ANTHROPIC_API_KEY}
    model: claude-3-5-sonnet-20241022
```

#### OllamaAdapter実装

```java
@Component
@ConditionalOnProperty(name = "llm.provider", havingValue = "ollama")
public class OllamaAdapter implements LLMServicePort {
    
    private final String baseUrl;
    private final String model;
    private final RestTemplate restTemplate;
    
    public OllamaAdapter(
            @Value("${llm.ollama.base-url}") String baseUrl,
            @Value("${llm.ollama.model}") String model) {
        this.baseUrl = baseUrl;
        this.model = model;
        this.restTemplate = new RestTemplate();
    }
    
    @Override
    public Summary summarize(FactGroup group) {
        String prompt = buildSummarizePrompt(group);
        String response = callOllama(prompt);
        return parseSummaryResponse(response);
    }
    
    @Override
    public List<Question> generateQuestions(FactGroup group) {
        String prompt = buildQuestionPrompt(group);
        String response = callOllama(prompt);
        return parseQuestionsResponse(response);
    }
    
    private String callOllama(String prompt) {
        OllamaRequest request = new OllamaRequest(model, prompt, false);
        ResponseEntity<OllamaResponse> response = restTemplate.postForEntity(
            baseUrl + "/api/generate",
            request,
            OllamaResponse.class
        );
        return response.getBody().response();
    }
    
    private record OllamaRequest(String model, String prompt, boolean stream) {}
    private record OllamaResponse(String response) {}
}
```

## 静的解析詳細設計

### 解析対象と抽出内容

#### 1. 構造Fact（Structure）

| 解析対象 | 抽出内容 | JavaParser API |
|---------|---------|---------------|
| パッケージ宣言 | パッケージ名、パッケージ階層 | `PackageDeclaration` |
| クラス定義 | クラス名、修飾子、継承関係、実装インターフェース | `ClassOrInterfaceDeclaration` |
| インターフェース定義 | インターフェース名、継承関係 | `ClassOrInterfaceDeclaration` |
| 列挙型定義 | 列挙型名、列挙値 | `EnumDeclaration` |
| アノテーション | Spring系（@Service, @Repository, @Controller, @Component）、JPA系（@Entity, @Table） | `AnnotationExpr` |

```java
// 解析例：クラス定義
public class StructureFactExtractor {
    public List<Fact> extract(CompilationUnit cu) {
        List<Fact> facts = new ArrayList<>();
        
        cu.findAll(ClassOrInterfaceDeclaration.class).forEach(cls -> {
            StructureFactData data = StructureFactData.builder()
                .name(cls.getNameAsString())
                .packageName(cu.getPackageDeclaration()
                    .map(pd -> pd.getNameAsString()).orElse(""))
                .modifiers(cls.getModifiers().stream()
                    .map(m -> m.getKeyword().asString()).toList())
                .annotations(extractAnnotations(cls))
                .extendsClass(cls.getExtendedTypes().stream()
                    .findFirst().map(t -> t.getNameAsString()).orElse(null))
                .implementsInterfaces(cls.getImplementedTypes().stream()
                    .map(t -> t.getNameAsString()).toList())
                .springComponentType(detectSpringComponent(cls))
                .build();
            
            facts.add(createFact(FactType.CLASS, data, cls));
        });
        
        return facts;
    }
}
```

#### 2. 呼び出しFact（Invocation）

| 解析対象 | 抽出内容 | JavaParser API |
|---------|---------|---------------|
| メソッド呼び出し | 呼び出し元、呼び出し先、引数 | `MethodCallExpr` |
| コンストラクタ呼び出し | 生成クラス、引数 | `ObjectCreationExpr` |
| staticメソッド呼び出し | クラス名、メソッド名 | `MethodCallExpr` (scope解析) |

```java
// 解析例：メソッド呼び出し
public class InvocationFactExtractor {
    public List<Fact> extract(CompilationUnit cu) {
        List<Fact> facts = new ArrayList<>();
        
        cu.findAll(MethodCallExpr.class).forEach(call -> {
            // 呼び出し元メソッドを特定
            Optional<MethodDeclaration> callerMethod = call
                .findAncestor(MethodDeclaration.class);
            
            InvocationFactData data = InvocationFactData.builder()
                .caller(MethodReference.builder()
                    .className(getEnclosingClassName(call))
                    .methodName(callerMethod.map(m -> m.getNameAsString()).orElse("<init>"))
                    .build())
                .callee(MethodReference.builder()
                    .className(resolveTargetClass(call))
                    .methodName(call.getNameAsString())
                    .build())
                .arguments(call.getArguments().stream()
                    .map(arg -> arg.toString()).toList())
                .isStatic(isStaticCall(call))
                .build();
            
            facts.add(createFact(FactType.METHOD_CALL, data, call));
        });
        
        return facts;
    }
}
```

#### 3. データFact（Data）

| 解析対象 | 抽出内容 | JavaParser API |
|---------|---------|---------------|
| フィールド定義 | フィールド名、型、アノテーション | `FieldDeclaration` |
| メソッド引数 | 引数名、型 | `Parameter` |
| 戻り値型 | 型情報 | `MethodDeclaration.getType()` |
| JPAエンティティ | @Entity, @Column, @Id等 | `AnnotationExpr` |

```java
// 解析例：フィールド定義
public class DataFactExtractor {
    public List<Fact> extract(CompilationUnit cu) {
        List<Fact> facts = new ArrayList<>();
        
        cu.findAll(FieldDeclaration.class).forEach(field -> {
            field.getVariables().forEach(var -> {
                DataFactData data = DataFactData.builder()
                    .name(var.getNameAsString())
                    .type(field.getElementType().asString())
                    .annotations(extractAnnotations(field))
                    .isEntity(hasEntityAnnotation(field))
                    .columnMapping(extractColumnMapping(field))
                    .build();
                
                facts.add(createFact(FactType.FIELD, data, field));
            });
        });
        
        return facts;
    }
}
```

#### 4. 境界Fact（Boundary）

| 解析対象 | 検出パターン | 抽出内容 |
|---------|------------|---------|
| JDBC操作 | `Connection`, `PreparedStatement`, `ResultSet` | SQL文、操作種別 |
| JPA操作 | `EntityManager`, `@Query`, Repository継承 | JPQL、操作種別 |
| REST Client | `RestTemplate`, `WebClient`, `@FeignClient` | URL、HTTPメソッド |
| ファイルI/O | `FileInputStream`, `Files`, `BufferedReader` | ファイルパス、操作種別 |
| MQ操作 | `JmsTemplate`, `KafkaTemplate`, `@JmsListener` | キュー名、操作種別 |

```java
// 解析例：境界検出
public class BoundaryFactExtractor {
    
    private static final Map<String, BoundaryType> BOUNDARY_PATTERNS = Map.of(
        "EntityManager", BoundaryType.JPA,
        "JpaRepository", BoundaryType.JPA,
        "JdbcTemplate", BoundaryType.JDBC,
        "RestTemplate", BoundaryType.REST_CLIENT,
        "WebClient", BoundaryType.REST_CLIENT,
        "JmsTemplate", BoundaryType.MQ,
        "KafkaTemplate", BoundaryType.MQ
    );
    
    public List<Fact> extract(CompilationUnit cu) {
        List<Fact> facts = new ArrayList<>();
        
        // メソッド呼び出しから境界操作を検出
        cu.findAll(MethodCallExpr.class).forEach(call -> {
            detectBoundaryOperation(call).ifPresent(boundary -> {
                facts.add(createFact(boundary.type(), boundary, call));
            });
        });
        
        // Repository継承から境界を検出
        cu.findAll(ClassOrInterfaceDeclaration.class).forEach(cls -> {
            cls.getExtendedTypes().forEach(ext -> {
                if (ext.getNameAsString().contains("Repository")) {
                    facts.add(createRepositoryBoundaryFact(cls, ext));
                }
            });
        });
        
        return facts;
    }
}
```

#### 5. 制約Fact（Constraint）

| 解析対象 | 検出パターン | 抽出内容 |
|---------|------------|---------|
| トランザクション | `@Transactional` | propagation、isolation、readOnly |
| 排他制御 | `synchronized`, `Lock`, `@Lock` | スコープ、ロック種別 |
| バリデーション | `@Valid`, `@NotNull`, `@Size`等 | バリデーションルール |
| 例外処理 | `try-catch`, `@ExceptionHandler` | 例外型、ハンドリング方法 |

```java
// 解析例：制約検出
public class ConstraintFactExtractor {
    public List<Fact> extract(CompilationUnit cu) {
        List<Fact> facts = new ArrayList<>();
        
        // @Transactional検出
        cu.findAll(MethodDeclaration.class).forEach(method -> {
            method.getAnnotationByName("Transactional").ifPresent(ann -> {
                ConstraintFactData data = ConstraintFactData.builder()
                    .constraintType(ConstraintType.TRANSACTION)
                    .scope(method.getNameAsString())
                    .propagation(extractAnnotationValue(ann, "propagation"))
                    .build();
                facts.add(createFact(FactType.TRANSACTION, data, method));
            });
        });
        
        // try-catch検出
        cu.findAll(TryStmt.class).forEach(tryStmt -> {
            tryStmt.getCatchClauses().forEach(catchClause -> {
                ConstraintFactData data = ConstraintFactData.builder()
                    .constraintType(ConstraintType.EXCEPTION)
                    .scope(getEnclosingMethodName(tryStmt))
                    .exceptionTypes(List.of(catchClause.getParameter()
                        .getType().asString()))
                    .build();
                facts.add(createFact(FactType.EXCEPTION, data, tryStmt));
            });
        });
        
        return facts;
    }
}
```

## グルーピング詳細設計

### グルーピングの目的

技術単位（クラス・パッケージ）ではなく、「人が理解できる単位」でFactをグループ化する。

### グルーピング戦略

#### 戦略1: 呼び出しグラフベースのクラスタリング

```mermaid
graph TD
    subgraph "グルーピング前"
        A[OrderController]
        B[OrderService]
        C[OrderRepository]
        D[PaymentService]
        E[PaymentGateway]
        F[NotificationService]
    end
    
    subgraph "グルーピング後"
        subgraph "注文処理グループ"
            A2[OrderController]
            B2[OrderService]
            C2[OrderRepository]
        end
        subgraph "決済処理グループ"
            D2[PaymentService]
            E2[PaymentGateway]
        end
        subgraph "通知グループ"
            F2[NotificationService]
        end
    end
```

#### グルーピングアルゴリズム

```java
public class FactGrouper {
    
    /**
     * グルーピング処理のメインロジック
     * 
     * 1. 呼び出しグラフを構築
     * 2. エントリーポイント（Controller/Listener）を特定
     * 3. エントリーポイントから到達可能なクラスをグループ化
     * 4. 境界Factでグループを分割
     * 5. グループに名称を付与
     */
    public List<FactGroup> group(List<ClassifiedFact> facts) {
        // Step 1: 呼び出しグラフ構築
        CallGraph callGraph = buildCallGraph(facts);
        
        // Step 2: エントリーポイント特定
        Set<String> entryPoints = findEntryPoints(facts);
        
        // Step 3: 到達可能性ベースのグルーピング
        List<FactGroup> groups = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        
        for (String entryPoint : entryPoints) {
            if (!visited.contains(entryPoint)) {
                Set<String> reachable = callGraph.getReachableClasses(entryPoint);
                reachable.removeAll(visited);
                
                if (!reachable.isEmpty()) {
                    FactGroup group = createGroup(reachable, facts);
                    groups.add(group);
                    visited.addAll(reachable);
                }
            }
        }
        
        // Step 4: 境界でグループを分割
        groups = splitByBoundaries(groups, facts);
        
        // Step 5: グループ名称付与
        groups.forEach(this::assignGroupName);
        
        // Step 6: 依存関係を設定
        assignDependencies(groups, callGraph);
        
        return groups;
    }
    
    /**
     * エントリーポイントの特定
     * - @Controller, @RestController
     * - @JmsListener, @KafkaListener
     * - @Scheduled
     * - main()メソッド
     */
    private Set<String> findEntryPoints(List<ClassifiedFact> facts) {
        return facts.stream()
            .filter(f -> f.getCategory() == FactCategory.STRUCTURE)
            .filter(f -> isEntryPoint(f))
            .map(f -> ((StructureFactData) f.getFact().getData()).getName())
            .collect(Collectors.toSet());
    }
    
    private boolean isEntryPoint(ClassifiedFact fact) {
        if (fact.getFact().getData() instanceof StructureFactData data) {
            return data.getAnnotations().stream()
                .anyMatch(a -> 
                    a.getName().contains("Controller") ||
                    a.getName().contains("Listener") ||
                    a.getName().equals("Scheduled"));
        }
        return false;
    }
    
    /**
     * 境界でグループを分割
     * - DB境界（Repository）
     * - 外部API境界（Client）
     * - MQ境界（Producer/Consumer）
     */
    private List<FactGroup> splitByBoundaries(List<FactGroup> groups, 
                                               List<ClassifiedFact> facts) {
        List<FactGroup> result = new ArrayList<>();
        
        for (FactGroup group : groups) {
            // 境界Factを持つクラスを特定
            Set<String> boundaryClasses = group.getFacts().stream()
                .filter(f -> f.getCategory() == FactCategory.BOUNDARY)
                .map(f -> f.getFact().getSourceLocation().getClassName())
                .collect(Collectors.toSet());
            
            if (boundaryClasses.size() > 1) {
                // 複数の境界がある場合は分割
                result.addAll(splitGroup(group, boundaryClasses));
            } else {
                result.add(group);
            }
        }
        
        return result;
    }
    
    /**
     * グループ名称の自動付与
     * - エントリーポイントのクラス名から推測
     * - 主要な境界の種類から推測
     * - 含まれるEntityから推測
     */
    private void assignGroupName(FactGroup group) {
        // エントリーポイントから名称を推測
        Optional<String> entryPointName = group.getFacts().stream()
            .filter(f -> isEntryPoint(f))
            .map(f -> ((StructureFactData) f.getFact().getData()).getName())
            .map(this::extractBusinessName)
            .findFirst();
        
        if (entryPointName.isPresent()) {
            group.setName(entryPointName.get() + "処理");
            return;
        }
        
        // Entityから名称を推測
        Optional<String> entityName = group.getFacts().stream()
            .filter(f -> f.getFact().getData() instanceof StructureFactData)
            .map(f -> (StructureFactData) f.getFact().getData())
            .filter(d -> d.getAnnotations().stream()
                .anyMatch(a -> a.getName().equals("Entity")))
            .map(StructureFactData::getName)
            .findFirst();
        
        if (entityName.isPresent()) {
            group.setName(entityName.get() + "管理");
            return;
        }
        
        // デフォルト名称
        group.setName("グループ" + group.getId());
    }
    
    private String extractBusinessName(String className) {
        // OrderController -> 注文
        // UserService -> ユーザー
        return className
            .replace("Controller", "")
            .replace("Service", "")
            .replace("Repository", "");
    }
}
```

### グルーピング結果の構造

```java
@Value
@Builder
public class FactGroup {
    String id;
    String name;                    // グループ名称（例：「注文処理」）
    String responsibility;          // 責務の説明（LLMで生成）
    List<ClassifiedFact> facts;     // グループに属するFact
    List<String> dependencies;      // 依存するグループID
    GroupType type;                 // グループ種別
    
    // メタ情報
    Set<String> entryPoints;        // エントリーポイントクラス
    Set<String> boundaryTypes;      // 含まれる境界種別
    Set<String> entityNames;        // 含まれるEntity名
}

public enum GroupType {
    BUSINESS_FLOW,      // ビジネスフロー（Controller起点）
    BATCH_PROCESS,      // バッチ処理（Scheduled起点）
    EVENT_HANDLER,      // イベントハンドラ（Listener起点）
    SHARED_SERVICE,     // 共有サービス（複数から呼ばれる）
    DATA_ACCESS         // データアクセス（Repository）
}
```

## Components and Interfaces

### クリーンアーキテクチャ構成

```mermaid
graph TB
    subgraph "Frameworks & Drivers"
        CLI[CLI Controller]
        JPARSER[JavaParser Adapter]
        LLMADP[LLM API Adapter]
        FILEADP[File Storage Adapter]
    end
    
    subgraph "Interface Adapters"
        FACTGW[Fact Gateway]
        IRGW[IR Gateway]
        LLMGW[LLM Gateway]
    end
    
    subgraph "Application (Use Cases)"
        EXTRACT[ExtractFactsUseCase]
        CLASSIFY[ClassifyFactsUseCase]
        GROUP[GroupFactsUseCase]
        GENSUM[GenerateSummaryUseCase]
        GENIR[GenerateIRUseCase]
    end
    
    subgraph "Domain (Entities)"
        FACT[Fact Entity]
        IR[IR Entity]
        GROUP_E[FactGroup Entity]
    end
    
    CLI --> EXTRACT
    EXTRACT --> FACTGW
    CLASSIFY --> FACTGW
    GROUP --> FACTGW
    GENSUM --> LLMGW
    GENIR --> IRGW
    
    FACTGW --> JPARSER
    FACTGW --> FILEADP
    IRGW --> FILEADP
    LLMGW --> LLMADP
    
    EXTRACT --> FACT
    CLASSIFY --> FACT
    GROUP --> GROUP_E
    GENIR --> IR
```

### パッケージ構成

```
com.example.codeknowledge/
├── domain/                          # ドメイン層（Entities）
│   ├── entity/
│   │   ├── Fact.java
│   │   ├── ClassifiedFact.java
│   │   ├── FactGroup.java
│   │   └── IR.java
│   ├── valueobject/
│   │   ├── FactType.java
│   │   ├── FactCategory.java
│   │   ├── SourceLocation.java
│   │   ├── Question.java
│   │   └── factdata/
│   │       ├── FactData.java
│   │       ├── StructureFactData.java
│   │       ├── InvocationFactData.java
│   │       ├── DataFactData.java
│   │       ├── BoundaryFactData.java
│   │       └── ConstraintFactData.java
│   └── repository/                  # リポジトリインターフェース
│       ├── FactRepository.java
│       └── IRRepository.java
├── application/                     # アプリケーション層（Use Cases）
│   ├── usecase/
│   │   ├── ExtractFactsUseCase.java
│   │   ├── ClassifyFactsUseCase.java
│   │   ├── GroupFactsUseCase.java
│   │   ├── GenerateSummaryUseCase.java
│   │   └── GenerateIRUseCase.java
│   ├── port/
│   │   ├── input/                   # Input Ports
│   │   │   └── AnalyzeSourceInputPort.java
│   │   └── output/                  # Output Ports
│   │       ├── LanguageParserPort.java
│   │       └── LLMServicePort.java
│   └── dto/
│       ├── FactExtractionRequest.java
│       ├── FactExtractionResponse.java
│       └── IRGenerationResponse.java
├── infrastructure/                  # インフラストラクチャ層
│   ├── adapter/
│   │   ├── parser/
│   │   │   ├── JavaParserAdapter.java
│   │   │   └── extractor/
│   │   │       ├── StructureFactExtractor.java
│   │   │       ├── InvocationFactExtractor.java
│   │   │       ├── DataFactExtractor.java
│   │   │       ├── BoundaryFactExtractor.java
│   │   │       └── ConstraintFactExtractor.java
│   │   ├── llm/
│   │   │   ├── OpenAIAdapter.java
│   │   │   ├── ClaudeAdapter.java
│   │   │   └── OllamaAdapter.java
│   │   └── storage/
│   │       ├── JsonFileFactRepository.java
│   │       └── JsonFileIRRepository.java
│   ├── classifier/
│   │   ├── RuleBasedFactClassifier.java
│   │   └── ClassificationRule.java
│   ├── grouper/
│   │   ├── CallGraphBasedGrouper.java
│   │   └── CallGraph.java
│   └── config/
│       ├── LLMConfig.java
│       └── StorageConfig.java
└── presentation/                    # プレゼンテーション層
    └── cli/
        └── AnalyzerCLI.java
```

### インターフェース定義

```java
// ドメイン層 - リポジトリインターフェース
public interface FactRepository {
    void save(Fact fact);
    void saveAll(List<Fact> facts);
    Optional<Fact> findById(String id);
    List<Fact> findBySourcePath(String sourcePath);
    List<Fact> findAll();
}

public interface IRRepository {
    void save(IR ir);
    Optional<IR> findById(String id);
    List<IR> findAll();
}

// アプリケーション層 - Output Port
public interface LanguageParserPort {
    String getLanguageId();
    List<Fact> parse(Path sourcePath);
}

public interface LLMServicePort {
    Summary summarize(FactGroup group);
    List<Question> generateQuestions(FactGroup group);
}

// アプリケーション層 - Use Case
public interface AnalyzeSourceInputPort {
    IRGenerationResponse execute(FactExtractionRequest request);
}
```

## Data Models

### Fact型定義（Java）

```java
// Fact種別
public enum FactType {
    // 構造
    PACKAGE, CLASS, INTERFACE, ENUM,
    // 呼び出し
    METHOD_CALL, CONSTRUCTOR_CALL, STATIC_CALL,
    // データ
    FIELD, PARAMETER, RETURN_TYPE, ENTITY,
    // 境界
    JDBC, JPA, REST_CLIENT, FILE_IO, MQ,
    // 制約
    TRANSACTION, SYNCHRONIZED, VALIDATION, EXCEPTION
}

// Factカテゴリ
public enum FactCategory {
    STRUCTURE, INVOCATION, DATA, BOUNDARY, CONSTRAINT
}

// ソース位置情報
@Value
public class SourceLocation {
    String filePath;
    int startLine;
    int endLine;
    String className;
    String methodName;
}

// Factメタデータ
@Value
public class FactMetadata {
    LocalDateTime extractedAt;
    String language;
    String version;
}

// Factエンティティ
@Value
public class Fact {
    String id;
    FactType type;
    SourceLocation sourceLocation;
    FactData data;
    FactMetadata metadata;
}

// 分類済みFact
@Value
public class ClassifiedFact {
    Fact fact;
    FactCategory category;
    double confidence;
}

// 構造Factデータ
@Value
public class StructureFactData implements FactData {
    String name;
    String packageName;
    List<String> modifiers;
    List<AnnotationInfo> annotations;
    String extendsClass;
    List<String> implementsInterfaces;
    SpringComponentType springComponentType;
}

// 呼び出しFactデータ
@Value
public class InvocationFactData implements FactData {
    MethodReference caller;
    MethodReference callee;
    List<String> arguments;
    boolean isStatic;
}

// データFactデータ
@Value
public class DataFactData implements FactData {
    String name;
    String type;
    List<AnnotationInfo> annotations;
    boolean isEntity;
    ColumnMapping columnMapping;
}

// 境界Factデータ
@Value
public class BoundaryFactData implements FactData {
    BoundaryType boundaryType;
    String operation;
    String target;
    String sql;
}

// 制約Factデータ
@Value
public class ConstraintFactData implements FactData {
    ConstraintType constraintType;
    String scope;
    String propagation;
    List<String> validationRules;
    List<String> exceptionTypes;
}
```

### IR型定義（Java）

```java
@Value
@Builder
public class IR {
    String id;
    String version;
    LocalDateTime createdAt;
    LocalDateTime updatedAt;
    
    // 基本情報
    String groupId;
    String name;
    
    // 意味情報（LLM生成）
    String responsibility;
    String behavior;
    String intent;
    List<String> risks;
    
    // 構成情報（Factベース）
    List<ComponentInfo> components;
    List<BoundaryInfo> boundaries;
    List<ConstraintInfo> constraints;
    
    // 関連情報
    List<DependencyInfo> dependencies;
    
    // 元データ参照
    List<String> factIds;
    
    // QA情報
    List<Question> questions;
    List<String> qaEntryIds;
    
    // RAG用
    String embeddingText;
}

@Value
public class ComponentInfo {
    String name;
    ComponentType type;
    String role;
    SpringComponentType springComponentType;
}

@Value
public class BoundaryInfo {
    BoundaryType type;
    String name;
    List<String> operations;
}

@Value
public class ConstraintInfo {
    ConstraintType type;
    String description;
    String scope;
}

@Value
public class Question {
    String id;
    String text;
    QuestionPriority priority;
    QuestionCategory category;
    boolean answered;
}

public enum QuestionPriority { HIGH, MEDIUM, LOW }
public enum QuestionCategory { INTENT, BUSINESS_RULE, EDGE_CASE, HISTORY }
```

### QAエントリ型定義（Java）- 将来フェーズ

```java
// 将来フェーズで実装予定
@Value
@Builder
public class QAEntry {
    String id;
    String irId;
    String questionId;
    String question;
    String answer;
    String answeredBy;
    LocalDateTime answeredAt;
    List<String> tags;
}
```

## Fact分類詳細設計

### 分類ルール

```java
public class RuleBasedFactClassifier {
    
    private static final Map<FactType, FactCategory> TYPE_TO_CATEGORY = Map.ofEntries(
        // 構造
        Map.entry(FactType.PACKAGE, FactCategory.STRUCTURE),
        Map.entry(FactType.CLASS, FactCategory.STRUCTURE),
        Map.entry(FactType.INTERFACE, FactCategory.STRUCTURE),
        Map.entry(FactType.ENUM, FactCategory.STRUCTURE),
        // 呼び出し
        Map.entry(FactType.METHOD_CALL, FactCategory.INVOCATION),
        Map.entry(FactType.CONSTRUCTOR_CALL, FactCategory.INVOCATION),
        Map.entry(FactType.STATIC_CALL, FactCategory.INVOCATION),
        // データ
        Map.entry(FactType.FIELD, FactCategory.DATA),
        Map.entry(FactType.PARAMETER, FactCategory.DATA),
        Map.entry(FactType.RETURN_TYPE, FactCategory.DATA),
        Map.entry(FactType.ENTITY, FactCategory.DATA),
        // 境界
        Map.entry(FactType.JDBC, FactCategory.BOUNDARY),
        Map.entry(FactType.JPA, FactCategory.BOUNDARY),
        Map.entry(FactType.REST_CLIENT, FactCategory.BOUNDARY),
        Map.entry(FactType.FILE_IO, FactCategory.BOUNDARY),
        Map.entry(FactType.MQ, FactCategory.BOUNDARY),
        // 制約
        Map.entry(FactType.TRANSACTION, FactCategory.CONSTRAINT),
        Map.entry(FactType.SYNCHRONIZED, FactCategory.CONSTRAINT),
        Map.entry(FactType.VALIDATION, FactCategory.CONSTRAINT),
        Map.entry(FactType.EXCEPTION, FactCategory.CONSTRAINT)
    );
    
    public List<ClassifiedFact> classify(List<Fact> facts) {
        return facts.stream()
            .map(this::classifyFact)
            .toList();
    }
    
    private ClassifiedFact classifyFact(Fact fact) {
        FactCategory category = TYPE_TO_CATEGORY.get(fact.getType());
        double confidence = calculateConfidence(fact, category);
        
        return ClassifiedFact.builder()
            .fact(fact)
            .category(category)
            .confidence(confidence)
            .build();
    }
    
    private double calculateConfidence(Fact fact, FactCategory category) {
        // 基本確信度
        double baseConfidence = 0.9;
        
        // アノテーションがある場合は確信度を上げる
        if (hasRelevantAnnotations(fact, category)) {
            return Math.min(1.0, baseConfidence + 0.1);
        }
        
        return baseConfidence;
    }
}
```



## Correctness Properties

*A property is a characteristic or behavior that should hold true across all valid executions of a system-essentially, a formal statement about what the system should do. Properties serve as the bridge between human-readable specifications and machine-verifiable correctness guarantees.*

### Property 1: Fact抽出の完全性

*For any* 有効なJavaソースコード、解析を実行した場合、抽出されたすべてのFactは以下を満たす：
- 一意の識別子を持つ
- 有効なファイルパスと行番号を持つ
- 適切なFactType（構造/呼び出し/データ/境界/制約）を持つ
- Springアノテーション付きクラスは正しいコンポーネント種別が識別される

**Validates: Requirements 1.1, 1.2, 1.3, 1.4, 1.5, 1.6, 1.7**

### Property 2: Fact分類の網羅性と確信度

*For any* 抽出されたFact、分類を実行した場合：
- 5分類（structure/invocation/data/boundary/constraint）のいずれかに分類される
- 0から1の範囲の確信度スコアが付与される

**Validates: Requirements 2.1, 2.2**

### Property 3: 分類の再現可能性（冪等性）

*For any* Javaソースコード、同一の入力に対して分類を2回実行した場合、両方の結果は完全に一致する

**Validates: Requirements 2.4**

### Property 4: グルーピングの完全性

*For any* 分類済みFactの集合、グルーピングを実行した場合：
- すべてのFactがいずれかのグループに属する
- すべてのグループが空でない名称を持つ
- グループ間の依存関係は有効なグループIDを参照する

**Validates: Requirements 3.1, 3.3, 3.4**

### Property 5: 質問生成の完全性

*For any* Factグループ、質問生成を実行した場合：
- 生成されたすべての質問は空でないテキストを持つ
- すべての質問はhigh/medium/lowのいずれかの優先度を持つ
- すべての質問はintent/business_rule/edge_case/historyのいずれかのカテゴリを持つ

**Validates: Requirements 4.2, 4.4**

### Property 6: Factと解釈の分離

*For any* IR、Factに基づく情報（components, boundaries, constraints, factIds）とLLM解釈（responsibility, behavior, intent, risks）は別々のフィールドとして保持される

**Validates: Requirements 4.3**

### Property 7: IRの完全性

*For any* 生成されたIR：
- responsibility, behavior, intent, risksフィールドが存在する
- components, boundaries, constraintsフィールドが存在する
- factIdsが元のFactへの参照を含む

**Validates: Requirements 5.1**

### Property 8: IRシリアライズのラウンドトリップ

*For any* 有効なIRオブジェクト、JSONシリアライズしてデシリアライズした結果は元のIRと等価である

**Validates: Requirements 5.4, 5.5**

### Property 9: Factの言語非依存スキーマ準拠

*For any* 抽出されたFact：
- 言語に依存しない共通フィールド（id, type, sourceLocation, category）を持つ
- 言語固有の情報はmetadataまたは専用フィールドに分離される

**Validates: Requirements 8.2, 8.3**

## Error Handling

### エラー分類

| エラー種別 | 発生箇所 | 対処方針 |
|-----------|---------|---------|
| ParseError | Java解析 | エラーファイルをスキップし、警告をログ出力 |
| ClassificationError | Fact分類 | 分類不能Factは'unknown'カテゴリに分類 |
| LLMError | LLM API呼び出し | リトライ後、フォールバックメッセージを使用 |
| StorageError | ファイルI/O | エラーを伝播し、ユーザーに通知 |
| ValidationError | 入力検証 | 詳細なエラーメッセージを返却 |

### エラーハンドリング戦略

```java
// エラー型定義
public sealed interface SystemError permits 
    ParseError, ClassificationError, LLMError, StorageError, ValidationError {
}

public record ParseError(String filePath, String message) implements SystemError {}
public record ClassificationError(String factId, String message) implements SystemError {}
public record LLMError(String operation, String message, boolean retryable) implements SystemError {}
public record StorageError(String path, String message) implements SystemError {}
public record ValidationError(String field, String message) implements SystemError {}

// Result型によるエラーハンドリング
public sealed interface Result<T> permits Success, Failure {
    static <T> Result<T> success(T value) { return new Success<>(value); }
    static <T> Result<T> failure(SystemError error) { return new Failure<>(error); }
}

public record Success<T>(T value) implements Result<T> {}
public record Failure<T>(SystemError error) implements Result<T> {}
```

## Testing Strategy

### テストアプローチ

本システムでは、ユニットテストとプロパティベーステストの両方を採用する。

#### ユニットテスト

- 特定の入力に対する期待される出力を検証
- エッジケース（空入力、不正入力）の検証
- コンポーネント間の統合テスト
- JUnit 5 + AssertJ を使用

#### プロパティベーステスト

- **ライブラリ**: jqwik (Java用PBTライブラリ)
- **実行回数**: 各プロパティテストは最低100回実行
- **タグ形式**: `**Feature: code-knowledge-visualizer, Property {number}: {property_text}**`

### テスト対象プロパティ

| Property | テスト内容 | 生成戦略 |
|----------|-----------|---------|
| Property 1 | Fact抽出の完全性 | 有効なJavaソースコードを生成 |
| Property 2 | Fact分類の網羅性 | 各種FactTypeのFactを生成 |
| Property 3 | 分類の再現可能性 | 同一入力で2回実行 |
| Property 4 | グルーピングの完全性 | 分類済みFactの集合を生成 |
| Property 5 | 質問生成の完全性 | Factグループを生成 |
| Property 6 | Factと解釈の分離 | IRオブジェクトを生成 |
| Property 7 | IRの完全性 | IRオブジェクトを生成 |
| Property 8 | IRシリアライズのラウンドトリップ | 任意のIRオブジェクトを生成 |
| Property 9 | Factの言語非依存スキーマ | 各言語のFactを生成 |

### テストファイル構成

```
src/
├── main/java/com/example/codeknowledge/
│   ├── domain/
│   ├── application/
│   ├── infrastructure/
│   └── presentation/
└── test/java/com/example/codeknowledge/
    ├── domain/
    │   └── entity/
    │       ├── FactTest.java
    │       └── IRTest.java
    ├── application/
    │   └── usecase/
    │       ├── ExtractFactsUseCaseTest.java
    │       ├── ClassifyFactsUseCaseTest.java
    │       └── GroupFactsUseCaseTest.java
    ├── infrastructure/
    │   └── adapter/
    │       ├── parser/
    │       │   └── JavaParserAdapterTest.java
    │       ├── classifier/
    │       │   └── RuleBasedFactClassifierTest.java
    │       ├── grouper/
    │       │   └── CallGraphBasedGrouperTest.java
    │       └── storage/
    │           └── JsonFileRepositoryTest.java
    └── property/
        ├── FactExtractionPropertyTest.java
        ├── ClassificationPropertyTest.java
        ├── GroupingPropertyTest.java
        └── IRSerializationPropertyTest.java
```

## IRベースドキュメント生成とナレッジベース連携

### 目的

IR と Fact を元に、後任エンジニアが読みやすいドキュメントを自動生成し、  
さらに Dify 等のナレッジベースに登録しやすい形に変換する。

### コンセプト

- **IR = 中間表現** は機械に優しい構造化データであり、そのままでは人間には読みにくい。
- **ドキュメント生成レイヤ** を用意し、IR と Fact から Markdown 等の「人間可読な資料」を作る。
- 同じドキュメントを、そのまま（または少し変換して）**ナレッジベース/RAG システムの入力**として再利用する。

### データフロー拡張

```mermaid
flowchart TD
    A[IR JSON (irs.json)] --> B[IR Document Exporter]
    B --> C[Markdown Docs<br/>group-*.md]
    C --> D[Dify Knowledge Base<br/>(Upload or API)]
```

### IRドキュメント生成設計

#### 入力

- `IR` エンティティ（`JsonFileIRRepository` からロード）
- 必要に応じて `Fact`（`factIds` 経由で `JsonFileFactRepository` から参照）

#### 出力

- 1 IR あたり 1 ドキュメント（例: `docs/group-<groupId>.md`）
- 想定フォーマット: **Markdown（UTF-8）**

#### ドキュメント構成案

- **タイトル**
  - `# {IR.name} (groupId: {IR.groupId})`
- **概要**
  - `responsibility`（LLM 要約）
  - `behavior`, `intent`, `risks` があればサブセクションとして表示
- **構成要素 (Components)**
  - テーブル形式で表示:
    - `name`, `type`（CONTROLLER/SERVICE/REPOSITORY/OTHER）, `springComponentType`, `role`
- **外部境界 (Boundaries)**
  - `BoundaryInfo` の一覧（type, name, operations）
- **制約 (Constraints)**
  - `ConstraintInfo` の一覧（type, scope, description）
- **依存関係 (Dependencies)**
  - `DependencyInfo` の一覧（targetGroupId, description）
- **元コード参照**
  - `factIds` から解決した `SourceLocation` のうち、代表的なファイル・クラス名を列挙
  - 例: `src/main/java/.../OrderController.java: OrderController`
- **確認すべき質問 (Questions)**
  - `Question` の `priority`, `category`, `text` を一覧化

#### 実装コンポーネント案

- `IRDocumentExporter`（application/usecase または infrastructure/exporter）
  - 役割: IR と Fact を受け取り、Markdown 文字列を生成・ファイル出力する。
  - メソッド例:
    - `void exportAll(Path irPath, Path factPath, Path outputDir)`
    - `String renderMarkdown(IR ir, List<Fact> factsForIr)`
- LLM との連携は **オプション** とし、最初のステップでは IR に既に含まれる `responsibility` / `questions` をそのまま利用する。

### LLM を用いたドキュメント強化

#### 目的

- 既存 IR の `responsibility` や `questions`、構成要素一覧を元に、
  - 章立てされた読みやすい説明文
  - 「このグループは何をしているか」の自然言語のまとめ
を生成する。

#### 方針

- **Fact や SourceLocation といった「事実」は IR/Fact をソース・オブ・トゥルースとし、LLM には生成させない。**
- LLM には、以下のようなテンプレートを渡す:

  - 入力:
    - IR の `name`, `responsibility`, `behavior`, `intent`, `risks`
    - `components`（名前と種別のみ）
    - `boundaries`, `constraints` の要約
    - `questions`（テキストのみ）
  - 出力:
    - Markdown の本文（節構成はテンプレートである程度固定しつつ、文面を自然に整える）

- 実装は既存の `LLMServicePort` を拡張するか、  
  別ユースケース (`IRDocumentationLLMService` のようなもの) として分離する。

### Dify ナレッジベース連携設計

#### 目的

- 生成した IR ドキュメント（Markdown）を Dify のナレッジベースに登録し、  
  RAG ベースの対話で「どのグループが何をしているか」を問い合わせ可能にする。

#### アプローチ

本システムからは **Dify 環境を外部サービスとして扱い、API 経由でナレッジ登録を行う** ことを前提とする。  
（ファイルアップロードは開発・検証用の補助的な手段とする。）

1. **API 連携型（主経路）**
   - Dify のナレッジベース API に対して、以下を JSON で送信するクライアントを実装する：
     - `title`: IR.name（なければ groupId）
     - `content`: IRDocumentExporter / CodeIndexExporter / CodeSnippetExporter が生成した Markdown 全文
     - `metadata`:
       - `groupId`, `boundaryTypes`, `entryPoints`, `componentTypes`, `systemName` など
   - Dify 側の「ナレッジベース ID」「API ベース URL」「API キー」などは application.properties / application.yml で外部設定する。
   - エラーハンドリング（レートリミット、認証エラー、一時的なネットワークエラー）は `SystemError` / `Result` モデルに準拠して扱う。

2. **ファイルアップロード型（補助的）**
   - `docs/group-*.md` などを Dify の管理画面から手動アップロードする運用も許容する。
   - メタデータはファイル名や文中の YAML Front Matter で付与し、API 連携と同等の情報を持たせる。

#### Dify 向け変換ルール例

- **タイトル**: `IR.name`（なければ `groupId` を使う）
- **本文**: 生成した Markdown 全文
- **メタデータ**:
  - `groupId`: IR.groupId
  - `boundaryTypes`: `IR.boundaries.type` のユニーク値
  - `componentTypes`: `IR.components.type` のユニーク値
  - `hasTransaction`: `constraints` に TRANSACTION が含まれるか
  - `hasExternalApi`: REST_CLIENT/JDBC/JPA などが含まれるか

これにより、Dify 上でのフィルタリングやランキングに IR の構造情報を活用できる。

### ソースコード全体をナレッジとして扱うためのレイヤー構造

#### 目的

- 単に IR 単位の概要だけでなく、**ソースコード全体をナレッジとして検索・参照・質問可能**にする。
- 大量のソースをそのまま LLM に渡すのではなく、**段階的に構造化されたレイヤー**としてナレッジベースに登録する。

#### レイヤー構成

- **レイヤーA: 高レベル知識（IRベース概要ドキュメント）**
  - 既存の `IR` と `IRDocumentExporter` によって生成される `group-*.md`。
  - 「どのグループが何をしているか」「どの境界と話しているか」「どんな質問があるか」といった**意味レベルの知識**。
  - Dify ナレッジベースにそのままアップロードすることで、グループ単位の Q&A を実現する。

- **レイヤーB: 構造化コードインデックス**
  - `Fact`（Structure/Invocation/Data/Boundary/Constraint）と `IR`、`CallGraph` を用いて、
    - クラス・メソッド一覧
    - 呼び出し関係（エントリーポイントからのフロー）
    - 各クラスの所属グループ／関連エンティティ・境界
  - を Markdown もしくは JSON 形式で出力する。
  - これにより、「どのクラスがどの処理フローに属しているか」「このメソッドはどこから呼ばれているか」といった問いに答えやすくする。

- **レイヤーC: コードスニペット（ソース断片）ドキュメント**
  - `SourceLocation` を利用して、ソースコードを **クラス／メソッド単位の小さなチャンク**に切り出し、
    - 対応する IR / Fact / グループ情報
    - ファイルパス・行番号
    - 短い自然言語サマリ（オプションで LLM 利用）
    - 実際のコード（Markdown コードブロック）
  - を 1 エンティティあたり 1 ドキュメントとして出力する。
  - これをナレッジベースに登録することで、「この if 条件は何を意味しているか」「この SQL は何をしているか」といった**細かい質問**にも対応しやすくする。

### 構造化コードインデックス（レイヤーB）設計

#### 目的

- システム全体のクラス・メソッド・フローを俯瞰できる「索引ドキュメント」を提供し、  
  エンジニアが「どこからコードを読めば良いか」を素早く判断できるようにする。

#### 入力

- `Fact` 一覧（`JsonFileFactRepository`）
- `IR` 一覧（`JsonFileIRRepository`）
- `FactGroup` 一覧（グルーピング結果。必要に応じて再計算、もしくは別途永続化）
- `CallGraph`（呼び出しグラフ）

#### 出力

- 代表的なフォーマット案:
  - `docs/index/classes.md`
    - 各クラスについて:
      - パッケージ名、クラス名
      - 所属グループ（`groupId` / `IR.name`）
      - 推定コンポーネント種別（Controller/Service/Repository/DomainService/...）
      - 主な境界（DB/REST/MQ 等）
  - `docs/index/flows.md`
    - エントリーポイント別（Controller/Listener/Scheduled/main）に、
      - 「呼び出しフロー（Controller → Service → Repository → Boundary）」の順序付きリスト
      - 関連する IR ドキュメント (`group-*.md`) へのリンク

#### 実装コンポーネント案

- `CodeIndexExporter`（application/usecase または infrastructure/exporter）
  - 役割: Fact, IR, CallGraph から、クラス・フローの索引ドキュメントを生成する。
  - 主要メソッド例:
    - `void exportIndex(Path outputDir)`
    - 内部で:
      - `String renderClassIndex(List<Fact>, List<IR>)`
      - `String renderFlowIndex(List<FactGroup>, CallGraph)`

### コードスニペットドキュメント（レイヤーC）設計

#### 目的

- 「ソースコード全体」をナレッジとして扱うために、  
  ソースを LLM が扱いやすいサイズのチャンク（クラス／メソッド単位）に分割し、  
  各チャンクに構造情報と簡単な自然言語説明を付与してナレッジベースに登録する。

#### 入力

- `Fact` 一覧（特に `SourceLocation` と `FactType.CLASS` / メソッド関連 Fact）
- 元の Java ソースファイル（`SourceLocation.filePath` 参照）
- （オプション）対応する `IR` / `FactGroup`（コンテキスト付与用）

#### 出力

- 1 クラス or 1 メソッドあたり 1 ドキュメント（Markdown）。
- ファイル命名例:
  - クラス単位: `docs/snippets/Class-<FQCN>.md`
  - メソッド単位: `docs/snippets/Method-<FQCN>#<methodName>.md`

#### ドキュメント構成案

- **タイトル**
  - `# {クラス名}` または `# {クラス名}.{メソッド名}`
- **メタデータ**
  - ファイルパス: `SourceLocation.filePath`
  - 行範囲: `SourceLocation.startLine`〜`endLine`
  - 所属グループ: `groupId`, `IR.name`（存在する場合）
  - コンポーネント種別: `ComponentType`, `SpringComponentType`
  - 関連エンティティ／境界の有無（Data/Boundary Fact から集計）
- **自然言語サマリ（オプション）**
  - LLM を用いて「このクラス／メソッドの役割」を 2〜5 行で要約。
  - 入力には IR 情報や Fact 情報（構造情報のみ）を渡し、ビジネス的な解釈は行っても Fact 自体は LLM で生成しない。
- **コード本体**
  - 対象クラス／メソッドのコードを Markdown のコードブロックとして埋め込む。
  - 長さが極端に長い場合は抜粋＋「…省略…」とし、元ファイルパスと行番号でフルコードに誘導する。

#### 実装コンポーネント案

- `CodeSnippetExporter`（application/usecase または infrastructure/exporter）
  - 役割: `SourceLocation` を元にソースファイルを読み、チャンク単位の Markdown を生成する。
  - 主要メソッド例:
    - `void exportAll(Path sourceRoot, Path outputDir)`
    - `String renderClassSnippet(Fact classFact)`
    - `String renderMethodSnippet(SourceLocation methodLocation)`
- （オプション）LLM 連携クラス:
  - `CodeSnippetLLMService`（`LLMServicePort` を内部利用）
    - 役割: Fact/IR 情報からクラス／メソッド単位の短い要約文を生成する。

### Dify ナレッジベースでの統合的な利用イメージ

#### ナレッジソース

- **IR ベース概要ドキュメント（レイヤーA）**
  - `docs/group-*.md`
- **構造化コードインデックス（レイヤーB）**
  - `docs/index/classes.md`
  - `docs/index/flows.md`
- **コードスニペットドキュメント（レイヤーC）**
  - `docs/snippets/*.md`

#### メタデータ設計（例）

- 共通メタデータ:
  - `system`: システム名
  - `groupId`: 関連する IR.groupId
- スニペット専用メタデータ:
  - `filePath`: ソースファイルパス
  - `className`: クラス名（FQCN）
  - `methodName`: メソッド名（クラスドキュメントの場合は空）
  - `componentType`: ComponentType
  - `boundaryTypes`: 関連する BoundaryType の集合

これにより、Dify での検索・フィルタリング時に  
「特定グループに属するクラスだけを対象に検索する」「Controller だけを対象に質問する」などの絞り込みが可能になる。

#### 質問駆動の利用パターン

- ユーザーの質問例:
  - 「注文登録 API の処理の流れを教えて」
  - 「OrderService の validate メソッドは何をチェックしているか」
- Dify 上の想定フロー:
  1. 質問にマッチする IR 概要（レイヤーA）やフロー（レイヤーB）、スニペット（レイヤーC）が検索される。
  2. 回答文の中で、関連する `group-*.md` や `flows.md`、`snippets/*.md` を参照しながら説明する。
  3. 必要に応じて、IR.questions を用いて「さらに確認すべき点」も提示する。

このレイヤー構造とエクスポータ設計により、  
ソースコード全体をナレッジとして扱いつつ、「全体像の理解」「処理フローの追跡」「個々の実装詳細の確認」を  
段階的かつ対話的に行えるようにする。

