-- 待支付订单入账快照（套餐/扩容权益），供支付宝回调幂等结算
ALTER TABLE `order`
  ADD COLUMN settle_snapshot JSON NULL COMMENT '下单时权益快照：plan/expand' AFTER granted_quota,
  ADD COLUMN channel_trade_no VARCHAR(64) NULL COMMENT '渠道交易号（如支付宝 trade_no）' AFTER payment_method;