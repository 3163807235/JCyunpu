-- 运营备注 · 产品 §2.3 用户/订单人工备注
ALTER TABLE tenant
  ADD COLUMN ops_remark VARCHAR(512) NULL COMMENT '运营人工备注' AFTER frozen_at;

ALTER TABLE `order`
  ADD COLUMN admin_remark VARCHAR(512) NULL COMMENT '运营订单备注' AFTER refund_reason;
