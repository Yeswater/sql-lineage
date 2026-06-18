package com.wateryes.sqllineage.infrastructure.lineage;

import com.wateryes.sqllineage.application.lineage.port.ParserPort;
import com.wateryes.sqllineage.domain.lineage.model.ParsedASTNode;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.ExpressionVisitorAdapter;
import net.sf.jsqlparser.expression.operators.relational.ExpressionList;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.Statements;
import net.sf.jsqlparser.statement.create.table.CreateTable;
import net.sf.jsqlparser.statement.delete.Delete;
import net.sf.jsqlparser.statement.insert.Insert;
import net.sf.jsqlparser.statement.select.AllColumns;
import net.sf.jsqlparser.statement.select.AllTableColumns;
import net.sf.jsqlparser.statement.select.FromItem;
import net.sf.jsqlparser.statement.select.Join;
import net.sf.jsqlparser.statement.select.ParenthesedSelect;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.statement.select.SelectItem;
import net.sf.jsqlparser.statement.select.SetOperationList;
import net.sf.jsqlparser.statement.select.TableStatement;
import net.sf.jsqlparser.statement.select.WithItem;
import net.sf.jsqlparser.statement.update.Update;
import net.sf.jsqlparser.statement.update.UpdateSet;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * JSqlParser 适配器 - 使用 JSqlParser 5.0 解析 SQL 并提取统一 AST 节点
 */
@Component
public class JSqlParserAdapter implements ParserPort {

    @Override
    public ParsedASTNode parse(String sql, String dialect) {
        try {
            Statement statement = CCJSqlParserUtil.parse(sql);
            return parseStatement(statement, sql);
        } catch (Exception e) {
            throw new RuntimeException("SQL 解析失败: " + sql, e);
        }
    }

