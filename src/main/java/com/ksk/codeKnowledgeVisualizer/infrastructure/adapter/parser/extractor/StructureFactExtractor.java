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

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.MarkerAnnotationExpr;
import com.github.javaparser.ast.expr.MemberValuePair;
import com.github.javaparser.ast.expr.NormalAnnotationExpr;
import com.github.javaparser.ast.expr.SingleMemberAnnotationExpr;
import com.github.javaparser.ast.nodeTypes.NodeWithAnnotations;
import com.github.javaparser.ast.PackageDeclaration;
import com.github.javaparser.ast.Modifier;
import com.github.javaparser.Range;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.AnnotationInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactMetadata;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SpringComponentType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.StructureFactData;

import org.springframework.stereotype.Component;

/**
 * 構造Fact（パッケージ / クラス / インターフェース / 列挙型）を抽出する。
 */
@Component
public class StructureFactExtractor {

    public List<Fact> extract(CompilationUnit cu, Path filePath) {
        List<Fact> facts = new ArrayList<>();
        String filePathString = filePath.toString();

        // パッケージ
        cu.getPackageDeclaration().ifPresent(pd -> {
            StructureFactData data = StructureFactData.builder()
                    .name(pd.getNameAsString())
                    .packageName(pd.getNameAsString())
                    .modifiers(List.of())
                    .annotations(List.of())
                    .extendsClass(null)
                    .implementsInterfaces(List.of())
                    .springComponentType(SpringComponentType.UNKNOWN)
                    .build();
            facts.add(createFact(FactType.PACKAGE, data, filePathString, pd, null, null));
        });

        // クラス / インターフェース
        cu.findAll(ClassOrInterfaceDeclaration.class).forEach(cls -> {
            StructureFactData data = StructureFactData.builder()
                    .name(cls.getNameAsString())
                    .packageName(cu.getPackageDeclaration().map(PackageDeclaration::getNameAsString).orElse(""))
                    .modifiers(cls.getModifiers().stream()
                            .map(Modifier::getKeyword)
                            .map(Modifier.Keyword::asString)
                            .collect(Collectors.toList()))
                    .annotations(extractAnnotations(cls))
                    .extendsClass(cls.getExtendedTypes().stream()
                            .findFirst()
                            .map(t -> t.getNameAsString())
                            .orElse(null))
                    .implementsInterfaces(cls.getImplementedTypes().stream()
                            .map(t -> t.getNameAsString())
                            .collect(Collectors.toList()))
                    .springComponentType(detectSpringComponent(cls))
                    .build();

            facts.add(createFact(
                    cls.isInterface() ? FactType.INTERFACE : FactType.CLASS,
                    data,
                    filePathString,
                    cls,
                    cls.getNameAsString(),
                    null));
        });

        // 列挙型
        cu.findAll(EnumDeclaration.class).forEach(enm -> {
            StructureFactData data = StructureFactData.builder()
                    .name(enm.getNameAsString())
                    .packageName(cu.getPackageDeclaration().map(PackageDeclaration::getNameAsString).orElse(""))
                    .modifiers(enm.getModifiers().stream()
                            .map(Modifier::getKeyword)
                            .map(Modifier.Keyword::asString)
                            .collect(Collectors.toList()))
                    .annotations(extractAnnotations(enm))
                    .extendsClass(null)
                    .implementsInterfaces(enm.getImplementedTypes().stream()
                            .map(t -> t.getNameAsString())
                            .collect(Collectors.toList()))
                    .springComponentType(SpringComponentType.UNKNOWN)
                    .build();

            facts.add(createFact(
                    FactType.ENUM,
                    data,
                    filePathString,
                    enm,
                    enm.getNameAsString(),
                    null));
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

    private SpringComponentType detectSpringComponent(NodeWithAnnotations<?> node) {
        Optional<String> annotationName = node.getAnnotations().stream()
                .map(a -> a.getNameAsString())
                .findFirst();

        if (annotationName.isEmpty()) {
            return SpringComponentType.UNKNOWN;
        }

        String name = annotationName.get();
        if (name.endsWith("RestController")) {
            return SpringComponentType.REST_CONTROLLER;
        }
        if (name.endsWith("Controller")) {
            return SpringComponentType.CONTROLLER;
        }
        if (name.endsWith("Service")) {
            return SpringComponentType.SERVICE;
        }
        if (name.endsWith("Repository")) {
            return SpringComponentType.REPOSITORY;
        }
        if (name.endsWith("Component")) {
            return SpringComponentType.COMPONENT;
        }
        if (name.endsWith("Configuration")) {
            return SpringComponentType.CONFIGURATION;
        }
        return SpringComponentType.UNKNOWN;
    }

    private Fact createFact(
            FactType type,
            StructureFactData data,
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


