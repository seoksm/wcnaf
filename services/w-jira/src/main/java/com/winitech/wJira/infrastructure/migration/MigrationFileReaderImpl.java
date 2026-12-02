package com.winitech.wJira.infrastructure.migration;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.migration.MigrationCommand;
import com.winitech.wJira.domain.migration.MigrationField;
import com.winitech.wJira.domain.migration.MigrationFileReader;
import com.winitech.wJira.domain.migration.MigrationRow;
import com.winitech.wJira.domain.migration.MigrationSheet;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * xlsx(첫 시트)와 csv를 읽는다. 머리글 행은 앞 10행 안에서 기준 열(프로젝트 키)이 있는 행으로 찾는다.
 * csv는 엑셀에서 저장한 그대로 받도록 UTF-8(BOM 포함)이 아니면 MS949로 읽는다.
 */
@Component
public class MigrationFileReaderImpl implements MigrationFileReader {

    private static final int HEADER_SEARCH_ROWS = 10;
    private static final Charset MS949 = Charset.forName("x-windows-949");

    @Override
    public List<MigrationRow> read(MigrationCommand.SourceFile file, MigrationSheet sheet) {
        String fileName = file.getFileName() == null ? "" : file.getFileName().toLowerCase(Locale.ROOT);
        List<Line> lines;
        if (fileName.endsWith(".xlsx")) {
            lines = readXlsx(file.getContent(), sheet);
        } else if (fileName.endsWith(".csv")) {
            lines = readCsv(file.getContent());
        } else {
            throw new InvalidParamException(sheet.getLabel() + " 파일은 xlsx·csv만 올릴 수 있습니다.");
        }
        return toRows(lines, sheet);
    }

    /** 파일의 한 줄. rowNo는 사용자가 엑셀·편집기에서 보는 행 번호 */
    private record Line(int rowNo, List<String> cells) {
        boolean isBlank() {
            return cells.stream().allMatch(String::isBlank);
        }

        String cell(int index) {
            return index < cells.size() ? cells.get(index) : "";
        }
    }

    // ───────────────────────── 머리글·행 ─────────────────────────

    private static List<MigrationRow> toRows(List<Line> lines, MigrationSheet sheet) {
        MigrationField keyField = sheet.fields().get(0);
        int headerIndex = -1;
        for (int i = 0; i < Math.min(HEADER_SEARCH_ROWS, lines.size()); i++) {
            if (lines.get(i).cells().stream().anyMatch(keyField::matchesHeader)) {
                headerIndex = i;
                break;
            }
        }
        if (headerIndex < 0) {
            throw new InvalidParamException(sheet.getLabel() + " 파일에서 머리글 행(" + keyField.getLabel()
                    + " 열)을 찾지 못했습니다. 양식을 내려받아 쓰세요.");
        }

        Map<Integer, MigrationField> columns = new LinkedHashMap<>();
        List<String> header = lines.get(headerIndex).cells();
        for (int column = 0; column < header.size(); column++) {
            for (MigrationField field : sheet.fields()) {
                if (field.matchesHeader(header.get(column)) && !columns.containsValue(field)) {
                    columns.put(column, field);
                    break;
                }
            }
        }
        List<String> missing = sheet.fields().stream()
                .filter(field -> field.isRequired() && !columns.containsValue(field))
                .map(MigrationField::getLabel)
                .collect(Collectors.toList());
        if (!missing.isEmpty()) {
            throw new InvalidParamException(sheet.getLabel() + " 파일에 필수 열(" + String.join(", ", missing)
                    + ")이 없습니다. 양식을 내려받아 쓰세요.");
        }

        List<MigrationRow> rows = new ArrayList<>();
        for (Line line : lines.subList(headerIndex + 1, lines.size())) {
            if (line.isBlank()) {
                continue;
            }
            if (rows.size() >= MAX_ROWS) {
                throw new InvalidParamException(sheet.getLabel() + " 파일은 " + String.format("%,d", MAX_ROWS)
                        + "행까지 올릴 수 있습니다. 나눠서 올리세요.");
            }
            Map<MigrationField, String> values = new EnumMap<>(MigrationField.class);
            columns.forEach((column, field) -> values.put(field, line.cell(column)));
            rows.add(new MigrationRow(sheet, line.rowNo(), values));
        }
        if (rows.isEmpty()) {
            throw new InvalidParamException(sheet.getLabel() + " 파일에 데이터 행이 없습니다.");
        }
        return rows;
    }

    // ───────────────────────── xlsx ─────────────────────────

    private static List<Line> readXlsx(byte[] content, MigrationSheet sheet) {
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(content))) {
            Sheet first = workbook.getSheetAt(0);
            List<Line> lines = new ArrayList<>();
            for (Row row : first) {
                List<String> cells = new ArrayList<>();
                for (int column = 0; column < Math.max(row.getLastCellNum(), 0); column++) {
                    cells.add(cellText(row.getCell(column)));
                }
                lines.add(new Line(row.getRowNum() + 1, cells));
            }
            return lines;
        } catch (IOException | RuntimeException e) {
            if (e instanceof InvalidParamException invalid) {
                throw invalid;
            }
            throw new InvalidParamException(sheet.getLabel() + " 파일을 읽을 수 없습니다. 암호가 걸렸거나 손상되지 않았는지 확인하세요.");
        }
    }

    /** 날짜 셀은 YYYY-MM-DD, 정수는 소수점 없이. 수식은 마지막 계산값을 쓴다 */
    private static String cellText(Cell cell) {
        if (cell == null) {
            return "";
        }
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
        switch (type) {
            case STRING:
                return cell.getStringCellValue().trim();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    return cell.getLocalDateTimeCellValue().toLocalDate().toString();
                }
                return BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            default:
                return "";
        }
    }

    // ───────────────────────── csv ─────────────────────────

    private static List<Line> readCsv(byte[] content) {
        String text = decode(content);
        List<Line> lines = new ArrayList<>();
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        int lineNo = 1;
        int recordStart = 1;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else if (c == '"') {
                    quoted = false;
                } else {
                    if (c == '\n') {
                        lineNo++;
                    }
                    cell.append(c);
                }
            } else if (c == '"' && cell.toString().isBlank()) {
                cell.setLength(0);
                quoted = true;
            } else if (c == ',') {
                cells.add(cell.toString().trim());
                cell.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                cells.add(cell.toString().trim());
                cell.setLength(0);
                lines.add(new Line(recordStart, cells));
                cells = new ArrayList<>();
                lineNo++;
                recordStart = lineNo;
            } else {
                cell.append(c);
            }
        }
        if (cell.length() > 0 || !cells.isEmpty()) {
            cells.add(cell.toString().trim());
            lines.add(new Line(recordStart, cells));
        }
        return lines;
    }

    private static String decode(byte[] content) {
        if (content.length >= 3 && (content[0] & 0xFF) == 0xEF && (content[1] & 0xFF) == 0xBB && (content[2] & 0xFF) == 0xBF) {
            return new String(content, 3, content.length - 3, StandardCharsets.UTF_8);
        }
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(content))
                    .toString();
        } catch (CharacterCodingException e) {
            return new String(content, MS949);
        }
    }
}
