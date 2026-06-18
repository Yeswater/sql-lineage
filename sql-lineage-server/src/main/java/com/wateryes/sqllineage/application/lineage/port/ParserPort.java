package com.wateryes.sqllineage.application.lineage.port;

import com.wateryes.sqllineage.domain.lineage.model.ParsedASTNode;

/**
 * 解析器端口 - 应用层定义，基础设施层实现
 */
public interface ParserPort {

    /**
     * 解析 SQL，返回统一 AST 节点树
     *
     * @param sql     SQL 语句
     * @param dialect 数据库方言（如 "postgresql", "mysql", "ansi"）
     * @return 解析后的 AST 节点
     */
    ParsedASTNode parse(String sql, String dialect);

    /**
     * 判断当前解析器能否处理该 SQL
     *
     * @param sql     SQL 语句
     * @param dialect 数据库方言
     * @return true 表示可以处理
     */
    boolean canHandle(String sql, String dialect);
}
