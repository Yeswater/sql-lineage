package com.wateryes.sqllineage.infrastructure.metadata;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Schema 变更检测器——通过比较新旧 DDL 的哈希值判断表结构是否发生变化
 * <p>
 * 使用 SHA-256 计算 DDL 内容的哈希值，与数据库中存储的 {@code sql_hash} 字段对比。
 *
 * @author wateryes
 */
@Component
public class SchemaChangeDetector {

    private static final Logger log = LoggerFactory.getLogger(SchemaChangeDetector.class);

    /**
     * 计算 DDL 内容的 SHA-256 哈希值
     *
     * @param ddlText DDL 语句文本
     * @return SHA-256 十六进制字符串
     */
    public String computeHash(String ddlText) {
        if (ddlText == null || ddlText.isBlank()) {
            return "";
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(ddlText.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 算法必定可用
            throw new IllegalStateException("SHA-256 算法不可用", e);
        }
    }

    /**
     * 判断表结构是否发生变化
     *
     * @param tableName 表名
     * @param newDdlHash 新采集的 DDL 哈希值
     * @param oldDdlHash 数据库中存储的 DDL 哈希值
     * @return true 如果发生了变更
     */
    public boolean hasChanged(String tableName, String newDdlHash, String oldDdlHash) {
        if (oldDdlHash == null || oldDdlHash.isBlank()) {
            // 没有旧哈希，视为新增表
            log.info("表 [{}] 为新表，需要同步", tableName);
            return true;
        }

        boolean changed = !newDdlHash.equals(oldDdlHash);
        if (changed) {
            log.info("检测到表结构变更: tableName={}, oldHash={}, newHash={}",
                    tableName, oldDdlHash, newDdlHash);
        }
        return changed;
    }

    /**
     * 判断表结构是否发生变化（便捷方法）
     *
     * @param tableName  表名
     * @param newDdlText 新采集的 DDL 文本
     * @param oldDdlHash 数据库中存储的 DDL 哈希值
     * @return true 如果发生了变更
     */
    public boolean hasChangedWithDdl(String tableName, String newDdlText, String oldDdlHash) {
        String newHash = computeHash(newDdlText);
        return hasChanged(tableName, newHash, oldDdlHash);
    }
}
