package com.wateryes.sqllineage.application.ai;

import com.wateryes.sqllineage.domain.ai.model.ImportPreflightIssueLevelEnum;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.lineage.DialectDetector;
import com.wateryes.sqllineage.interfaces.rest.dto.ImportPreflightIssueVO;
import com.wateryes.sqllineage.interfaces.rest.dto.ImportPreflightVO;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 导入预检用例——批量导入前规则 + 方言检测
 */
@Service
public class ImportPreflightUseCase {

    private static final int PREVIEW_LINES = 50;
    private static final int MAX_CONTENT_CHARS = 512_000;
    private static final int LARGE_FILE_LINE_THRESHOLD = 5000;

    private final DialectDetector dialectDetector;

    public ImportPreflightUseCase(DialectDetector dialectDetector) {
        this.dialectDetector = dialectDetector;
    }

    /**
     * 执行导入预检
     *
     * @param fileName    文件名
     * @param content     SQL 内容（可为摘要）
     * @param strictMode  严格模式（有 ERROR 级问题时标记为不可推荐继续）
     * @return 预检结果
     */
    public ImportPreflightVO preflight(String fileName, String content, boolean strictMode) {
        if (!StringUtils.hasText(content) && !StringUtils.hasText(fileName)) {
            throw new BusinessException(BizCode.BAD_REQUEST, "文件名或内容不能均为空");
        }

        String safeContent = content != null ? content : "";
        List<ImportPreflightIssueVO> issues = new ArrayList<>();

        if (!StringUtils.hasText(safeContent.trim())) {
            issues.add(ImportPreflightIssueVO.builder()
                    .level(ImportPreflightIssueLevelEnum.WARN)
                    .message("文件内容为空，导入后可能无法产生有效分析")
                    .build());
        }

        if (safeContent.length() > MAX_CONTENT_CHARS) {
            issues.add(ImportPreflightIssueVO.builder()
                    .level(ImportPreflightIssueLevelEnum.WARN)
                    .message("文件过大（超过 " + MAX_CONTENT_CHARS + " 字符），建议拆分后分批导入")
                    .build());
        }

        int lineCount = countLines(safeContent);
        int estimatedStatements = estimateStatements(safeContent);
        if (lineCount > LARGE_FILE_LINE_THRESHOLD) {
            issues.add(ImportPreflightIssueVO.builder()
                    .level(ImportPreflightIssueLevelEnum.WARN)
                    .message("行数较多（" + lineCount + " 行），分析耗时可能较长")
                    .build());
        }

        String preview = extractPreview(safeContent);
        String dialectGuess = dialectDetector.detect(preview);
        if ("postgres".equals(dialectGuess) && preview.toUpperCase(Locale.ROOT).contains("DATE_FORMAT")) {
            issues.add(ImportPreflightIssueVO.builder()
                    .level(ImportPreflightIssueLevelEnum.INFO)
                    .message("方言特征不明显，将使用系统默认方言（postgres）解析")
                    .build());
        }

        if (preview.toUpperCase(Locale.ROOT).contains("DROP TABLE")
                || preview.toUpperCase(Locale.ROOT).contains("TRUNCATE")) {
            issues.add(ImportPreflightIssueVO.builder()
                    .level(ImportPreflightIssueLevelEnum.WARN)
                    .message("检测到 DDL 危险语句（DROP/TRUNCATE），请确认是否为预期脚本")
                    .build());
        }

        boolean hasError = issues.stream()
                .anyMatch(i -> i.getLevel() == ImportPreflightIssueLevelEnum.ERROR);
        String recommendation = buildRecommendation(issues, strictMode, hasError, fileName, safeContent);

        return ImportPreflightVO.builder()
                .dialectGuess(dialectGuess)
                .estimatedStatements(estimatedStatements)
                .recommendation(recommendation)
                .issues(issues)
                .build();
    }

    private String buildRecommendation(List<ImportPreflightIssueVO> issues,
                                       boolean strictMode,
                                       boolean hasError,
                                       String fileName,
                                       String content) {
        if (strictMode && hasError) {
            return "严格模式下存在错误级问题，建议修复后再导入";
        }
        if (issues.isEmpty()) {
            String hashHint = content.length() > 0
                    ? "（内容摘要 hash=" + DigestUtils.md5DigestAsHex(content.getBytes(StandardCharsets.UTF_8)).substring(0, 8) + "）"
                    : "";
            return "预检通过，可继续导入" + (fileName != null ? "：" + fileName : "") + hashHint;
        }
        long warnCount = issues.stream()
                .filter(i -> i.getLevel() == ImportPreflightIssueLevelEnum.WARN).count();
        if (warnCount > 0) {
            return "存在 " + warnCount + " 条警告，可继续导入但建议先确认";
        }
        return "存在提示信息，可继续导入";
    }

    private int countLines(String content) {
        if (!StringUtils.hasText(content)) {
            return 0;
        }
        return content.split("\n", -1).length;
    }

    private int estimateStatements(String content) {
        if (!StringUtils.hasText(content)) {
            return 0;
        }
        String[] parts = content.split(";");
        int count = 0;
        for (String part : parts) {
            if (StringUtils.hasText(part.trim())) {
                count++;
            }
        }
        return Math.max(count, 1);
    }

    private String extractPreview(String content) {
        if (!StringUtils.hasText(content)) {
            return "";
        }
        String[] lines = content.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        int limit = Math.min(lines.length, PREVIEW_LINES);
        for (int i = 0; i < limit; i++) {
            sb.append(lines[i]).append('\n');
        }
        return sb.toString();
    }
}
