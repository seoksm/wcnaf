package com.winitech.wJira.infrastructure.migration;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.migration.MigrationCommand;
import com.winitech.wJira.domain.migration.MigrationField;
import com.winitech.wJira.domain.migration.MigrationRow;
import com.winitech.wJira.domain.migration.MigrationSheet;
import com.winitech.wJira.domain.migration.MigrationWorkbookWriter;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** ADM-02 이관 파일 읽기 - 양식(xlsx)·엑셀 저장 csv(MS949)·오류 행 파일을 다시 올리는 경우 */
class MigrationFileReaderImplTest {

    private final MigrationFileReaderImpl reader = new MigrationFileReaderImpl();
    private final MigrationWorkbookWriterImpl writer = new MigrationWorkbookWriterImpl();

    @Test
    void 양식에_채운_행을_읽고_날짜_숫자_셀은_문자열로_바꾼다() throws IOException {
        byte[] filled;
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(writer.writeTemplate(MigrationSheet.MEMBER)))) {
            assertThat(workbook.getSheetName(0)).isEqualTo("프로젝트 멤버");
            assertThat(workbook.getSheetName(3)).isEqualTo("코드 값");
            Sheet sheet = workbook.getSheetAt(0);
            CellStyle dateStyle = workbook.createCellStyle();
            dateStyle.setDataFormat(workbook.createDataFormat().getFormat("yyyy-mm-dd"));
            Row row = sheet.createRow(1);
            row.createCell(0).setCellValue("ERP");
            row.createCell(1).setCellValue("kim.cs");
            row.createCell(2).setCellValue("멤버");
            row.createCell(3).setCellValue(java.sql.Date.valueOf(LocalDate.of(2026, 1, 2)));
            row.getCell(3).setCellStyle(dateStyle);
            row.createCell(4).setCellValue("2026-06-30");
            row.createCell(5).setCellValue(50.0);
            sheet.createRow(2);
            Row third = sheet.createRow(3);
            third.createCell(0).setCellValue("WMS");
            third.createCell(1).setCellValue(" hong.gd ");
            third.createCell(2).setCellValue("관리자");
            filled = toBytes(workbook);
        }

        List<MigrationRow> rows = reader.read(source("멤버.xlsx", filled), MigrationSheet.MEMBER);

        assertThat(rows).extracting(MigrationRow::getRowNo).containsExactly(2, 4);
        assertThat(rows.get(0).getValues()).containsEntry(MigrationField.ALLOCATION_START, "2026-01-02")
                .containsEntry(MigrationField.ALLOCATION_END, "2026-06-30")
                .containsEntry(MigrationField.ALLOCATION_RATE, "50");
        assertThat(rows.get(1).value(MigrationField.USER_ID)).isEqualTo("hong.gd");
        assertThat(rows.get(1).value(MigrationField.ALLOCATION_RATE)).isEmpty();
    }

    @Test
    void 엑셀에서_저장한_MS949_csv의_따옴표와_줄바꿈을_읽는다() {
        String csv = "프로젝트 키*,이름*,리드(사용자 ID)*,설명\r\n"
                + "ERP,\"전사 ERP, 2단계\",hong.gd,\"첫 줄\n둘째 줄\"\r\n"
                + ",,,\r\n"
                + "WMS,물류,kim.cs,\r\n";

        List<MigrationRow> rows = reader.read(source("project.CSV", csv.getBytes(Charset.forName("x-windows-949"))), MigrationSheet.PROJECT);

        assertThat(rows).extracting(MigrationRow::getRowNo).containsExactly(2, 5);
        assertThat(rows.get(0).value(MigrationField.PROJECT_NAME)).isEqualTo("전사 ERP, 2단계");
        assertThat(rows.get(0).value(MigrationField.DESCRIPTION)).isEqualTo("첫 줄\n둘째 줄");
        assertThat(rows.get(1).value(MigrationField.LEAD)).isEqualTo("kim.cs");
    }

    @Test
    void BOM이_있는_UTF8_csv도_읽는다() {
        byte[] body = "키,이름,리드\nERP,전사 ERP,hong.gd\n".getBytes(StandardCharsets.UTF_8);
        byte[] withBom = new byte[body.length + 3];
        withBom[0] = (byte) 0xEF;
        withBom[1] = (byte) 0xBB;
        withBom[2] = (byte) 0xBF;
        System.arraycopy(body, 0, withBom, 3, body.length);

        List<MigrationRow> rows = reader.read(source("p.csv", withBom), MigrationSheet.PROJECT);

        assertThat(rows).singleElement().satisfies(row -> assertThat(row.value(MigrationField.PROJECT_NAME)).isEqualTo("전사 ERP"));
    }

    @Test
    void 필수_열이_없거나_형식이_다르면_업로드를_거부한다() {
        byte[] projectCsv = "프로젝트 키,이름,리드\nERP,전사 ERP,hong.gd\n".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> reader.read(source("m.csv", projectCsv), MigrationSheet.MEMBER))
                .isInstanceOf(InvalidParamException.class)
                .hasMessage("프로젝트 멤버 파일에 필수 열(사용자 ID, 역할)이 없습니다. 양식을 내려받아 쓰세요.");
        assertThatThrownBy(() -> reader.read(source("p.xls", projectCsv), MigrationSheet.PROJECT))
                .hasMessage("프로젝트 파일은 xlsx·csv만 올릴 수 있습니다.");
        assertThatThrownBy(() -> reader.read(source("p.xlsx", projectCsv), MigrationSheet.PROJECT))
                .hasMessageStartingWith("프로젝트 파일을 읽을 수 없습니다.");
        assertThatThrownBy(() -> reader.read(source("p.csv", "프로젝트 키,이름,리드\n".getBytes(StandardCharsets.UTF_8)), MigrationSheet.PROJECT))
                .hasMessage("프로젝트 파일에 데이터 행이 없습니다.");
    }

    @Test
    void 오류_행_파일은_고친_뒤_그대로_다시_올릴_수_있다() {
        Map<MigrationField, String> values = new EnumMap<>(MigrationField.class);
        values.put(MigrationField.PROJECT_KEY, "ERP");
        values.put(MigrationField.PROJECT_NAME, "전사 ERP");
        values.put(MigrationField.LEAD, "kim.cs2");
        MigrationRow row = new MigrationRow(MigrationSheet.PROJECT, 17, values);
        byte[] report = writer.writeReport(MigrationCommand.ReportType.ERROR,
                List.of(new MigrationWorkbookWriter.ReportLine(row, "오류", "리드(사용자 ID): 사용자 사본에 없는 사용자입니다.")));

        List<MigrationRow> reread = reader.read(source("오류 행.xlsx", report), MigrationSheet.PROJECT);

        assertThat(reread).singleElement().satisfies(again -> {
            assertThat(again.value(MigrationField.PROJECT_KEY)).isEqualTo("ERP");
            assertThat(again.value(MigrationField.LEAD)).isEqualTo("kim.cs2");
        });
    }

    private static MigrationCommand.SourceFile source(String name, byte[] content) {
        return MigrationCommand.SourceFile.builder().fileName(name).content(content).build();
    }

    private static byte[] toBytes(XSSFWorkbook workbook) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        workbook.write(out);
        return out.toByteArray();
    }
}
