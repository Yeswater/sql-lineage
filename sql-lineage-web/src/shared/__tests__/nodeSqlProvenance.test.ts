import { describe, expect, it } from 'vitest'
import {
  buildNodeSqlProvenanceView,
  locateInSql,
  resolveAnalysisNodeByTableName,
  splitStatements
} from '../nodeSqlProvenance'

describe('nodeSqlProvenance', () => {
  const multiSql = `
INSERT INTO dws.t1 SELECT * FROM ods.a;
SELECT x FROM (SELECT id FROM ods.b) s JOIN ods.c ON s.id = c.id;
`.trim()

  it('resolveAnalysisNodeByTableName 优先表名再别名', () => {
    const nodes = [
      { tableName: 'ods.a', alias: 'a', nodeType: 'source' },
      { tableName: 's', alias: '', nodeType: 'source' }
    ]
    expect(resolveAnalysisNodeByTableName(nodes, 'ods.a')?.tableName).toBe('ods.a')
    expect(resolveAnalysisNodeByTableName(nodes, 's')?.tableName).toBe('s')
  })

  it('locateInSql 命中子查询别名', () => {
    const range = locateInSql(multiSql, { tableName: 's', alias: 's' })
    expect(range).not.toBeNull()
    expect(multiSql.slice(range!.start, range!.end).toLowerCase()).toMatch(/s/)
  })

  it('splitStatements 拆分多条 SQL', () => {
    const parts = splitStatements(multiSql)
    expect(parts.length).toBe(2)
    expect(parts[1].text.toUpperCase()).toContain('SELECT')
  })

  it('buildNodeSqlProvenanceView 使用后端偏移', () => {
    const node = {
      tableName: 's',
      statementIndex: 1,
      sourceSqlSnippet: 'SELECT x FROM (SELECT id FROM ods.b) s',
      sqlOffsetStart: multiSql.indexOf(') s'),
      sqlOffsetEnd: multiSql.indexOf(') s') + 3
    }
    const view = buildNodeSqlProvenanceView(node, multiSql)
    expect(view?.statementLabel).toBe('语句 #2')
    expect(view?.highlight?.start).toBe(node.sqlOffsetStart)
  })

  it('buildNodeSqlProvenanceView 无偏移时回退定位', () => {
    const view = buildNodeSqlProvenanceView({ tableName: 'ods.a' }, multiSql)
    expect(view?.highlight).not.toBeNull()
    expect(view?.snippetPreview.toLowerCase()).toContain('insert')
  })
})
