package com.testpilot.reporting;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class PitReportParserTest {

    private final PitReportParser parser = new PitReportParser();

    @TempDir
    Path tempDir;

    @Test
    void parsesMutationStatusesAndScore() throws Exception {
        Path xml = tempDir.resolve("mutations.xml");
        Files.writeString(xml, """
                <?xml version="1.0" encoding="UTF-8"?>
                <mutations partial="false">
                  <mutation detected="true" status="KILLED" numberOfTestsRun="1">
                    <sourceFile>Calculator.java</sourceFile>
                    <mutatedClass>com.example.Calculator</mutatedClass>
                    <mutatedMethod>add</mutatedMethod>
                    <methodDescription>(II)I</methodDescription>
                    <lineNumber>5</lineNumber>
                    <mutator>org.pitest.mutationtest.engine.gregor.mutators.MathMutator</mutator>
                    <index>1</index>
                    <killedBy>com.example.CalculatorTest</killedBy>
                    <description>Replaced integer addition with subtraction</description>
                  </mutation>
                  <mutation detected="false" status="SURVIVED" numberOfTestsRun="1">
                    <sourceFile>Calculator.java</sourceFile>
                    <mutatedClass>com.example.Calculator</mutatedClass>
                    <mutatedMethod>subtract</mutatedMethod>
                    <methodDescription>(II)I</methodDescription>
                    <lineNumber>9</lineNumber>
                    <mutator>org.pitest.mutationtest.engine.gregor.mutators.ConditionalsBoundaryMutator</mutator>
                    <index>2</index>
                    <description>changed conditional boundary</description>
                  </mutation>
                  <mutation detected="false" status="NO_COVERAGE" numberOfTestsRun="0">
                    <sourceFile>Calculator.java</sourceFile>
                    <mutatedClass>com.example.Calculator</mutatedClass>
                    <mutatedMethod>divide</mutatedMethod>
                    <methodDescription>(II)I</methodDescription>
                    <lineNumber>15</lineNumber>
                    <mutator>org.pitest.mutationtest.engine.gregor.mutators.MathMutator</mutator>
                    <index>3</index>
                    <description>Replaced integer division with multiplication</description>
                  </mutation>
                </mutations>
                """);

        PitReportParser.MutationSummary summary = parser.parse(xml);

        assertNotNull(summary);
        assertEquals(3, summary.totalMutations());
        assertEquals(1, summary.killedMutations());
        assertEquals(1, summary.survivedMutations());
        assertEquals(1, summary.noCoverageMutations());
        // score = killed / (total - noCoverage) = 1 / 2 = 50.0
        assertEquals(50.0, summary.mutationScore());
        assertEquals(2, summary.survivingMutants().size());
        assertEquals(2, summary.mutatorStats().size());

        PitReportParser.MutatorStat math = summary.mutatorStats().stream()
                .filter(s -> s.mutator().equals("Math"))
                .findFirst()
                .orElseThrow();
        assertEquals(2, math.total());
        assertEquals(1, math.killed());
        assertEquals(0, math.survived());
    }

    @Test
    void returnsNullWhenReportMissing() {
        assertNull(parser.parse(tempDir.resolve("missing.xml")));
    }
}
