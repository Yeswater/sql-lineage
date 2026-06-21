package com.wateryes.sqllineage.application.lineage;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelWriter;
import com.alibaba.excel.write.metadata.WriteSheet;
import com.wateryes.sqllineage.application.lineage.model.AuditReportSummaryData;
import com.wateryes.sqllineage.application.lineage.model.FieldLineageRowData;
import com.wateryes.sqllineage.application.lineage.model.TableLineageRowData;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import com.wateryes.sqllineage.infrastructure.util.ExcelCellSanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 审计报告导出服务
 * <p>
 * 根据分析记录 ID，查询血缘分析数据（分析记录、表节点、字段关系），
 * 使用 EasyExcel 生成包含三个 Sheet 的 XLSX 审计报告。
 *
 * @author wateryes
 */
@Service
public class AuditReportService {

    private static final Logger log = LoggerFactory.getLogger(AuditReportService.class);

    /** 分析记录 Mapper */
    @Autowired
    private LineageAnalysisMapper analysisMapper;

    /** 表节点 Mapper */
    @Autowired
    private LineageTableNodeMapper tableNodeMapper;

    /** 字段关系 Mapper */
    @Autowired
    private LineageRelationMapper relationMapper;

    /**
     * 生成审计报告 XLSX 字节数组
     *
     * @param analysisId 分析记录 ID
     * @return XLSX 文件的字节数组
     */
    public byte[] generateAuditReport(Long analysisId) {
        // 查询分析记录
        LineageAnalysisEntity analysis = analysisMapper.selectById(analysisId);
        if (analysis == null) {
            log.warn("审计报告导出失败，分析记录不存在: id={}", analysisId);
            throw new BusinessException(BizCode.NOT_FOUND, "分析记录不存在，id=" + analysisId);
        }

        // 查询表节点和字段关系
        List<LineageTableNodeEntity> nodes = tableNodeMapper.selectByAnalysisId(analysisId);
        List<LineageRelationEntity> relations = relationMapper.selectByAnalysisId(analysisId);

        log.info("生成审计报告: analysisId={}, 节点数={}, 关系数={}", analysisId, nodes.size(), relations.size());

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream(4096);

        try (ExcelWriter excelWriter = EasyExcel.write(outputStream).build()) {
            // Sheet 1：血缘摘要
            writeSummarySheet(excelWriter, analysis, nodes, relations);
            // Sheet 2：表级血缘
            writeTableLineageSheet(excelWriter, nodes);
            // Sheet 3：字段级血缘
            writeFieldLineageSheet(excelWriter, relations);
        }

        return outputStream.toByteArray();
    }

    /**
     * 写入血缘摘要 Sheet
     */
    private void writeSummarySheet(ExcelWriter excelWriter, LineageAnalysisEntity analysis,
                                   List<LineageTableNodeEntity> nodes,
                                   List<LineageRelationEntity> relations) {
        WriteSheet writeSheet = EasyExcel.writerSheet(0, "血缘摘要")
                .head(AuditReportSummaryData.class)
                .build();

        List<AuditReportSummaryData> dataList = new ArrayList<>();

        // 分析时间
        String analysisTime = analysis.getCreatedAt() != null
                ? analysis.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                : "";
        dataList.add(new AuditReportSummaryData("分析时间", analysisTime));

        // SQL 摘要
        dataList.add(new AuditReportSummaryData("SQL 摘要",
                ExcelCellSanitizer.sanitize(
                        analysis.getSummary() != null ? analysis.getSummary() : "")));

        // 统计源表数和目标表数
        long sourceCount = nodes.stream()
                .filter(n -> "source".equals(n.getNodeType()))
                .count();
        long targetCount = nodes.stream()
                .filter(n -> "target".equals(n.getNodeType()))
                .count();
        dataList.add(new AuditReportSummaryData("源表数", String.valueOf(sourceCount)));
        dataList.add(new AuditReportSummaryData("目标表数", String.valueOf(targetCount)));

        // 字段关系数
        dataList.add(new AuditReportSummaryData("字段关系数", String.valueOf(relations.size())));

        excelWriter.write(dataList, writeSheet);
    }

    /**
     * 写入表级血缘 Sheet
     */
    private void writeTableLineageSheet(ExcelWriter excelWriter,
                                        List<LineageTableNodeEntity> nodes) {
        WriteSheet writeSheet = EasyExcel.writerSheet(1, "表级血缘")
                .head(TableLineageRowData.class)
                .build();

        List<TableLineageRowData> dataList = nodes.stream()
                .map(n -> new TableLineageRowData(
                        ExcelCellSanitizer.sanitize(n.getTableName() != null ? n.getTableName() : ""),
                        ExcelCellSanitizer.sanitize(n.getNodeType() != null ? n.getNodeType() : ""),
                        ExcelCellSanitizer.sanitize(n.getColumns() != null ? n.getColumns() : "")))
                .toList();

        excelWriter.write(dataList, writeSheet);
    }

    /**
     * 写入字段级血缘 Sheet
     */
    private void writeFieldLineageSheet(ExcelWriter excelWriter,
                                        List<LineageRelationEntity> relations) {
        WriteSheet writeSheet = EasyExcel.writerSheet(2, "字段级血缘")
                .head(FieldLineageRowData.class)
                .build();

        List<FieldLineageRowData> dataList = relations.stream()
                .map(r -> new FieldLineageRowData(
                        ExcelCellSanitizer.sanitize(r.getSourceTable() != null ? r.getSourceTable() : ""),
                        ExcelCellSanitizer.sanitize(r.getSourceColumn() != null ? r.getSourceColumn() : ""),
                        ExcelCellSanitizer.sanitize(r.getTargetTable() != null ? r.getTargetTable() : ""),
                        ExcelCellSanitizer.sanitize(r.getTargetColumn() != null ? r.getTargetColumn() : ""),
                        ExcelCellSanitizer.sanitize(r.getRelationType() != null ? r.getRelationType() : ""),
                        ExcelCellSanitizer.sanitize(r.getConfidence() != null ? r.getConfidence() : ""),
                        ExcelCellSanitizer.sanitize(r.getParseSource() != null ? r.getParseSource() : "")))
                .toList();

        excelWriter.write(dataList, writeSheet);
    }
}
