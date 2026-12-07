package com.jcyunpu.chapter.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jcyunpu.chapter.entity.Chapter;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ChapterMapper extends BaseMapper<Chapter> {

  /**
   * 软删必须走原生 SQL。实体字段 isDeleted 命中全局 logic-delete-field，
   * updateById 不会把 is_deleted 写进 SET，接口返回成功但列表仍能查到。
   */
  @Update(
      """
      UPDATE chapter
      SET is_deleted = 1, updated_at = #{now}
      WHERE id = #{id} AND genealogy_id = #{genealogyId} AND is_deleted = 0
      """)
  int markDeleted(
      @Param("id") Long id,
      @Param("genealogyId") Long genealogyId,
      @Param("now") LocalDateTime now);
}

