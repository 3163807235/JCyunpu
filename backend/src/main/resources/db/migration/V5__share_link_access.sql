-- 分享链接访问统计（产品 §1.8.6；前端 ShareLink.Item）
ALTER TABLE share_link
  ADD COLUMN access_count INT NOT NULL DEFAULT 0 COMMENT '累计访问次数' AFTER revoked_at,
  ADD COLUMN last_access_at DATETIME(3) NULL COMMENT '最近访问时间' AFTER access_count;
