package com.ksk.codeKnowledgeVisualizer.infrastructure.grouper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.ksk.codeKnowledgeVisualizer.domain.entity.ClassifiedFact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.FactGroup;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.BoundaryType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactCategory;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.GroupType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SpringComponentType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.BoundaryFactData;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.InvocationFactData;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.StructureFactData;

import org.springframework.stereotype.Component;

/**
 * 呼び出しグラフに基づいて ClassifiedFact をビジネス単位の FactGroup にまとめる Grouper。
 *
 * 設計ドキュメントのグルーピングアルゴリズムを簡略化した実装。
 */
@Component
public class CallGraphBasedGrouper {

    public List<FactGroup> group(List<ClassifiedFact> facts) {
        CallGraph callGraph = buildCallGraph(facts);
        Set<String> entryPoints = findEntryPoints(facts);

        Map<String, List<ClassifiedFact>> factsByClass = facts.stream()
                // ソース位置やクラス名を持たないFactはグルーピング対象外とする
                .filter(f -> f.getFact().getSourceLocation() != null)
                .collect(Collectors.groupingBy(f -> {
                    SourceLocation loc = f.getFact().getSourceLocation();
                    String className = loc.getClassName();
                    if (className == null || className.isBlank()) {
                        String filePath = loc.getFilePath();
                        // クラス名が取れない場合はファイルパスでグルーピング
                        return filePath != null && !filePath.isBlank() ? filePath : "<unknown>";
                    }
                    return className;
                }));

        List<FactGroup> groups = new ArrayList<>();
        Set<String> visitedClasses = new HashSet<>();

        // エントリーポイントごとのグルーピング
        for (String entry : entryPoints) {
            if (visitedClasses.contains(entry)) {
                continue;
            }
            Set<String> reachable = callGraph.getReachableClasses(entry);
            reachable.removeAll(visitedClasses);
            if (reachable.isEmpty()) {
                continue;
            }
            FactGroup group = createGroup(reachable, factsByClass);
            groups.add(group);
            visitedClasses.addAll(reachable);
        }

        // まだどのグループにも属していないクラスをまとめるフォールバックグループ
        Set<String> remainingClasses = new HashSet<>(factsByClass.keySet());
        remainingClasses.removeAll(visitedClasses);
        if (!remainingClasses.isEmpty()) {
            FactGroup group = createGroup(remainingClasses, factsByClass);
            groups.add(group);
        }

        // 依存関係を設定
        assignDependencies(groups, callGraph);

        return groups;
    }

    private CallGraph buildCallGraph(List<ClassifiedFact> facts) {
        CallGraph graph = new CallGraph();
        for (ClassifiedFact cf : facts) {
            Fact fact = cf.getFact();
            if (fact.getType() == FactType.METHOD_CALL || fact.getType() == FactType.CONSTRUCTOR_CALL) {
                if (fact.getData() instanceof InvocationFactData data) {
                    String from = data.getCaller().getClassName();
                    String to = data.getCallee().getClassName();
                    graph.addEdge(from, to);
                }
            }
        }
        return graph;
    }

    private Set<String> findEntryPoints(List<ClassifiedFact> facts) {
        return facts.stream()
                .filter(f -> f.getCategory() == FactCategory.STRUCTURE)
                .map(ClassifiedFact::getFact)
                .map(Fact::getData)
                .filter(StructureFactData.class::isInstance)
                .map(StructureFactData.class::cast)
                .filter(this::isEntryPointStructure)
                .map(StructureFactData::getName)
                .collect(Collectors.toSet());
    }

    private boolean isEntryPointStructure(StructureFactData data) {
        if (data.getSpringComponentType() == SpringComponentType.CONTROLLER
                || data.getSpringComponentType() == SpringComponentType.REST_CONTROLLER) {
            return true;
        }
        return data.getAnnotations() != null && data.getAnnotations().stream()
                .anyMatch(a ->
                        a.getName().contains("Controller")
                                || a.getName().contains("Listener")
                                || a.getName().equals("Scheduled"));
    }

