package com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.parser.extractor;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.github.javaparser.Range;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.stmt.TryStmt;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ConstraintType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactMetadata;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.ConstraintFactData;

import org.springframework.stereotype.Component;

/**
 * 制約Fact（トランザクション / 例外ハンドリングなど）を抽出する。
 */
@Component
public class ConstraintFactExtractor {

    public List<Fact> extract(CompilationUnit cu, Path filePath) {
        List<Fact> facts = new ArrayList<>();
        String filePathString = filePath.toString();

        // @Transactional 検出
        cu.findAll(MethodDeclaration.class).forEach(method -> {
            method.getAnnotationByName("Transactional").ifPresent(ann -> {
                ConstraintFactData data = ConstraintFactData.builder()
                        .constraintType(ConstraintType.TRANSACTION)
                        .scope(method.getNameAsString())
                        .propagation(extractAnnotationValue(ann, "propagation"))
                        .validationRules(List.of())
                        .exceptionTypes(List.of())
                        .build();
                facts.add(createFact(
                        FactType.TRANSACTION,
                        data,
                        filePathString,
                        method));
            });
        });

        // try-catch 検出
        cu.findAll(TryStmt.class).forEach(tryStmt -> {
            tryStmt.getCatchClauses().forEach(catchClause -> {
                ConstraintFactData data = ConstraintFactData.builder()
                        .constraintType(ConstraintType.EXCEPTION)
                        .scope(getEnclosingMethodName(tryStmt).orElse(null))
                        .propagation(null)
                        .validationRules(List.of())
                        .exceptionTypes(List.of(catchClause.getParameter().getType().asString()))
                        .build();
                facts.add(createFact(
                        FactType.EXCEPTION,
                        data,
                        filePathString,
                        tryStmt));
            });
        });

        return facts;
    }

    private String extractAnnotationValue(AnnotationExpr ann, String key) {
        return ann.toString();
    }

    private Optional<String> getEnclosingMethodName(Node node) {
        Node current = node;
        while (current != null) {
            if (current instanceof MethodDeclaration method) {
                return Optional.of(method.getNameAsString());
            }
            current = current.getParentNode().orElse(null);
        }
        return Optional.empty();
    }

    private Fact createFact(
            FactType type,
            ConstraintFactData data,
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
                .methodName(getEnclosingMethodName(node).orElse(null))
                .build();
    }
}


