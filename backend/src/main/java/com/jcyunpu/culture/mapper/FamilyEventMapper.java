package com.jcyunpu.culture.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jcyunpu.culture.entity.FamilyEvent;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface FamilyEventMapper extends BaseMapper<FamilyEvent> {

  @Update(
      """
      UPDATE family_event
      SET is_deleted = 1, updated_at = #{now}, updated_by = #{userId}
      WHERE id = #{id} AND genealogy_id = #{genealogyId} AND is_deleted = 0
      """)
  int markDeleted(
      @Param("id") Long id,
      @Param("genealogyId") Long genealogyId,
      @Param("userId") Long userId,
      @Param("now") LocalDateTime now);
}
