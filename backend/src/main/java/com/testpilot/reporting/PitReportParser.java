package com.testpilot.reporting;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parses a PIT mutation report ({@code mutations.xml}) into a structured summary.
 */
@Component
public class PitReportParser {

    private static final Logger log = LoggerFactory.getLogger(PitReportParser.class);

    public MutationSummary parse(Path mutationsXml) {
        if (mutationsXml == null || !Files.exists(mutationsXml)) {
            log.warn("PIT mutation report not found: {}", mutationsXml);
            return null;
        }
        try {
            Document document = newDocumentBuilder().parse(mutationsXml.toFile());
            Element root = document.getDocumentElement();

            List<Mutant> mutants = new ArrayList<>();
            int killed = 0;
            int survived = 0;
            int noCoverage = 0;
            int timedOut = 0;
            int other = 0;

            NodeList mutationNodes = root.getElementsByTagName("mutation");
            for (int i = 0; i < mutationNodes.getLength(); i++) {
                Element mutation = (Element) mutationNodes.item(i);
                String status = mutation.getAttribute("status");
                if (status == null || status.isBlank()) {
                    status = "UNKNOWN";
                }
                String className = childText(mutation, "mutatedClass");
                String method = childText(mutation, "mutatedMethod");
                String mutator = shortMutator(childText(mutation, "mutator"));
                int line = parseInt(childText(mutation, "lineNumber"));
                String description = childText(mutation, "description");
                String id = childText(mutation, "index");
                if (id.isBlank()) {
                    id = String.valueOf(i);
                }

                mutants.add(new Mutant(id, className, method, mutator, line, description, status));

                switch (status) {
                    case "KILLED" -> killed++;
                    case "SURVIVED" -> survived++;
                    case "NO_COVERAGE" -> noCoverage++;
                    case "TIMED_OUT" -> timedOut++;
                    default -> other++;
                }
            }

            int total = mutants.size();
            int denominator = total - noCoverage - other;
            double score = denominator <= 0 ? 0.0 : (killed * 100.0) / denominator;

            return new MutationSummary(total, killed, survived, noCoverage, timedOut,
                    round(score), mutants, buildMutatorStats(mutants));
        } catch (Exception ex) {
            log.warn("Failed to parse PIT report {}: {}", mutationsXml, ex.getMessage());
            return null;
        }
    }

    /**
     * Recomputes mutator statistics from a persisted list of mutants.
     */
    public List<MutatorStat> buildMutatorStats(List<Mutant> mutants) {
        Map<String, int[]> grouped = new LinkedHashMap<>();
        for (Mutant m : mutants) {
            int[] counts = grouped.computeIfAbsent(m.mutator(), k -> new int[3]);
            counts[0]++;
            if ("KILLED".equals(m.status())) {
                counts[1]++;
            } else if ("SURVIVED".equals(m.status())) {
                counts[2]++;
            }
        }
        List<MutatorStat> stats = new ArrayList<>();
        grouped.forEach((mutator, counts) ->
                stats.add(new MutatorStat(mutator, counts[0], counts[1], counts[2])));
        stats.sort((a, b) -> Integer.compare(b.total(), a.total()));
        return stats;
    }

    private String childText(Element parent, String tagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);
        if (nodes.getLength() == 0) {
            return "";
        }
        return nodes.item(0).getTextContent() == null ? "" : nodes.item(0).getTextContent().trim();
    }

    private String shortMutator(String fullyQualified) {
        if (fullyQualified == null || fullyQualified.isBlank()) {
            return "UNKNOWN";
        }
        int idx = fullyQualified.lastIndexOf('.');
        String simple = idx >= 0 ? fullyQualified.substring(idx + 1) : fullyQualified;
        return simple.replace("Mutator", "");
    }

    private int parseInt(String value) {
        try {
            return Integer.parseInt(value.trim());
        } catch (Exception ex) {
            return 0;
        }
    }

    private double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private DocumentBuilder newDocumentBuilder() throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        // XXE hardening: allow DOCTYPE but block all external entity resolution
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        try {
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        } catch (Exception ignored) {
        }
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        return factory.newDocumentBuilder();
    }

    public record Mutant(
            String id,
            String className,
            String method,
            String mutator,
            int line,
            String description,
            String status
    ) {
    }

    public record MutatorStat(String mutator, int total, int killed, int survived) {
    }

    public record MutationSummary(
            int totalMutations,
            int killedMutations,
            int survivedMutations,
            int noCoverageMutations,
            int timedOutMutations,
            double mutationScore,
            List<Mutant> mutants,
            List<MutatorStat> mutatorStats
    ) {
        public List<Mutant> survivingMutants() {
            return mutants.stream().filter(m -> !"KILLED".equals(m.status())).toList();
        }
    }
}
