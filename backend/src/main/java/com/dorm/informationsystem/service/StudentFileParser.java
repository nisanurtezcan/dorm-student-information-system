package com.dorm.informationsystem.service;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.*;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;

@Component
public class StudentFileParser {

    public record ParsedRow(int rowNumber, Map<String, String> values) {}
    private record RawRow(int number, List<String> cells) {}

    private static final List<String> REQUIRED = List.of("firstName", "lastName", "email");
    private static final Map<String, String> ALIASES = new HashMap<>();

    static {
        alias("firstName", "firstname", "name", "ad", "isim");
        alias("lastName", "lastname", "surname", "soyad", "soyadi");
        alias("email", "email", "mail", "eposta", "epostaadresi");
        alias("phone", "phone", "telefon", "tel", "telno", "telefonno", "gsm");
        alias("address", "address", "adres");
        alias("studentNo", "studentno", "studentnumber", "ogrencino", "ogrencinumarasi");
        alias("gender", "gender", "cinsiyet", "sex");
    }

    private static void alias(String field, String... names) {
        for (String n : names) ALIASES.put(n, field);
    }

    /** "First Name", "ÖĞRENCİ NO", "e-posta" -> "firstname", "ogrencino", "eposta" */
    public static String normalize(String s) {
        String n = Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toLowerCase(Locale.ROOT).replace('ı', 'i').replaceAll("[^a-z0-9]", "");
    }

    public List<ParsedRow> parse(MultipartFile file) {
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        try {
            List<RawRow> table;
            if (name.endsWith(".csv")) {
                table = readCsv(file.getBytes());
            } else if (name.endsWith(".xlsx")) {
                table = readXlsx(file.getInputStream());
            } else {
                throw new IllegalArgumentException("Only .csv or .xlsx files can be uploaded.");
            }
            return mapTable(table);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("The file could not be read: " + e.getMessage());
        }
    }

    private List<RawRow> readCsv(byte[] bytes) throws Exception {
        String text = new String(bytes, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) text = text.substring(1); // BOM temizle
        if (text.contains("\uFFFD")) {
            throw new IllegalArgumentException(
                    "The file is not UTF-8. In Excel, use 'Save As > CSV UTF-8'.");
        }
        // Excel in some languages saves CSV with semicolons, so the separator is detected
        String firstLine = text.lines().findFirst().orElse("");
        int semicolons = 0;
        int commas = 0;
        for (char c : firstLine.toCharArray()) {
            if (c == ';') semicolons++;
            if (c == ',') commas++;
        }
        char delimiter = semicolons > commas ? ';' : ',';

        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setDelimiter(delimiter).setIgnoreEmptyLines(true).setTrim(true).build();

        List<RawRow> out = new ArrayList<>();
        try (CSVParser parser = CSVParser.parse(text, format)) {
            for (CSVRecord r : parser) {
                out.add(new RawRow((int) r.getRecordNumber(), r.toList()));
            }
        }
        return out;
    }

    private List<RawRow> readXlsx(InputStream in) throws Exception {
        try (Workbook wb = WorkbookFactory.create(in)) {
            Sheet sheet = wb.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();
            List<RawRow> out = new ArrayList<>();
            for (Row row : sheet) {
                int last = row.getLastCellNum();
                if (last < 0) continue;
                List<String> cells = new ArrayList<>();
                for (int i = 0; i < last; i++) {
                    Cell c = row.getCell(i);
                    cells.add(c == null ? "" : formatter.formatCellValue(c).trim());
                }
                out.add(new RawRow(row.getRowNum() + 1, cells));
            }
            return out;
        }
    }

    private List<ParsedRow> mapTable(List<RawRow> table) {
        if (table.isEmpty()) throw new IllegalArgumentException("The file is empty.");

        List<String> header = table.get(0).cells();
        Map<Integer, String> colToField = new HashMap<>();
        for (int i = 0; i < header.size(); i++) {
            String field = ALIASES.get(normalize(header.get(i)));
            if (field != null) colToField.put(i, field);
        }

        Set<String> found = new HashSet<>(colToField.values());
        List<String> missing = new ArrayList<>();
        for (String r : REQUIRED) {
            if (!found.contains(r)) missing.add(r);
        }
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("Required column missing: " + missing
                    + ". The first row must be the header (e.g. first_name, last_name, email, phone, address, student_no, gender).");
        }

        List<ParsedRow> rows = new ArrayList<>();
        for (int r = 1; r < table.size(); r++) {
            RawRow raw = table.get(r);
            Map<String, String> values = new HashMap<>();
            boolean allBlank = true;
            for (Map.Entry<Integer, String> e : colToField.entrySet()) {
                String v = e.getKey() < raw.cells().size() ? raw.cells().get(e.getKey()).trim() : "";
                if (!v.isEmpty()) allBlank = false;
                values.put(e.getValue(), v);
            }
            if (!allBlank) rows.add(new ParsedRow(raw.number(), values));
        }
        return rows;
    }
}