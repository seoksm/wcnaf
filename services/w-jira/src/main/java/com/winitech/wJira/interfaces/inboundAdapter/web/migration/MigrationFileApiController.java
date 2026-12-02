package com.winitech.wJira.interfaces.inboundAdapter.web.migration;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.library.WiniFile;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.migration.MigrationFacade;
import com.winitech.wJira.domain.migration.MigrationCommand;
import com.winitech.wJira.domain.migration.MigrationInfo;
import com.winitech.wJira.domain.migration.MigrationRun;
import com.winitech.wJira.domain.migration.MigrationSheet;
import com.winitech.wJira.interfaces.inboundAdapter.spec.MigrationRunDetailResponseDto;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.UUID;

/**
 * 기준정보 이관 파일 업로드·내려받기(SCR-ADM-02 3·5·7번, 화면 B 1번).
 * multipart와 파일 응답은 openapi-generator 파이프라인을 쓰지 않으므로 apiSpec.yaml 밖에서 직접 작성한다
 * (smart-asset TangibleAssetExcelApiController와 같은 방식). 액션은 시스템서비스 V6에 등록되어 있다.
 */
@Api(tags = "Migration")
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
@RequestMapping("/api/v1/w-jira/migration")
public class MigrationFileApiController {

    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final MigrationFacade migrationFacade;

    @ApiOperation(value = "이관 양식 내려받기 (sheet=PROJECT·MEMBER)")
    @GetMapping("/template")
    public void downloadTemplate(@RequestParam("sheet") String sheet, HttpServletRequest req, HttpServletResponse res) {
        write(migrationFacade.getTemplate(toEnum(MigrationSheet.class, sheet, "양식 종류")), req, res);
    }

    @ApiOperation(value = "이관 파일 업로드 + 사전 검증 (DB에는 검증 결과만 남긴다)")
    @PostMapping("/validate")
    public CommonResponse<MigrationRunDetailResponseDto> validate(
            @RequestParam("mode") String mode,
            @RequestParam(value = "projectFile", required = false) MultipartFile projectFile,
            @RequestParam(value = "memberFile", required = false) MultipartFile memberFile) {
        MigrationInfo.Run run = migrationFacade.validate(MigrationCommand.ValidateCommand.builder()
                .mode(toEnum(MigrationRun.Mode.class, mode, "처리 방식"))
                .projectFile(toSource(projectFile))
                .memberFile(toSource(memberFile))
                .build());
        return CommonResponse.success(MigrationDtoMapper.INSTANCE.toDetailResponseDto(run));
    }

    @ApiOperation(value = "결과 리포트(type=RESULT)·오류 행(type=ERROR) 내려받기")
    @GetMapping("/run/{runId}/report")
    public void downloadReport(@PathVariable("runId") UUID runId,
                               @RequestParam(value = "type", defaultValue = "RESULT") String type,
                               HttpServletRequest req, HttpServletResponse res) {
        write(migrationFacade.getReport(runId, toEnum(MigrationCommand.ReportType.class, type, "리포트 종류")), req, res);
    }

    private static MigrationCommand.SourceFile toSource(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        try {
            return MigrationCommand.SourceFile.builder()
                    .fileName(file.getOriginalFilename())
                    .content(file.getBytes())
                    .build();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void write(MigrationInfo.FileContent file, HttpServletRequest req, HttpServletResponse res) {
        WiniFile.setDisposition(file.getFileName(), req, res);
        res.setContentType(XLSX);
        res.setContentLength(file.getContent().length);
        try {
            res.getOutputStream().write(file.getContent());
            res.flushBuffer();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static <E extends Enum<E>> E toEnum(Class<E> type, String value, String label) {
        if (value == null || value.isBlank()) {
            throw new InvalidParamException(label + "을(를) 고르세요.");
        }
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidParamException(label + " 값이 올바르지 않습니다(" + value + ").");
        }
    }
}
