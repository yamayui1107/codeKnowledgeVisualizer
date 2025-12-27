package com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.parser.extractor;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import com.github.javaparser.Range;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.MarkerAnnotationExpr;
import com.github.javaparser.ast.expr.MemberValuePair;
import com.github.javaparser.ast.expr.NormalAnnotationExpr;
import com.github.javaparser.ast.expr.SingleMemberAnnotationExpr;
import com.github.javaparser.ast.nodeTypes.NodeWithAnnotations;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.AnnotationInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ColumnMapping;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactMetadata;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.DataFactData;

import org.springframework.stereotype.Component;

/**
 * データFact（フィールド / メソッド引数 / 戻り値 / Entity）を抽出する。
 */
@Component
public class DataFactExtractor {

    public List<Fact> extract(CompilationUnit cu, Path filePath) {
        List<Fact> facts = new ArrayList<>();
        String filePathString = filePath.toString();

        // フィールド定義
        cu.findAll(FieldDeclaration.class).forEach(field -> {
            field.getVariables().forEach(var -> {
                DataFactData data = DataFactData.builder()
                        .name(var.getNameAsString())
                        .type(field.getElementType().asString())
                        .annotations(extractAnnotations(field))
                        .isEntity(hasEntityAnnotation(field))
                        .columnMapping(extractColumnMapping(field))
                        .build();

                facts.add(createFact(
                        FactType.FIELD,
                        data,
                        filePathString,
                        field,
                        getEnclosingClassName(field),
                        null));
            });
        });

        // メソッド引数
        cu.findAll(MethodDeclaration.class).forEach(method -> {
            method.getParameters().forEach(param -> {
                DataFactData data = DataFactData.builder()
                        .name(param.getNameAsString())
                        .type(param.getType().asString())
                        .annotations(extractAnnotations(param))
                        .isEntity(false)
                        .columnMapping(null)
                        .build();

                facts.add(createFact(
                        FactType.PARAMETER,
                        data,
                        filePathString,
                        param,
                        getEnclosingClassName(method),
                        method.getNameAsString()));
            });

            // 戻り値型
            if (!method.getType().isVoidType()) {
                DataFactData data = DataFactData.builder()
                        .name(method.getNameAsString())
                        .type(method.getType().asString())
                        .annotations(extractAnnotations(method))
                        .isEntity(false)
                        .columnMapping(null)
                        .build();

                facts.add(createFact(
                        FactType.RETURN_TYPE,
                        data,
                        filePathString,
                        method,
                        getEnclosingClassName(method),
                        method.getNameAsString()));
            }
        });

        // クラスレベルのEntity
        cu.findAll(ClassOrInterfaceDeclaration.class).forEach(cls -> {
            if (hasEntityAnnotation(cls)) {
                DataFactData data = DataFactData.builder()
                        .name(cls.getNameAsString())
                        .type(cls.getNameAsString())
                        .annotations(extractAnnotations(cls))
                        .isEntity(true)
                        .columnMapping(null)
                        .build();

                facts.add(createFact(
                        FactType.ENTITY,
                        data,
                        filePathString,
                        cls,
                        cls.getNameAsString(),
                        null));
            }
        });

        return facts;
    }

    private List<AnnotationInfo> extractAnnotations(NodeWithAnnotations<?> node) {
        return node.getAnnotations().stream()
                .map(this::toAnnotationInfo)
                .collect(Collectors.toList());
    }

    private AnnotationInfo toAnnotationInfo(AnnotationExpr expr) {
        String name = expr.getNameAsString();
        Map<String, String> attributes = new HashMap<>();

        if (expr instanceof NormalAnnotationExpr normal) {
            for (MemberValuePair pair : normal.getPairs()) {
                attributes.put(pair.getNameAsString(), pair.getValue().toString());
            }
        } else if (expr instanceof SingleMemberAnnotationExpr single) {
            attributes.put("value", single.getMemberValue().toString());
        } else if (expr instanceof MarkerAnnotationExpr) {
            // no attributes
        }

        return AnnotationInfo.builder()
                .name(name)
                .attributes(attributes)
                .build();
    }

    private boolean hasEntityAnnotation(NodeWithAnnotations<?> node) {
        return node.getAnnotations().stream()
                .anyMatch(a -> a.getNameAsString().endsWith("Entity"));
    }

    private ColumnMapping extractColumnMapping(FieldDeclaration field) {
        Optional<AnnotationExpr> columnAnn = field.getAnnotations().stream()
                .filter(a -> a.getNameAsString().endsWith("Column"))
                .findFirst();

        if (columnAnn.isEmpty()) {
            return null;
        }

        Map<String, String> attrs = toAnnotationInfo(columnAnn.get()).getAttributes();
        String columnName = attrs.getOrDefault("name", null);

        boolean id = field.getAnnotations().stream()
                .anyMatch(a -> a.getNameAsString().endsWith("Id"));

        // nullable 属性が指定されていなければ true とみなす
        boolean nullable = !attrs.containsKey("nullable") || Boolean.parseBoolean(attrs.get("nullable"));

        return ColumnMapping.builder()
                .tableName(null)
                .columnName(columnName)
                .id(id)
                .nullable(nullable)
                .build();
    }

    private String getEnclosingClassName(Node node) {
        Node current = node;
        while (current != null) {
            if (current instanceof ClassOrInterfaceDeclaration cls) {
                return cls.getNameAsString();
            }
            current = current.getParentNode().orElse(null);
        }
        return "";
    }

    private Fact createFact(
            FactType type,
            DataFactData data,
            String filePath,
            Node node,
            String className,
            String methodName
    ) {
        SourceLocation location = buildSourceLocation(filePath, node, className, methodName);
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

    private SourceLocation buildSourceLocation(String filePath, Node node, String className, String methodName) {
        Range range = node.getRange().orElse(null);
        int start = range != null ? range.begin.line : -1;
        int end = range != null ? range.end.line : -1;

        return SourceLocation.builder()
                .filePath(filePath)
                .startLine(start)
                .endLine(end)
                .className(className)
                .methodName(methodName)
                .build();
    }
}


