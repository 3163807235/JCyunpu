package com.jcyunpu.person.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jcyunpu.person.entity.Person;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PersonMapper extends BaseMapper<Person> {

  /** 绕过全局 logic-delete，查出回收站中已到期未释额的人物 */
  @Select(
      """
      SELECT * FROM person
      WHERE is_deleted = 1
        AND purged_at IS NULL
        AND deleted_at IS NOT NULL
        AND deleted_at <= #{cutoff}
      ORDER BY id ASC
      LIMIT #{limit}
      """)
  List<Person> selectExpiredTrash(@Param("cutoff") LocalDateTime cutoff, @Param("limit") int limit);

  @Update(
      """
      UPDATE person SET purged_at = #{purgedAt}, updated_at = #{updatedAt}
      WHERE id = #{id} AND is_deleted = 1 AND purged_at IS NULL
      """)
  int markPurged(
      @Param("id") Long id,
      @Param("purgedAt") LocalDateTime purgedAt,
      @Param("updatedAt") LocalDateTime updatedAt);

  @Select(
      """
      SELECT * FROM person
      WHERE genealogy_id = #{genealogyId}
        AND is_deleted = 1
        AND purged_at IS NULL
      ORDER BY id DESC
      """)
  List<Person> selectTrashByGenealogy(@Param("genealogyId") Long genealogyId);

  @Select("SELECT * FROM person WHERE id = #{id}")
  Person selectAnyById(@Param("id") Long id);

  @Update(
      """
      UPDATE person
      SET is_deleted = 1, deleted_at = #{deletedAt}, updated_at = #{updatedAt}, updated_by = #{updatedBy}
      WHERE id = #{id} AND (is_deleted = 0 OR is_deleted IS NULL)
      """)
  int softDeleteById(
      @Param("id") Long id,
      @Param("deletedAt") LocalDateTime deletedAt,
      @Param("updatedBy") Long updatedBy,
      @Param("updatedAt") LocalDateTime updatedAt);

  @Update(
      """
      UPDATE person
      SET is_deleted = 0, deleted_at = NULL, updated_at = #{updatedAt}, updated_by = #{updatedBy}
      WHERE id = #{id} AND is_deleted = 1 AND purged_at IS NULL
      """)
  int restoreFromTrash(
      @Param("id") Long id,
      @Param("updatedBy") Long updatedBy,
      @Param("updatedAt") LocalDateTime updatedAt);

  @Update("DELETE FROM person WHERE id = #{id} AND is_deleted = 1")
  int physicalDeleteTrash(@Param("id") Long id);
}
