package com.winitech.wJira.infrastructure.migration;

import com.winitech.wJira.domain.migration.MigrationCommand;
import com.winitech.wJira.domain.migration.MigrationField;
import com.winitech.wJira.domain.migration.MigrationSheet;
import com.winitech.wJira.domain.migration.MigrationWorkbookWriter;
import com.winitech.wJira.domain.project.ProjectTemplateDefinition;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataValidation;
import org.apache.poi.ss.usermodel.DataValidationHelper;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 이관 양식과 결과 리포트 엑셀. 데이터 시트는 셀 서식을 텍스트로 둬서 엑셀이 ID·날짜를 바꾸지 않게 한다.
 * 오류 행 파일은 원본 열을 앞에 그대로 두어 고친 뒤 다시 올릴 수 있다(뒤쪽 원본 행·사유 열은 업로드 때 무시된다).
 */
@Component
public class MigrationWorkbookWriterImpl implements MigrationWorkbookWriter {

    private static final int DROPDOWN_ROWS = 5001;

    @Override
    public byte[] writeTemplate(MigrationSheet sheet) {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Styles styles = new Styles(workbook);
            List<MigrationField> fields = sheet.fields();

            Sheet data = workbook.createSheet(sheet.getLabel());
            writeHeader(data, styles, fields.stream().map(MigrationField::headerText).toList(), fields.stream().map(MigrationField::isRequired).toList());
            for (int column = 0; column < fields.size(); column++) {
                data.setDefaultColumnStyle(column, styles.text);
                data.setColumnWidth(column, width(fields.get(column)));
            }
            data.createFreezePane(0, 1);
            addDropdowns(data, fields);

            Sheet example = workbook.createSheet("작성 예시");
            writeHeader(example, styles, fields.stream().map(MigrationField::headerText).toList(), fields.stream().map(MigrationField::isRequired).toList());
            Row exampleRow = example.createRow(1);
            for (int column = 0; column < fields.size(); column++) {
                exampleRow.createCell(column).setCellValue(fields.get(column).getExample());
                example.setColumnWidth(column, width(fields.get(column)));
            }

            Sheet guide = workbook.createSheet("열 정의");
            writeHeader(guide, styles, List.of("열", "필수", "규칙"), List.of(false, false, false));
            for (int i = 0; i < fields.size(); i++) {
                Row row = guide.createRow(i + 1);
                row.createCell(0).setCellValue(fields.get(i).getLabel());
                row.createCell(1).setCellValue(fields.get(i).isRequired() ? "●" : "");
                row.createCell(2).setCellValue(fields.get(i).getGuide());
            }
            Row note = guide.createRow(fields.size() + 2);
            note.createCell(0).setCellValue("첫 시트의 머리글 아래부터 읽습니다. 파일당 5,000행·10MB까지, xlsx·csv를 받습니다.");
            guide.setColumnWidth(0, 20 * 256);
            guide.setColumnWidth(1, 6 * 256);
            guide.setColumnWidth(2, 90 * 256);

            Sheet codes = workbook.createSheet("코드 값");
            writeHeader(codes, styles, List.of("열", "값", "설명"), List.of(false, false, false));
            int rowIndex = 1;
            for (Map.Entry<String, String> code : codeValues(sheet).entrySet()) {
                Row row = codes.createRow(rowIndex++);
                row.createCell(0).setCellValue(sheet == MigrationSheet.PROJECT ? MigrationField.TEMPLATE.getLabel() : MigrationField.ROLE.getLabel());
                row.createCell(1).setCellValue(code.getKey());
                row.createCell(2).setCellValue(code.getValue());
            }
            codes.setColumnWidth(0, 14 * 256);
            codes.setColumnWidth(1, 14 * 256);
            codes.setColumnWidth(2, 70 * 256);
            return toBytes(workbook);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public byte[] writeReport(MigrationCommand.ReportType type, List<ReportLine> lines) {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Styles styles = new Styles(workbook);
            boolean errorOnly = type == MigrationCommand.ReportType.ERROR;
            for (MigrationSheet sheet : MigrationSheet.values()) {
                List<ReportLine> sheetLines = lines.stream().filter(line -> line.row().getSheet() == sheet).toList();
                if (sheetLines.isEmpty()) {
                    continue;
                }
                List<MigrationField> fields = sheet.fields();
                List<String> headers = new ArrayList<>();
                List<Boolean> required = new ArrayList<>();
                if (!errorOnly) {
                    headers.add("원본 행");
                    required.add(false);
                }
                fields.forEach(field -> {
                    headers.add(field.headerText());
                    required.add(field.isRequired());
                });
                if (errorOnly) {
                    headers.add("원본 행");
                    required.add(false);
                } else {
                    headers.add("처리 결과");
                    required.add(false);
                }
                headers.add("사유");
                required.add(false);

                Sheet out = workbook.createSheet(sheet.getLabel());
                writeHeader(out, styles, headers, required);
                int rowIndex = 1;
                for (ReportLine line : sheetLines) {
                    Row row = out.createRow(rowIndex++);
                    int column = 0;
                    if (!errorOnly) {
                        row.createCell(column++).setCellValue(line.row().getRowNo());
                    }
                    for (MigrationField field : fields) {
                        row.createCell(column).setCellStyle(styles.text);
                        row.getCell(column++).setCellValue(line.row().value(field));
                    }
                    if (errorOnly) {
                        row.createCell(column++).setCellValue(line.row().getRowNo());
                    } else {
                        row.createCell(column++).setCellValue(line.result());
                    }
                    row.createCell(column).setCellValue(line.reason() == null ? "" : line.reason());
                }
                for (int column = 0; column < headers.size(); column++) {
                    out.setColumnWidth(column, column == headers.size() - 1 ? 70 * 256 : 16 * 256);
                }
                out.createFreezePane(0, 1);
            }
            if (workbook.getNumberOfSheets() == 0) {
                workbook.createSheet("결과");
            }
            return toBytes(workbook);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ───────────────────────── 공통 ─────────────────────────

    private static Map<String, String> codeValues(MigrationSheet sheet) {
        Map<String, String> values = new LinkedHashMap<>();
        if (sheet == MigrationSheet.PROJECT) {
            Arrays.stream(ProjectTemplateDefinition.values())
                    .forEach(definition -> values.put(definition.getDisplayName(), definition.getDescription()));
        } else {
            values.put(ProjectMember.Role.ADMIN.getDescription(), "멤버·워크플로·보드 설정과 이슈 삭제까지 한다");
            values.put(ProjectMember.Role.MEMBER.getDescription(), "이슈를 만들고 고친다");
            values.put(ProjectMember.Role.VIEWER.getDescription(), "보기만 한다. 프로젝트 리드는 뷰어가 될 수 없다");
        }
        return values;
    }

    /** 템플릿·역할 열에 목록 선택을 건다(직접 입력한 값도 서버가 다시 검증한다) */
    private static void addDropdowns(Sheet sheet, List<MigrationField> fields) {
        DataValidationHelper helper = sheet.getDataValidationHelper();
        for (int column = 0; column < fields.size(); column++) {
            MigrationField field = fields.get(column);
            String[] options = field == MigrationField.TEMPLATE
                    ? Arrays.stream(ProjectTemplateDefinition.values()).map(ProjectTemplateDefinition::getDisplayName).toArray(String[]::new)
                    : field == MigrationField.ROLE
                    ? Arrays.stream(ProjectMember.Role.values()).map(ProjectMember.Role::getDescription).toArray(String[]::new)
                    : null;
            if (options == null) {
                continue;
            }
            DataValidation validation = helper.createValidation(helper.createExplicitListConstraint(options),
                    new CellRangeAddressList(1, DROPDOWN_ROWS - 1, column, column));
            validation.setShowErrorBox(false);
            sheet.addValidationData(validation);
        }
    }

    private static void writeHeader(Sheet sheet, Styles styles, List<String> headers, List<Boolean> required) {
        Row row = sheet.createRow(0);
        for (int column = 0; column < headers.size(); column++) {
            row.createCell(column).setCellValue(headers.get(column));
            row.getCell(column).setCellStyle(required.get(column) ? styles.requiredHeader : styles.header);
        }
    }

    private static int width(MigrationField field) {
        return (field == MigrationField.DESCRIPTION ? 40 : field == MigrationField.PROJECT_NAME ? 24 : 16) * 256;
    }

    private static byte[] toBytes(XSSFWorkbook workbook) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        workbook.write(out);
        return out.toByteArray();
    }

    private static class Styles {
        final CellStyle header;
        final CellStyle requiredHeader;
        final CellStyle text;

        Styles(XSSFWorkbook workbook) {
            Font bold = workbook.createFont();
            bold.setBold(true);
            header = headerStyle(workbook, bold, IndexedColors.GREY_25_PERCENT);
            requiredHeader = headerStyle(workbook, bold, IndexedColors.LIGHT_YELLOW);
            text = workbook.createCellStyle();
            text.setDataFormat(workbook.createDataFormat().getFormat("@"));
        }

        private static CellStyle headerStyle(XSSFWorkbook workbook, Font font, IndexedColors color) {
            CellStyle style = workbook.createCellStyle();
            style.setFont(font);
            style.setFillForegroundColor(color.getIndex());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            style.setBorderBottom(BorderStyle.THIN);
            return style;
        }
    }
}
