-- 血缘图谱滚轮缩放相关系统配置
INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'lineage_graph_wheel_zoom', 'false', 'BOOLEAN', '血缘图谱滚轮缩放',
       '开启后可在血缘图谱上使用鼠标滚轮缩放；关闭时仅能通过工具栏 +/- 按钮缩放。默认关闭。',
       'appearance'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'lineage_graph_wheel_zoom');

INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'lineage_graph_wheel_sensitivity', '1.0', 'STRING', '血缘图谱缩放灵敏度',
       '控制滚轮与工具栏放大/缩小按钮的缩放幅度，范围 0.3～3.0，默认 1.0；数值越大缩放越快。',
       'appearance'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'lineage_graph_wheel_sensitivity');
