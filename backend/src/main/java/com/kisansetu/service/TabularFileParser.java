package com.kisansetu.service;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Parses official CSV and XLSX spreadsheets without external heavy library dependencies.
 */
public final class TabularFileParser {

    private TabularFileParser() {}

    public static List<List<String>> parseTable(InputStream is, String filename) throws Exception {
        List<List<String>> rows = new ArrayList<>();
        streamTable(is, filename, rows::add);
        return rows;
    }

    public static void streamTable(InputStream is, String filename, java.util.function.Consumer<List<String>> rowConsumer) throws Exception {
        String lower = filename != null ? filename.toLowerCase(Locale.ROOT) : ".csv";
        if (lower.endsWith(".xlsx")) {
            for (List<String> row : parseXlsx(is)) {
                rowConsumer.accept(row);
            }
            return;
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            boolean first = true;
            while ((line = reader.readLine()) != null) {
                if (first) {
                    first = false;
                    if (!line.isEmpty() && line.charAt(0) == '\uFEFF') {
                        line = line.substring(1);
                    }
                }
                if (line.trim().isEmpty()) continue;
                rowConsumer.accept(parseCsvLine(line));
            }
        }
    }

    public static List<List<String>> parseCsv(InputStream is) throws Exception {
        List<List<String>> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            boolean first = true;
            while ((line = reader.readLine()) != null) {
                if (first) {
                    first = false;
                    if (!line.isEmpty() && line.charAt(0) == '\uFEFF') {
                        line = line.substring(1);
                    }
                }
                if (line.trim().isEmpty()) continue;
                rows.add(parseCsvLine(line));
            }
        }
        return rows;
    }

    public static List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    sb.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (ch == ',' && !inQuotes) {
                fields.add(sb.toString().trim());
                sb.setLength(0);
            } else {
                sb.append(ch);
            }
        }
        fields.add(sb.toString().trim());
        return fields;
    }

    public static List<List<String>> parseXlsx(InputStream is) throws Exception {
        byte[] sharedStringsXml = null;
        byte[] sheet1Xml = null;
        try (ZipInputStream zis = new ZipInputStream(is)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                if ("xl/sharedStrings.xml".equals(name)) {
                    sharedStringsXml = readEntryBytes(zis);
                } else if ("xl/worksheets/sheet1.xml".equals(name) || (sheet1Xml == null && name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml"))) {
                    sheet1Xml = readEntryBytes(zis);
                }
            }
        }
        if (sheet1Xml == null) {
            throw new IllegalArgumentException("Uploaded XLSX does not contain a worksheet.");
        }

        List<String> sharedStrings = new ArrayList<>();
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        if (sharedStringsXml != null) {
            Document ssDoc = dbf.newDocumentBuilder().parse(new ByteArrayInputStream(sharedStringsXml));
            NodeList siList = ssDoc.getElementsByTagName("si");
            for (int i = 0; i < siList.getLength(); i++) {
                sharedStrings.add(siList.item(i).getTextContent() != null ? siList.item(i).getTextContent().trim() : "");
            }
        }

        List<List<String>> rows = new ArrayList<>();
        Document doc = dbf.newDocumentBuilder().parse(new ByteArrayInputStream(sheet1Xml));
        NodeList rowNodes = doc.getElementsByTagName("row");
        for (int r = 0; r < rowNodes.getLength(); r++) {
            Element rowEl = (Element) rowNodes.item(r);
            NodeList cells = rowEl.getElementsByTagName("c");
            Map<Integer, String> rowMap = new TreeMap<>();
            int maxCol = -1;
            int seqCol = 0;
            for (int c = 0; c < cells.getLength(); c++) {
                Element cell = (Element) cells.item(c);
                String ref = cell.getAttribute("r");
                int colIdx = (ref != null && !ref.isEmpty()) ? colRefToIndex(ref) : seqCol;
                seqCol = colIdx + 1;
                maxCol = Math.max(maxCol, colIdx);
                String type = cell.getAttribute("t");
                String val = "";
                NodeList vNodes = cell.getElementsByTagName("v");
                if (vNodes.getLength() > 0 && vNodes.item(0).getTextContent() != null) {
                    val = vNodes.item(0).getTextContent().trim();
                    if ("s".equals(type)) {
                        try {
                            int idx = Integer.parseInt(val);
                            val = (idx >= 0 && idx < sharedStrings.size()) ? sharedStrings.get(idx) : val;
                        } catch (NumberFormatException ignored) {}
                    }
                } else if ("inlineStr".equals(type)) {
                    val = cell.getTextContent() != null ? cell.getTextContent().trim() : "";
                }
                rowMap.put(colIdx, val);
            }
            if (maxCol >= 0) {
                List<String> outRow = new ArrayList<>(maxCol + 1);
                for (int i = 0; i <= maxCol; i++) {
                    outRow.add(rowMap.getOrDefault(i, ""));
                }
                boolean anyNonBlank = outRow.stream().anyMatch(s -> s != null && !s.trim().isEmpty());
                if (anyNonBlank) rows.add(outRow);
            }
        }
        return rows;
    }

    private static int colRefToIndex(String cellRef) {
        int col = 0;
        for (int i = 0; i < cellRef.length(); i++) {
            char ch = Character.toUpperCase(cellRef.charAt(i));
            if (ch >= 'A' && ch <= 'Z') {
                col = col * 26 + (ch - 'A' + 1);
            } else {
                break;
            }
        }
        return Math.max(0, col - 1);
    }

    private static byte[] readEntryBytes(InputStream is) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = is.read(buf)) >= 0) {
            baos.write(buf, 0, n);
        }
        return baos.toByteArray();
    }
}

