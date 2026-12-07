-- 本人资料可写字段扩到人物本条（不含世代、亲属）
ALTER TABLE person_self_change
  ADD COLUMN name_wei VARCHAR(32) NULL AFTER person_id,
  ADD COLUMN xingdi VARCHAR(32) NULL AFTER name_hao,
  ADD COLUMN zibei VARCHAR(16) NULL AFTER xingdi,
  ADD COLUMN gender TINYINT NULL AFTER zibei,
  ADD COLUMN birth_date VARCHAR(32) NULL AFTER gender,
  ADD COLUMN death_date VARCHAR(32) NULL AFTER birth_date,
  ADD COLUMN is_alive TINYINT NULL AFTER death_date,
  ADD COLUMN burial_place VARCHAR(256) NULL AFTER native_place;
