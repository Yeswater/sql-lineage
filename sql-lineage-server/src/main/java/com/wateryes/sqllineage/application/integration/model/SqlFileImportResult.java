package com.wateryes.sqllineage.application.integration.model;

/**
 * SQL 文件导入结果
 *
 * @author wateryes
 */
public class SqlFileImportResult {

    /** 任务 ID */
    private String taskId;

    /** 解析的 SQL 语句总数 */
    private int totalStatements;

    /** 上传文件名 */
    private String fileName;

    public SqlFileImportResult() {}

    public SqlFileImportResult(String taskId, int totalStatements, String fileName) {
        this.taskId = taskId;
        this.totalStatements = totalStatements;
        this.fileName = fileName;
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public int getTotalStatements() {
        return totalStatements;
    }

    public void setTotalStatements(int totalStatements) {
        this.totalStatements = totalStatements;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }
}
