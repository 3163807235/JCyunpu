-- 本人认领 · 专题 v0.1（v3.1.8 候选）
CREATE TABLE person_binding (
  id            BIGINT   NOT NULL AUTO_INCREMENT PRIMARY KEY,
  genealogy_id  BIGINT   NOT NULL,
  user_id       BIGINT   NOT NULL,
  person_id     BIGINT   NOT NULL,
  bound_by      BIGINT   NOT NULL,
  bound_at      DATETIME(3) NOT NULL,
  created_at    DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  UNIQUE KEY uk_binding_user (genealogy_id, user_id),
  UNIQUE KEY uk_binding_person (genealogy_id, person_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='本人认领·当前有效绑定';

CREATE TABLE person_claim (
  id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  genealogy_id  BIGINT       NOT NULL,
  user_id       BIGINT       NOT NULL,
  person_id     BIGINT       NOT NULL,
  note          VARCHAR(200) NULL,
  status        TINYINT      NOT NULL DEFAULT 0 COMMENT '0待确认 1通过 2驳回 3撤回',
  reviewed_by   BIGINT       NULL,
  reviewed_at   DATETIME(3)  NULL,
  created_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  KEY idx_claim_genealogy_status (genealogy_id, status),
  KEY idx_claim_user (genealogy_id, user_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='本人认领申请';

CREATE TABLE person_self_change (
  id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  genealogy_id  BIGINT       NOT NULL,
  user_id       BIGINT       NOT NULL,
  person_id     BIGINT       NOT NULL,
  name_zi       VARCHAR(32)  NULL,
  name_hao      VARCHAR(64)  NULL,
  native_place  VARCHAR(128) NULL,
  biography     TEXT         NULL,
  status        TINYINT      NOT NULL DEFAULT 0 COMMENT '0待确认 1通过 2驳回',
  reviewed_by   BIGINT       NULL,
  reviewed_at   DATETIME(3)  NULL,
  created_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  KEY idx_self_change_genealogy_status (genealogy_id, status),
  KEY idx_self_change_user (genealogy_id, user_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='修谱期本人资料申请';
