-- 平台参数配置 · 产品 §2.3 Tab5 / v3.1.10；含支付商户 KV
CREATE TABLE platform_setting (
  id             BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
  setting_key    VARCHAR(64)   NOT NULL COMMENT '业务键，如 platform.basic / payment.runtime',
  setting_value  JSON          NOT NULL COMMENT '配置 JSON；密钥子字段应用层加密后入库',
  updated_by     BIGINT        NULL COMMENT '最后修改管理员 user.id',
  created_at     DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at     DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  UNIQUE KEY uk_platform_setting_key (setting_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='平台参数（非租户）';
