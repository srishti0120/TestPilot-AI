package com.testpilot.execution;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Parses Maven Surefire XML test reports into {@link ParsedExecutionResult}.
 * Uses a JDK DOM parser with XXE hardening (no external XML dependency).
 */
@Component
public class TestResultParser {

    private static final Logger log = LoggerFactory.getLogger(TestResultParser.class);

    private final DocumentBuilderFactory dbf;

    public TestResultParser() {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        // XXE hardening: allow DOCTYPE but block all external entity resolution
        factory.setNamespaceAware(false);
        try {
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        } catch (ParserConfigurationException ignored) {
        }
        this.dbf = factory;
    }

    public ParsedExecutionResult parseSurefireReports(Path surefireReportsDir) {
        if (!Files.exists(surefireReportsDir) || !Files.isDirectory(surefireReportsDir)) {
            log.warn("Surefire reports directory not found: {}", surefireReportsDir);
            return emptyResult();
        }

        List<ParsedTestResult> results = new ArrayList<>();
        int totalTests = 0;
        int passedTests = 0;
        int failedTests = 0;
        int errorTests = 0;
        int skippedTests = 0;

        try (Stream<Path> stream = Files.list(surefireReportsDir)) {
            List<Path> xmlFiles = stream
                    .filter(p -> p.toString().endsWith(".xml"))
                    .filter(p -> p.getFileName().toString().startsWith("TEST-"))
                    .sorted()
                    .toList();

            for (Path xmlFile : xmlFiles) {
                try {
                    Document doc = parse(xmlFile.toFile());
                    Element root = doc.getDocumentElement();
                    if (!"testsuite".equals(root.getTagName())) {
                        continue;
                    }
                    String className = root.getAttribute("name");

                    NodeList testCases = root.getElementsByTagName("testcase");
                    for (int i = 0; i < testCases.getLength(); i++) {
                        Node node = testCases.item(i);
                        if (!(node instanceof Element tc)) {
                            continue;
                        }
                        totalTests++;

                        String methodName = tc.getAttribute("name");
                        double time = parseDouble(tc.getAttribute("time"));
                        String status = "PASSED";
                        String failureMessage = null;
                        String failureType = null;
                        String stackTrace = null;

                        NodeList children = tc.getChildNodes();
                        for (int j = 0; j < children.getLength(); j++) {
                            Node child = children.item(j);
                            if (!(child instanceof Element el)) {
                                continue;
                            }
                            String tag = el.getTagName();
                            if ("failure".equals(tag) || "error".equals(tag)) {
                                status = "failure".equals(tag) ? "FAILED" : "ERROR";
                                failureMessage = el.getAttribute("message");
                                failureType = el.getAttribute("type");
                                stackTrace = el.getTextContent() == null ? null : el.getTextContent().trim();
                                if (stackTrace != null && stackTrace.isEmpty()) {
                                    stackTrace = null;
                                }
                            } else if ("skipped".equals(tag)) {
                                status = "SKIPPED";
                            }
                        }

                        ParsedTestResult parsed = new ParsedTestResult(
                                className,
                                methodName,
                                status,
                                time,
                                failureMessage,
                                failureType,
                                stackTrace
                        );
                        results.add(parsed);

                        switch (status) {
                            case "PASSED" -> passedTests++;
                            case "FAILED" -> failedTests++;
                            case "ERROR" -> errorTests++;
                            case "SKIPPED" -> skippedTests++;
                        }
                    }
                } catch (Exception ex) {
                    log.warn("Failed to parse Surefire report {}: {}", xmlFile, ex.getMessage());
                }
            }
        } catch (IOException ex) {
            log.warn("Error reading surefire reports directory: {}", ex.getMessage());
        }

        return new ParsedExecutionResult(results, totalTests, passedTests, failedTests, errorTests, skippedTests);
    }

    private Document parse(File xmlFile)
            throws ParserConfigurationException, IOException, SAXException {
        DocumentBuilder builder = dbf.newDocumentBuilder();
        return builder.parse(new InputSource(xmlFile.toURI().toString()));
    }

    private double parseDouble(String value) {
        if (value == null || value.isBlank()) {
            return 0.0;
        }
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException ex) {
            return 0.0;
        }
    }

    private ParsedExecutionResult emptyResult() {
        return new ParsedExecutionResult(List.of(), 0, 0, 0, 0, 0);
    }

    public record ParsedExecutionResult(
            List<ParsedTestResult> testResults,
            int totalTests,
            int passedTests,
            int failedTests,
            int errorTests,
            int skippedTests
    ) {
    }

    public record ParsedTestResult(
            String className,
            String methodName,
            String status,
            double durationSeconds,
            String failureMessage,
            String failureType,
            String stackTrace
    ) {
    }
}
