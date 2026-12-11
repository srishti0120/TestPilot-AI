package com.testpilot.reporting;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class JacocoReportParserTest {

    private final JacocoReportParser parser = new JacocoReportParser();

    @TempDir
    Path tempDir;

    @Test
    void parsesReportPackagesAndClasses() throws Exception {
        Path xml = tempDir.resolve("jacoco.xml");
        Files.writeString(xml, """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <report name="calculator">
                  <package name="com/example">
                    <class name="com/example/Calculator" sourcefilename="Calculator.java">
                      <counter type="INSTRUCTION" missed="2" covered="8"/>
                      <counter type="LINE" missed="1" covered="3"/>
                      <counter type="BRANCH" missed="2" covered="1"/>
                      <counter type="METHOD" missed="0" covered="2"/>
                      <counter type="CLASS" missed="0" covered="1"/>
                    </class>
                    <counter type="INSTRUCTION" missed="2" covered="8"/>
                    <counter type="LINE" missed="1" covered="3"/>
                    <counter type="BRANCH" missed="2" covered="1"/>
                    <counter type="METHOD" missed="0" covered="2"/>
                    <counter type="CLASS" missed="0" covered="1"/>
                  </package>
                  <counter type="INSTRUCTION" missed="2" covered="8"/>
                  <counter type="LINE" missed="1" covered="3"/>
                  <counter type="BRANCH" missed="2" covered="1"/>
                  <counter type="METHOD" missed="0" covered="2"/>
                  <counter type="CLASS" missed="0" covered="1"/>
                </report>
                """);

        JacocoReportParser.CoverageSummary summary = parser.parse(xml);

        assertNotNull(summary);
        assertEquals(3, summary.total().lineCovered());
        assertEquals(4, summary.total().lineTotal());
        assertEquals(1, summary.total().branchCovered());
        assertEquals(3, summary.total().branchTotal());
        assertEquals(8, summary.total().instructionCovered());
        assertEquals(10, summary.total().instructionTotal());
        assertEquals(1, summary.packages().size());
        assertEquals("com.example", summary.packages().get(0).name());
        assertEquals(1, summary.classes().size());
        assertEquals("com.example.Calculator", summary.classes().get(0).name());
        assertEquals("com.example", summary.classes().get(0).packageName());
    }

    @Test
    void returnsNullWhenReportMissing() {
        assertNull(parser.parse(tempDir.resolve("missing.xml")));
    }
}
