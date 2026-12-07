-- 家族文化字段补齐 · 产品 §1.7.7–1.7.8 / OpenAPI §7
-- family_event.content 继续存描述正文（前端字段 description）

ALTER TABLE family_event
  ADD COLUMN event_type VARCHAR(32) NOT NULL DEFAULT 'other' COMMENT '事件类型' AFTER event_date,
  ADD COLUMN related_person_ids JSON NULL COMMENT '关联人物ID数组' AFTER content,
  ADD COLUMN related_attachment_ids JSON NULL COMMENT '关联附件ID数组' AFTER related_person_ids,
  ADD COLUMN source_batch_no INT NULL COMMENT '来源续修批次' AFTER sort_order,
  ADD KEY idx_family_event_type (genealogy_id, event_type),
  ADD KEY idx_family_event_sort (genealogy_id, sort_order);

ALTER TABLE family_rule
  ADD COLUMN category VARCHAR(32) NOT NULL DEFAULT 'jiaxun' COMMENT '分类：zuxun/jiagui/jiaxun/zugui/jielv' AFTER title,
  ADD COLUMN origin VARCHAR(256) NULL COMMENT '出处' AFTER content,
  ADD COLUMN source_batch_no INT NULL COMMENT '来源续修批次' AFTER sort_order,
  ADD KEY idx_family_rule_cat (genealogy_id, category, sort_order);
