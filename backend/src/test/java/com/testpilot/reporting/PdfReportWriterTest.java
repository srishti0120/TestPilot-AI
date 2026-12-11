package com.testpilot.reporting;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfReportWriterTest {

    @Test
    void producesStructurallyValidPdf() {
        byte[] pdf = PdfReportWriter.write(List.of(
                "TestPilot AI - Test Execution Report",
                "Total: 3  Passed: 2  Failed: 1",
                "Special characters: \\ ( ) & < > should be escaped"
        ));

        assertTrue(pdf.length > 100);
        String text = new String(pdf, StandardCharsets.US_ASCII);
        assertTrue(text.startsWith("%PDF-1.4"));
        assertTrue(text.contains("/Type /Catalog"));
        assertTrue(text.contains("/Type /Page"));
        assertTrue(text.endsWith("%%EOF\n"));

        int startxrefIndex = text.lastIndexOf("startxref");
        assertTrue(startxrefIndex > 0);
    }

    @Test
    void paginatesLongReports() {
        List<String> lines = new java.util.ArrayList<>();
        for (int i = 0; i < 200; i++) {
            lines.add("Line " + i + " of the generated report");
        }
        String text = new String(PdfReportWriter.write(lines), StandardCharsets.US_ASCII);
        int pageCount = text.split("/Type /Page ", -1).length - 1;
        assertTrue(pageCount >= 4, "Expected multiple pages, found " + pageCount);
        assertTrue(text.endsWith("%%EOF\n"));
    }
}
