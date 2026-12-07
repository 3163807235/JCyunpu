-- 个人中心基本设置 · 产品 §3.4 页面 14
ALTER TABLE `user`
  ADD COLUMN real_name VARCHAR(64) NULL COMMENT '姓名' AFTER nickname,
  ADD COLUMN email VARCHAR(128) NULL COMMENT '邮箱' AFTER real_name,
  ADD COLUMN gender TINYINT NULL COMMENT '性别：1男 2女' AFTER email,
  ADD COLUMN address VARCHAR(256) NULL COMMENT '地址' AFTER gender,
  ADD COLUMN bio VARCHAR(500) NULL COMMENT '个人介绍' AFTER address;
