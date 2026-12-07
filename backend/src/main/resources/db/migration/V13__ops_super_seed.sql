-- 联调账号补超级管理员：支付商户配置（v3.1.10）仅 R_SUPER 可写
UPDATE `user`
SET roles = 'R_USER,R_ADMIN,R_SUPER', updated_at = CURRENT_TIMESTAMP(3)
WHERE phone = '15120229223'
  AND roles NOT LIKE '%R_SUPER%';
