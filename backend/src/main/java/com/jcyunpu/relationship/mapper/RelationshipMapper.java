package com.jcyunpu.relationship.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jcyunpu.relationship.entity.Relationship;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface RelationshipMapper extends BaseMapper<Relationship> {

  /** 含已逻辑删除行。全局 logic-delete 下 selectById 看不到 is_deleted=1。 */
  @Select("SELECT * FROM relationship WHERE id = #{id}")
  Relationship selectAnyById(@Param("id") Long id);

  /**
   * 软删必须走原生 SQL。实体字段 isDeleted 命中全局 logic-delete-field，
   * updateById 不会把 is_deleted 写进 SET，看起来删了，库里仍是 0。
   */
  @Update(
      """
      UPDATE relationship
      SET is_deleted = 1, updated_by = #{userId}, updated_at = #{now}
      WHERE id = #{id} AND is_deleted = 0
      """)
  int markDeleted(
      @Param("id") Long id, @Param("userId") Long userId, @Param("now") LocalDateTime now);
}