    @Override
    public boolean canHandle(String sql, String dialect) {
        try {
            CCJSqlParserUtil.parse(sql);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 解析单个 Statement，返回统一 AST 节点
     */
    private ParsedASTNode parseStatement(Statement statement, String sql) {
        // 处理多语句（Statements）
        if (statement instanceof Statements stmts) {
            return parseStatements(stmts, sql);
        }

        // 按类型分发
        ParsedASTNode result;
        if (statement instanceof Select select) {
            result = parseSelect(select);
        } else if (statement instanceof Insert insert) {
            result = parseInsert(insert);
        } else if (statement instanceof Update update) {
            result = parseUpdate(update);
        } else if (statement instanceof Delete delete) {
            result = parseDelete(delete);
        } else if (statement instanceof CreateTable createTable) {
            result = parseCreateTable(createTable);
        } else {
            result = new ParsedASTNode();
            result.setStatementType(statement.getClass().getSimpleName().toUpperCase());
        }

        result.setOriginalSql(sql);
        return result;
    }

    /**
     * 解析多语句，合并结果
     */
    private ParsedASTNode parseStatements(Statements statements, String sql) {
        ParsedASTNode merged = new ParsedASTNode();
        merged.setOriginalSql(sql);

        List<ParsedASTNode.SourceTable> allSources = new ArrayList<>();
        List<ParsedASTNode.TargetTable> allTargets = new ArrayList<>();
        List<ParsedASTNode.SelectColumn> allColumns = new ArrayList<>();
        List<String> allCtes = new ArrayList<>();
        String lastType = null;

        for (Statement stmt : statements.getStatements()) {
            ParsedASTNode partial = parseStatement(stmt, sql);
            if (partial.getSourceTables() != null) {
                allSources.addAll(partial.getSourceTables());
            }
            if (partial.getTargetTables() != null) {
                allTargets.addAll(partial.getTargetTables());
            }
            if (partial.getSelectColumns() != null) {
                allColumns.addAll(partial.getSelectColumns());
            }
            if (partial.getCteNames() != null) {
                allCtes.addAll(partial.getCteNames());
            }
            if (partial.getStatementType() != null) {
                lastType = partial.getStatementType();
            }
        }

        merged.setSourceTables(allSources.isEmpty() ? null : allSources);
        merged.setTargetTables(allTargets.isEmpty() ? null : allTargets);
        merged.setSelectColumns(allColumns.isEmpty() ? null : allColumns);
        merged.setCteNames(allCtes.isEmpty() ? null : allCtes);
        merged.setStatementType(lastType);
        return merged;
    }

    // ==================== 各类型 SQL 解析 ====================

    /**
     * 解析 SELECT 语句
     */
    private ParsedASTNode parseSelect(Select select) {
        ParsedASTNode result = new ParsedASTNode();
        result.setStatementType("SELECT");

        // 提取 CTE 名称
        List<String> cteNames = extractCteNames(select);
        if (cteNames != null) {
            result.setCteNames(cteNames);
        }

        // 解析 Select 子类
        List<ParsedASTNode.SourceTable> sources = new ArrayList<>();
        List<ParsedASTNode.SelectColumn> columns = new ArrayList<>();
        processSelect(select, sources, columns);

        result.setSourceTables(sources.isEmpty() ? null : sources);
        result.setSelectColumns(columns.isEmpty() ? null : columns);
        return result;
    }

    /**
     * 解析 INSERT 语句
     */
    private ParsedASTNode parseInsert(Insert insert) {
        ParsedASTNode result = new ParsedASTNode();
        result.setStatementType("INSERT");

        // 目标表
        List<ParsedASTNode.TargetTable> targets = new ArrayList<>();
        Table table = insert.getTable();
        if (table != null) {
            targets.add(ParsedASTNode.TargetTable.builder()
                    .tableName(table.getFullyQualifiedName())
                    .alias(table.getAlias() != null ? table.getAlias().getName() : null)
                    .build());
        }
        result.setTargetTables(targets.isEmpty() ? null : targets);

        // 处理子查询或 VALUES
        List<ParsedASTNode.SourceTable> sources = new ArrayList<>();
        List<ParsedASTNode.SelectColumn> columns = new ArrayList<>();

        Select select = insert.getSelect();
        if (select != null) {
            // INSERT ... SELECT
            processSelect(select, sources, columns);
        } else if (insert.getValues() != null) {
            // INSERT ... VALUES
            net.sf.jsqlparser.statement.select.Values values = insert.getValues();
            ExpressionList<?> exprList = values.getExpressions();
            if (exprList != null) {
                for (Object item : exprList) {
                    if (item instanceof Expression expr) {
                        columns.addAll(extractColumnsFromExpression(expr));
                    }
                }
            }
        }

        result.setSourceTables(sources.isEmpty() ? null : sources);
        result.setSelectColumns(columns.isEmpty() ? null : columns);

        // CTE
        List<String> cteNames = extractCteNames(insert);
        if (cteNames != null) {
            result.setCteNames(cteNames);
        }
        return result;
    }

    /**
     * 解析 UPDATE 语句
     */
    private ParsedASTNode parseUpdate(Update update) {
        ParsedASTNode result = new ParsedASTNode();
        result.setStatementType("UPDATE");

        // 目标表
        List<ParsedASTNode.TargetTable> targets = new ArrayList<>();
        Table table = update.getTable();
        if (table != null) {
            targets.add(ParsedASTNode.TargetTable.builder()
                    .tableName(table.getFullyQualifiedName())
                    .alias(table.getAlias() != null ? table.getAlias().getName() : null)
                    .build());
        }
        result.setTargetTables(targets.isEmpty() ? null : targets);

        // 源表：FROM/JOIN 子句
        List<ParsedASTNode.SourceTable> sources = new ArrayList<>();
        if (update.getFromItem() != null) {
            extractFromItem(update.getFromItem(), sources);
        }
        if (update.getJoins() != null) {
            for (Join join : update.getJoins()) {
                if (join.getRightItem() != null) {
                    extractFromItem(join.getRightItem(), sources);
                }
            }
        }
        if (update.getStartJoins() != null) {
            for (Join join : update.getStartJoins()) {
                if (join.getRightItem() != null) {
                    extractFromItem(join.getRightItem(), sources);
                }
            }
        }
        result.setSourceTables(sources.isEmpty() ? null : sources);

        // SET 子句中的列
        List<ParsedASTNode.SelectColumn> columns = new ArrayList<>();
        if (update.getUpdateSets() != null) {
            for (UpdateSet updateSet : update.getUpdateSets()) {
                ExpressionList<Column> setColumns = updateSet.getColumns();
                if (setColumns != null) {
                    for (Column col : setColumns) {
                        columns.add(ParsedASTNode.SelectColumn.builder()
                                .columnName(col.getColumnName())
                                .sourceTableName(col.getTable() != null
                                        ? col.getTable().getName() : null)
                                .build());
                    }
                }
                // SET 表达式中引用的列
                ExpressionList<?> values = updateSet.getValues();
                if (values != null) {
                    for (Object item : values) {
                        if (item instanceof Expression expr) {
                            columns.addAll(extractColumnsFromExpression(expr));
                        }
                    }
                }
            }
        }
        result.setSelectColumns(columns.isEmpty() ? null : columns);

        // CTE
        List<String> cteNames = extractCteNames(update);
        if (cteNames != null) {
            result.setCteNames(cteNames);
        }
        return result;
    }

    /**
     * 解析 DELETE 语句
     */
    private ParsedASTNode parseDelete(Delete delete) {
        ParsedASTNode result = new ParsedASTNode();
        result.setStatementType("DELETE");

        // 目标表
        List<ParsedASTNode.TargetTable> targets = new ArrayList<>();
        Table table = delete.getTable();
        if (table != null) {
            targets.add(ParsedASTNode.TargetTable.builder()
                    .tableName(table.getFullyQualifiedName())
                    .alias(table.getAlias() != null ? table.getAlias().getName() : null)
                    .build());
        }
        result.setTargetTables(targets.isEmpty() ? null : targets);

        // 源表（DELETE 的 JOIN 关联表）
        List<ParsedASTNode.SourceTable> sources = new ArrayList<>();
        if (delete.getJoins() != null) {
            for (Join join : delete.getJoins()) {
                if (join.getRightItem() != null) {
                    extractFromItem(join.getRightItem(), sources);
                }
            }
        }
        // DELETE USING （PostgreSQL 语法）
        if (delete.getUsingList() != null) {
            for (Table usingTable : delete.getUsingList()) {
                sources.add(ParsedASTNode.SourceTable.builder()
                        .tableName(usingTable.getFullyQualifiedName())
                        .alias(usingTable.getAlias() != null
                                ? usingTable.getAlias().getName() : null)
                        .build());
            }
        }
        result.setSourceTables(sources.isEmpty() ? null : sources);

        // CTE
        List<String> cteNames = extractCteNames(delete);
        if (cteNames != null) {
            result.setCteNames(cteNames);
        }
        return result;
    }

    /**
     * 解析 CREATE TABLE ... AS SELECT 语句
     */
    private ParsedASTNode parseCreateTable(CreateTable createTable) {
        ParsedASTNode result = new ParsedASTNode();
        result.setStatementType("CREATE");

        // 目标表
        List<ParsedASTNode.TargetTable> targets = new ArrayList<>();
        Table table = createTable.getTable();
        if (table != null) {
            targets.add(ParsedASTNode.TargetTable.builder()
                    .tableName(table.getFullyQualifiedName())
                    .alias(table.getAlias() != null ? table.getAlias().getName() : null)
                    .build());
        }
        result.setTargetTables(targets.isEmpty() ? null : targets);

        // 处理 AS SELECT
        Select select = createTable.getSelect();
        if (select != null) {
            List<ParsedASTNode.SourceTable> sources = new ArrayList<>();
            List<ParsedASTNode.SelectColumn> columns = new ArrayList<>();
            processSelect(select, sources, columns);
            result.setSourceTables(sources.isEmpty() ? null : sources);
            result.setSelectColumns(columns.isEmpty() ? null : columns);
        }

        return result;
    }

    // ==================== 递归辅助方法 ====================

    /**
     * 递归处理 Select（PlainSelect / SetOperationList / ParenthesedSelect），提取源表和 SELECT 列
     */
    private void processSelect(Select select,
                               List<ParsedASTNode.SourceTable> sources,
                               List<ParsedASTNode.SelectColumn> columns) {

        if (select instanceof PlainSelect ps) {
            processPlainSelect(ps, sources, columns);
        } else if (select instanceof SetOperationList setOpList) {
            // UNION / INTERSECT / EXCEPT
            if (setOpList.getSelects() != null) {
                for (Select childSelect : setOpList.getSelects()) {
                    processSelect(childSelect, sources, columns);
                }
            }
        } else if (select instanceof ParenthesedSelect parenthesedSelect) {
            // 子查询：递归处理
            if (parenthesedSelect.getSelect() != null) {
                processSelect(parenthesedSelect.getSelect(), sources, columns);
            }
        } else if (select instanceof TableStatement tableStatement) {
            // TABLE 语句（如 TABLE my_table）
            if (tableStatement.getTable() != null) {
                sources.add(ParsedASTNode.SourceTable.builder()
                        .tableName(tableStatement.getTable().getFullyQualifiedName())
                        .alias(null)
                        .build());
            }
        } else if (select instanceof net.sf.jsqlparser.statement.select.Values values) {
            // VALUES 语句
            ExpressionList<?> exprList = values.getExpressions();
            if (exprList != null) {
                for (Object item : exprList) {
                    if (item instanceof Expression expr) {
                        columns.addAll(extractColumnsFromExpression(expr));
                    }
                }
            }
        }
    }

    /**
     * 处理 PlainSelect
     */
    private void processPlainSelect(PlainSelect ps,
                                    List<ParsedASTNode.SourceTable> sources,
                                    List<ParsedASTNode.SelectColumn> columns) {
        // 提取 SELECT 列
        if (ps.getSelectItems() != null) {
            for (SelectItem<?> selectItem : ps.getSelectItems()) {
                columns.addAll(extractSelectItem(selectItem));
            }
        }

        // 提取 FROM 表
        if (ps.getFromItem() != null) {
            extractFromItem(ps.getFromItem(), sources);
        }

        // 提取 JOIN 表
        if (ps.getJoins() != null) {
            for (Join join : ps.getJoins()) {
                if (join.getRightItem() != null) {
                    extractFromItem(join.getRightItem(), sources);
                }
                // JOIN ON 条件中引用的列
                if (join.getOnExpression() != null) {
                    columns.addAll(extractColumnsFromExpression(join.getOnExpression()));
                }
            }
        }

        // 递归处理 WHERE、HAVING 等子句中的列引用
        if (ps.getWhere() != null) {
            columns.addAll(extractColumnsFromExpression(ps.getWhere()));
        }
        if (ps.getHaving() != null) {
            columns.addAll(extractColumnsFromExpression(ps.getHaving()));
        }
    }

    /**
     * 递归提取 FromItem 中的表引用
     */
    private void extractFromItem(FromItem fromItem, List<ParsedASTNode.SourceTable> sources) {
        if (fromItem instanceof Table table) {
            ParsedASTNode.SourceTable source = ParsedASTNode.SourceTable.builder()
                    .tableName(table.getFullyQualifiedName())
                    .alias(table.getAlias() != null ? table.getAlias().getName() : null)
                    .build();
            if (sources.stream().noneMatch(s -> s.getTableName().equals(source.getTableName())
                    && (s.getAlias() == null || s.getAlias().equals(source.getAlias())))) {
                sources.add(source);
            }
        } else if (fromItem instanceof ParenthesedSelect parenthesedSelect) {
            // 子查询：递归处理内部表引用
            if (parenthesedSelect.getSelect() != null) {
                processSelect(parenthesedSelect.getSelect(), sources, new ArrayList<>());
            }
            // 子查询别名也作为源表（逻辑中间表）
            if (parenthesedSelect.getAlias() != null) {
                ParsedASTNode.SourceTable source = ParsedASTNode.SourceTable.builder()
                        .tableName(parenthesedSelect.getAlias().getName())
                        .alias(null)
                        .build();
                if (sources.stream().noneMatch(s -> s.getTableName().equals(source.getTableName()))) {
                    sources.add(source);
                }
            }
        } else if (fromItem instanceof net.sf.jsqlparser.statement.select.Values values) {
            // VALUES (...) AS t 结构
            if (values.getAlias() != null) {
                sources.add(ParsedASTNode.SourceTable.builder()
                        .tableName(values.getAlias().getName())
                        .build());
            }
        }
    }

    /**
     * 提取 SELECT 项中的列信息
     */
    private List<ParsedASTNode.SelectColumn> extractSelectItem(SelectItem<?> selectItem) {
        List<ParsedASTNode.SelectColumn> columns = new ArrayList<>();
        Expression expr = selectItem.getExpression();
        String alias = selectItem.getAlias() != null ? selectItem.getAlias().getName() : null;

        if (expr instanceof Column column) {
            columns.add(ParsedASTNode.SelectColumn.builder()
                    .columnName(column.getColumnName())
                    .alias(alias)
                    .sourceTableName(column.getTable() != null
                            ? column.getTable().getName() : null)
                    .build());
        } else if (expr instanceof AllColumns) {
            columns.add(ParsedASTNode.SelectColumn.builder()
                    .columnName("*")
                    .alias(alias)
                    .build());
            // 处理 AllColumns 中的 exceptColumns
            AllColumns allCols = (AllColumns) expr;
            if (allCols.getExceptColumns() != null) {
                for (Column exceptCol : allCols.getExceptColumns()) {
                    columns.add(ParsedASTNode.SelectColumn.builder()
                            .columnName("EXCEPT:" + exceptCol.getColumnName())
                            .sourceTableName(exceptCol.getTable() != null
                                    ? exceptCol.getTable().getName() : null)
                            .build());
                }
            }
        } else if (expr instanceof AllTableColumns allTableColumns) {
            String tableName = allTableColumns.getTable() != null
                    ? allTableColumns.getTable().getName() : null;
            columns.add(ParsedASTNode.SelectColumn.builder()
                    .columnName(tableName != null ? tableName + ".*" : "*")
                    .alias(alias)
                    .sourceTableName(tableName)
                    .build());
        } else {
            // 表达式列（函数调用、计算等）
            String columnName = alias != null ? alias : expr.toString();
            columns.add(ParsedASTNode.SelectColumn.builder()
                    .columnName(columnName)
                    .alias(alias)
                    .build());
            // 同时提取表达式中引用的列
            columns.addAll(extractColumnsFromExpression(expr));
        }

        return columns;
    }

    /**
     * 从表达式中提取引用的列（递归遍历子表达式）
     */
    private List<ParsedASTNode.SelectColumn> extractColumnsFromExpression(Expression expression) {
        List<ParsedASTNode.SelectColumn> columns = new ArrayList<>();

        expression.accept(new ExpressionVisitorAdapter<>() {
            @Override
            public <S> Void visit(ParenthesedSelect parenthesedSelect, S context) {
                if (parenthesedSelect.getSelect() != null) {
                    List<ParsedASTNode.SourceTable> subSources = new ArrayList<>();
                    processSelect(parenthesedSelect.getSelect(), subSources, new ArrayList<>());
                }
                return null;
            }

            @Override
            public <S> Void visit(Column column, S context) {
                columns.add(ParsedASTNode.SelectColumn.builder()
                        .columnName(column.getColumnName())
                        .sourceTableName(column.getTable() != null
                                ? column.getTable().getName() : null)
                        .build());
                return null;
            }
        }, null);

        return columns;
    }

    /**
     * 从 Select 语句中提取 CTE 名称列表
     */
    private List<String> extractCteNames(Select select) {
        List<WithItem> withItemsList = select.getWithItemsList();
        if (withItemsList == null || withItemsList.isEmpty()) {
            return null;
        }
        List<String> names = new ArrayList<>();
        for (WithItem withItem : withItemsList) {
            names.add(withItem.getAlias().getName());
        }
        return names;
    }

    /**
     * 从非 Select 语句中提取 CTE 名称列表
     */
    private List<String> extractCteNames(Statement statement) {
        if (statement instanceof Insert insert) {
            return extractCteNamesFromWithItems(insert.getWithItemsList());
        } else if (statement instanceof Update update) {
            return extractCteNamesFromWithItems(update.getWithItemsList());
        } else if (statement instanceof Delete delete) {
            return extractCteNamesFromWithItems(delete.getWithItemsList());
        }
        return null;
    }

    /**
     * 从 WithItem 列表提取 CTE 名称
     */
    private List<String> extractCteNamesFromWithItems(List<WithItem> withItemsList) {
        if (withItemsList == null || withItemsList.isEmpty()) {
            return null;
        }
        List<String> names = new ArrayList<>();
        for (WithItem withItem : withItemsList) {
            names.add(withItem.getAlias().getName());
        }
        return names;
    }
}
