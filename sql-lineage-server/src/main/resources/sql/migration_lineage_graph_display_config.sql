-- 血缘图谱展示：边类型标签、节点全名
INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'lineage_graph_show_edge_type', 'true', 'BOOLEAN', '血缘图谱展示边类型',
       '开启后在图谱边上显示关系类型（如 insert、select）；关闭后仅保留边线与置信度颜色，不显示类型文字。默认开启。',
       'appearance'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'lineage_graph_show_edge_type');

INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'lineage_graph_node_full_name', 'false', 'BOOLEAN', '血缘图谱节点全名',
       '开启后节点默认显示 schema.table 全名（如 ods.fees）；关闭时默认仅显示表名（fees），悬停可查看全名。默认关闭。',
       'appearance'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'lineage_graph_node_full_name');