    private FactGroup createGroup(Set<String> classNames,
                                  Map<String, List<ClassifiedFact>> factsByClass) {
        List<ClassifiedFact> groupFacts = classNames.stream()
                .flatMap(c -> factsByClass.getOrDefault(c, List.of()).stream())
                .toList();

        String id = UUID.randomUUID().toString();

        Set<String> entryPoints = groupFacts.stream()
                .filter(f -> f.getCategory() == FactCategory.STRUCTURE)
                .map(ClassifiedFact::getFact)
                .map(Fact::getData)
                .filter(StructureFactData.class::isInstance)
                .map(StructureFactData.class::cast)
                .filter(this::isEntryPointStructure)
                .map(StructureFactData::getName)
                .collect(Collectors.toSet());

        Set<String> boundaryTypes = groupFacts.stream()
                .filter(f -> f.getCategory() == FactCategory.BOUNDARY)
                .map(ClassifiedFact::getFact)
                .map(Fact::getData)
                .filter(BoundaryFactData.class::isInstance)
                .map(BoundaryFactData.class::cast)
                .map(BoundaryFactData::getBoundaryType)
                .map(BoundaryType::name)
                .collect(Collectors.toSet());

        Set<String> entityNames = groupFacts.stream()
                .filter(f -> f.getFact().getType() == FactType.ENTITY)
                .map(ClassifiedFact::getFact)
                .map(Fact::getData)
                .filter(com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.DataFactData.class::isInstance)
                .map(com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.DataFactData.class::cast)
                .map(com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.DataFactData::getName)
                .collect(Collectors.toSet());

        String name = assignGroupName(entryPoints, entityNames, id);
        GroupType type = determineGroupType(entryPoints, boundaryTypes);

        return FactGroup.builder()
                .id(id)
                .name(name)
                .responsibility(null)
                .facts(groupFacts)
                .dependencies(new ArrayList<>()) // 後で設定
                .type(type)
                .entryPoints(entryPoints)
                .boundaryTypes(boundaryTypes)
                .entityNames(entityNames)
                .build();
    }

    private String assignGroupName(Set<String> entryPoints,
                                   Set<String> entityNames,
                                   String id) {
        if (!entryPoints.isEmpty()) {
            String ep = entryPoints.iterator().next();
            return extractBusinessName(ep) + "処理";
        }
        if (!entityNames.isEmpty()) {
            String en = entityNames.iterator().next();
            return en + "管理";
        }
        return "グループ" + id.substring(0, 8);
    }

    private String extractBusinessName(String className) {
        return className
                .replace("Controller", "")
                .replace("Service", "")
                .replace("Repository", "");
    }

    private GroupType determineGroupType(Set<String> entryPoints,
                                         Set<String> boundaryTypes) {
        if (!entryPoints.isEmpty()) {
            return GroupType.BUSINESS_FLOW;
        }
        if (boundaryTypes.contains(BoundaryType.JPA.name())) {
            return GroupType.DATA_ACCESS;
        }
        return GroupType.SHARED_SERVICE;
    }

    private void assignDependencies(List<FactGroup> groups, CallGraph callGraph) {
        // クラス名 → グループID のマップ
        Map<String, String> classToGroup = new HashMap<>();
        for (FactGroup group : groups) {
            Set<String> classNames = group.getFacts().stream()
                    .map(ClassifiedFact::getFact)
                    .map(Fact::getSourceLocation)
                    .map(SourceLocation::getClassName)
                    .collect(Collectors.toSet());
            for (String cls : classNames) {
                classToGroup.put(cls, group.getId());
            }
        }

        Map<String, Set<String>> edges = callGraph.getEdges();

        for (FactGroup group : groups) {
            Set<String> depIds = new HashSet<>();

            Set<String> classesInGroup = group.getFacts().stream()
                    .map(ClassifiedFact::getFact)
                    .map(Fact::getSourceLocation)
                    .map(SourceLocation::getClassName)
                    .collect(Collectors.toSet());

            for (String cls : classesInGroup) {
                Set<String> targets = edges.getOrDefault(cls, Set.of());
                for (String targetClass : targets) {
                    String targetGroupId = classToGroup.get(targetClass);
                    if (targetGroupId != null && !targetGroupId.equals(group.getId())) {
                        depIds.add(targetGroupId);
                    }
                }
            }

            group.getDependencies().clear();
            group.getDependencies().addAll(depIds);
        }
    }
}


