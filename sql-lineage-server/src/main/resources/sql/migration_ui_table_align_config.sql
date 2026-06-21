-- 表格对齐系统配置种子（已有库升级用）
INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'ui_table_header_align', 'CENTER', 'ENUM', '表格表头对齐',
       '全站 el-table 表头默认文本对齐：LEFT / CENTER / RIGHT。单列仍可用 class-name 覆盖。',
       'appearance'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'ui_table_header_align');

INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'ui_table_body_align', 'LEFT', 'ENUM', '表格表体对齐',
       '全站 el-table 表体默认文本对齐：LEFT / CENTER / RIGHT。数值列仍建议 class-name=text-right。',
       'appearance'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'ui_table_body_align');
