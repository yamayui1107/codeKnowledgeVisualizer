package com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.parser.extractor;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.github.javaparser.Range;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.BoundaryType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactMetadata;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.BoundaryFactData;

import org.springframework.stereotype.Component;

/**
 * 境界Fact（JDBC/JPA/REST/ファイルI/O/MQなど）を抽出する。
 *
 * 設計ドキュメントの BoundaryFactExtractor の簡易版実装。
 */
@Component
public class BoundaryFactExtractor {

    private static final Map<String, BoundaryType> BOUNDARY_PATTERNS = new HashMap<>();

    static {
        BOUNDARY_PATTERNS.put("EntityManager", BoundaryType.JPA);
        BOUNDARY_PATTERNS.put("JpaRepository", BoundaryType.JPA);
        BOUNDARY_PATTERNS.put("JdbcTemplate", BoundaryType.JDBC);
        BOUNDARY_PATTERNS.put("RestTemplate", BoundaryType.REST_CLIENT);
        BOUNDARY_PATTERNS.put("WebClient", BoundaryType.REST_CLIENT);
        BOUNDARY_PATTERNS.put("JmsTemplate", BoundaryType.MQ);
        BOUNDARY_PATTERNS.put("KafkaTemplate", BoundaryType.MQ);
    }

    public List<Fact> extract(CompilationUnit cu, Path filePath) {
        List<Fact> facts = new ArrayList<>();
        String filePathString = filePath.toString();

        // メソッド呼び出しから境界操作を検出
        cu.findAll(MethodCallExpr.class).forEach(call -> {
            detectBoundaryOperation(call).ifPresent(boundary -> {
                FactType factType = toFactType(boundary.getBoundaryType());
                facts.add(createFact(factType, boundary, filePathString, call));
            });
        });

        // Repository 継承からJPA境界を検出
        cu.findAll(ClassOrInterfaceDeclaration.class).forEach(cls -> {
            cls.getExtendedTypes().forEach(ext -> {
                if (ext.getNameAsString().contains("Repository")) {
                    BoundaryFactData data = BoundaryFactData.builder()
                            .boundaryType(BoundaryType.JPA)
                            .operation("repository")
                            .target(ext.getNameAsString())
                            .sql(null)
                            .build();
                    facts.add(createFact(
                            FactType.JPA,
                            data,
                            filePathString,
                            cls));
                }
            });
        });

        return facts;
    }

    private Optional<BoundaryFactData> detectBoundaryOperation(MethodCallExpr call) {
        // scope が EntityManager/JdbcTemplate/RestTemplate などの場合に検出
        String scopeName = call.getScope()
                .map(Object::toString)
                .orElse("");

        for (Map.Entry<String, BoundaryType> entry : BOUNDARY_PATTERNS.entrySet()) {
            String key = entry.getKey();
            if (scopeName.contains(key) ||
                    scopeName.toLowerCase().contains(key.toLowerCase())) {
                BoundaryType type = entry.getValue();
                String operation = call.getNameAsString();
                String target = scopeName;
                String sql = extractSqlLiteral(call);

                return Optional.of(BoundaryFactData.builder()
                        .boundaryType(type)
                        .operation(operation)
                        .target(target)
                        .sql(sql)
                        .build());
            }
        }

        return Optional.empty();
    }

    private String extractSqlLiteral(MethodCallExpr call) {
        return call.getArguments().stream()
                .findFirst()
                .filter(arg -> arg.isStringLiteralExpr())
                .map(arg -> arg.asStringLiteralExpr().getValue())
                .orElse(null);
    }

    private FactType toFactType(BoundaryType boundaryType) {
        return switch (boundaryType) {
            case JDBC -> FactType.JDBC;
            case JPA -> FactType.JPA;
            case REST_CLIENT -> FactType.REST_CLIENT;
            case FILE_IO -> FactType.FILE_IO;
            case MQ -> FactType.MQ;
        };
    }

    private Fact createFact(
            FactType type,
            BoundaryFactData data,
            String filePath,
            Node node
    ) {
        SourceLocation location = buildSourceLocation(filePath, node);
        FactMetadata metadata = FactMetadata.builder()
                .extractedAt(LocalDateTime.now())
                .language("java")
                .version(System.getProperty("java.version"))
                .build();

        return Fact.builder()
                .id(UUID.randomUUID().toString())
                .type(type)
                .sourceLocation(location)
                .data(data)
                .metadata(metadata)
                .build();
    }

    private SourceLocation buildSourceLocation(String filePath, Node node) {
        Range range = node.getRange().orElse(null);
        int start = range != null ? range.begin.line : -1;
        int end = range != null ? range.end.line : -1;

        return SourceLocation.builder()
                .filePath(filePath)
                .startLine(start)
                .endLine(end)
                .className(null)
                .methodName(null)
                .build();
    }
}


