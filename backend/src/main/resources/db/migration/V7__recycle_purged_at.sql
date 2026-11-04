-- 回收站期满自动释额后标记（产品 §1.3.1）：保留元数据可审计，前台回收站不可见
ALTER TABLE person
  ADD COLUMN purged_at DATETIME(3) NULL COMMENT '回收站期满/释额时间' AFTER deleted_at;

ALTER TABLE attachment
  ADD COLUMN purged_at DATETIME(3) NULL COMMENT '回收站期满/释额时间（对象可已删）' AFTER deleted_at;

CREATE INDEX idx_person_trash_expire ON person (is_deleted, deleted_at, purged_at);
CREATE INDEX idx_att_trash_expire ON attachment (is_deleted, deleted_at, purged_at);
