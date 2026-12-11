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
import java.util.List;

/**
 * Parses a JaCoCo XML report ({@code jacoco.xml}) into a structured coverage summary.
 */
@Component
public class JacocoReportParser {

    private static final Logger log = LoggerFactory.getLogger(JacocoReportParser.class);

    public CoverageSummary parse(Path jacocoXml) {
        if (jacocoXml == null || !Files.exists(jacocoXml)) {
            log.warn("JaCoCo report not found: {}", jacocoXml);
            return null;
        }
        try {
            Document document = newDocumentBuilder().parse(jacocoXml.toFile());
            Element report = document.getDocumentElement();

            Counter total = readCounters(report);
            List<PackageCoverage> packages = new ArrayList<>();
            List<ClassCoverage> classes = new ArrayList<>();

            for (Element pkg : childElements(report, "package")) {
                String pkgName = pkg.getAttribute("name").replace('/', '.');
                packages.add(new PackageCoverage(pkgName, readCounters(pkg)));
                for (Element cls : childElements(pkg, "class")) {
                    String className = cls.getAttribute("name").replace('/', '.');
                    classes.add(new ClassCoverage(className, pkgName, readCounters(cls)));
                }
            }

            return new CoverageSummary(total, packages, classes);
        } catch (Exception ex) {
            log.warn("Failed to parse JaCoCo report {}: {}", jacocoXml, ex.getMessage());
            return null;
        }
    }

    private Counter readCounters(Element parent) {
        int lineCovered = 0, lineTotal = 0;
        int branchCovered = 0, branchTotal = 0;
        int methodCovered = 0, methodTotal = 0;
        int classCovered = 0, classTotal = 0;
        int instructionCovered = 0, instructionTotal = 0;

        for (Element counter : childElements(parent, "counter")) {
            String type = counter.getAttribute("type");
            int missed = parseInt(counter.getAttribute("missed"));
            int covered = parseInt(counter.getAttribute("covered"));
            switch (type) {
                case "LINE" -> { lineCovered = covered; lineTotal = missed + covered; }
                case "BRANCH" -> { branchCovered = covered; branchTotal = missed + covered; }
                case "METHOD" -> { methodCovered = covered; methodTotal = missed + covered; }
                case "CLASS" -> { classCovered = covered; classTotal = missed + covered; }
                case "INSTRUCTION" -> { instructionCovered = covered; instructionTotal = missed + covered; }
                default -> { }
            }
        }
        return new Counter(lineCovered, lineTotal, branchCovered, branchTotal,
                methodCovered, methodTotal, classCovered, classTotal,
                instructionCovered, instructionTotal);
    }

    private List<Element> childElements(Element parent, String tagName) {
        List<Element> result = new ArrayList<>();
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (node.getNodeType() == Node.ELEMENT_NODE && tagName.equals(node.getNodeName())) {
                result.add((Element) node);
            }
        }
        return result;
    }

    private int parseInt(String value) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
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

    public record Counter(
            int lineCovered, int lineTotal,
            int branchCovered, int branchTotal,
            int methodCovered, int methodTotal,
            int classCovered, int classTotal,
            int instructionCovered, int instructionTotal
    ) {
    }

    public record PackageCoverage(String name, Counter counter) {
    }

    public record ClassCoverage(String name, String packageName, Counter counter) {
    }

    public record CoverageSummary(Counter total, List<PackageCoverage> packages, List<ClassCoverage> classes) {
    }
}
