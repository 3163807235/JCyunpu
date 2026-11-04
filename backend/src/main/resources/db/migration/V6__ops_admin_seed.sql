-- 开发联调：为默认体验账号授予运营后台角色（OpenAPI §13 Admin）
UPDATE `user`
SET roles = 'R_USER,R_ADMIN', updated_at = CURRENT_TIMESTAMP(3)
WHERE phone = '15120229223'
  AND roles NOT LIKE '%R_ADMIN%';
