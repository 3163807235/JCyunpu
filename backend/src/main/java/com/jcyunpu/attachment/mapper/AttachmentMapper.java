package com.jcyunpu.attachment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jcyunpu.attachment.entity.Attachment;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AttachmentMapper extends BaseMapper<Attachment> {

  @Select(
      """
      SELECT * FROM attachment
      WHERE is_deleted = 1
        AND purged_at IS NULL
        AND deleted_at IS NOT NULL
        AND deleted_at <= #{cutoff}
      ORDER BY id ASC
      LIMIT #{limit}
      """)
  List<Attachment> selectExpiredTrash(
      @Param("cutoff") LocalDateTime cutoff, @Param("limit") int limit);
}
