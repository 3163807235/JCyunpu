-- 平台运营角色 · 产品 v3.1.11 / 平台运营角色与权限设计说明 v0.1
CREATE TABLE platform_role (
  id           BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
  role_code    VARCHAR(32)   NOT NULL COMMENT 'R_SUPER/R_ADMIN/R_CS/R_CS_AFTERSALE',
  name         VARCHAR(64)   NOT NULL,
  description  VARCHAR(256)  NULL,
  permissions  JSON          NOT NULL COMMENT '权限码字符串数组',
  builtin      TINYINT       NOT NULL DEFAULT 1 COMMENT '1内置不可删',
  status       TINYINT       NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  created_at   DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at   DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  UNIQUE KEY uk_platform_role_code (role_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='平台运营角色';

INSERT INTO platform_role (role_code, name, description, permissions, builtin, status) VALUES
(
  'R_SUPER',
  '超级管理员',
  '全部运营权限',
  JSON_ARRAY(
    'ops:dashboard:view',
    'ops:users:view','ops:users:remark','ops:users:freeze','ops:users:export',
    'ops:orders:view','ops:orders:remark','ops:orders:refund',
    'ops:catalog:view','ops:catalog:edit',
    'ops:audit:view',
    'ops:settings:view','ops:settings:edit','ops:settings:payment',
    'ops:admins:view','ops:admins:edit',
    'ops:roles:view','ops:roles:edit',
    'ops:tickets:view','ops:tickets:handle'
  ),
  1, 1
),
(
  'R_ADMIN',
  '运营管理员',
  '用户/订单/商品/审计/基础参数；不可改角色与支付密钥',
  JSON_ARRAY(
    'ops:dashboard:view',
    'ops:users:view','ops:users:remark','ops:users:freeze','ops:users:export',
    'ops:orders:view','ops:orders:remark','ops:orders:refund',
    'ops:catalog:view','ops:catalog:edit',
    'ops:audit:view',
    'ops:settings:view','ops:settings:edit',
    'ops:admins:view',
    'ops:roles:view',
    'ops:tickets:view','ops:tickets:handle'
  ),
  1, 1
),
(
  'R_CS',
  '客服',
  '用户/订单只读与备注；审计只读',
  JSON_ARRAY(
    'ops:dashboard:view',
    'ops:users:view','ops:users:remark',
    'ops:orders:view','ops:orders:remark',
    'ops:audit:view',
    'ops:tickets:view','ops:tickets:handle'
  ),
  1, 1
),
(
  'R_CS_AFTERSALE',
  '售后客服',
  '客服能力 + 售后退款标记',
  JSON_ARRAY(
    'ops:dashboard:view',
    'ops:users:view','ops:users:remark',
    'ops:orders:view','ops:orders:remark','ops:orders:refund',
    'ops:audit:view',
    'ops:tickets:view','ops:tickets:handle'
  ),
  1, 1
);
