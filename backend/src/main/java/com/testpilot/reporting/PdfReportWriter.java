package com.testpilot.reporting;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal, dependency-free PDF writer used to emit plain-text test reports.
 * It produces a valid multi-page PDF 1.4 document with Helvetica text.
 */
public final class PdfReportWriter {

    private static final int LINES_PER_PAGE = 58;
    private static final int MAX_LINE_LENGTH = 110;

    private PdfReportWriter() {
    }

    public static byte[] write(List<String> lines) {
        List<String> normalized = new ArrayList<>();
        for (String line : lines) {
            normalized.addAll(wrap(line == null ? "" : line));
        }
        int pageCount = Math.max(1, (normalized.size() + LINES_PER_PAGE - 1) / LINES_PER_PAGE);

        List<String> pageContents = new ArrayList<>();
        for (int page = 0; page < pageCount; page++) {
            int start = page * LINES_PER_PAGE;
            int end = Math.min(start + LINES_PER_PAGE, normalized.size());
            StringBuilder content = new StringBuilder();
            content.append("BT\n/F1 9 Tf\n40 752 Td\n12 TL\n");
            for (int i = start; i < end; i++) {
                content.append('(').append(escape(normalized.get(i))).append(") Tj\nT*\n");
            }
            content.append("ET\n");
            pageContents.add(content.toString());
        }

        int firstPageObj = 4;
        StringBuilder kids = new StringBuilder();
        for (int page = 0; page < pageCount; page++) {
            kids.append(firstPageObj + page * 2).append(" 0 R ");
        }

        List<String> objects = new ArrayList<>();
        objects.add("<< /Type /Catalog /Pages 2 0 R >>");
        objects.add("<< /Type /Pages /Kids [" + kids.toString().trim() + "] /Count " + pageCount + " >>");
        objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>");

        for (int page = 0; page < pageCount; page++) {
            int pageObj = firstPageObj + page * 2;
            int contentObj = pageObj + 1;
            objects.add("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] "
                    + "/Resources << /Font << /F1 3 0 R >> >> /Contents " + contentObj + " 0 R >>");
            byte[] contentBytes = pageContents.get(page).getBytes(StandardCharsets.US_ASCII);
            objects.add("<< /Length " + contentBytes.length + " >>\nstream\n"
                    + pageContents.get(page) + "endstream");
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        List<Integer> offsets = new ArrayList<>();
        writeAscii(out, "%PDF-1.4\n");

        for (int i = 0; i < objects.size(); i++) {
            offsets.add(out.size());
            int objNumber = i + 1;
            writeAscii(out, objNumber + " 0 obj\n" + objects.get(i) + "\nendobj\n");
        }

        int xrefOffset = out.size();
        int objectCount = objects.size();
        StringBuilder xref = new StringBuilder();
        xref.append("xref\n0 ").append(objectCount + 1).append("\n");
        xref.append("0000000000 65535 f \n");
        for (Integer offset : offsets) {
            xref.append(String.format("%010d 00000 n \n", offset));
        }
        xref.append("trailer\n<< /Size ").append(objectCount + 1)
                .append(" /Root 1 0 R >>\nstartxref\n")
                .append(xrefOffset).append("\n%%EOF\n");
        writeAscii(out, xref.toString());

        return out.toByteArray();
    }

    private static List<String> wrap(String line) {
        List<String> result = new ArrayList<>();
        if (line.length() <= MAX_LINE_LENGTH) {
            result.add(line);
            return result;
        }
        int index = 0;
        while (index < line.length()) {
            int end = Math.min(index + MAX_LINE_LENGTH, line.length());
            result.add(line.substring(index, end));
            index = end;
        }
        return result;
    }

    private static String escape(String value) {
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c > 126 || c < 32) {
                sb.append('?');
            } else if (c == '\\' || c == '(' || c == ')') {
                sb.append('\\').append(c);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static void writeAscii(ByteArrayOutputStream out, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.US_ASCII);
        out.write(bytes, 0, bytes.length);
    }
}
