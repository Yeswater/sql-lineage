-- US625：AI 输入 SQL 最大长度系统配置
INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'ai_max_input_sql_length', '20000', 'INT', 'AI 输入 SQL 最大长度',
       '发送给大模型的 SQL 文本字符上限，超出部分截断并追加省略注释。默认 20000（业界常用单轮 SQL 上限）；可增至 65536，需兼顾模型上下文窗口与响应延迟。',
       'ai'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'ai_max_input_sql_length');
