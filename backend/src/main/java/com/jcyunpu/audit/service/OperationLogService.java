package com.jcyunpu.audit.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jcyunpu.audit.dto.OperationLogItemResponse;
import com.jcyunpu.audit.dto.OperationLogOperatorResponse;
import com.jcyunpu.audit.entity.OperationLog;
import com.jcyunpu.audit.mapper.OperationLogMapper;
import com.jcyunpu.common.api.PageResult;
import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.genealogy.service.GenealogyAccessService;
import com.jcyunpu.user.entity.UserAccount;
import com.jcyunpu.user.mapper.UserAccountMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 族谱侧操作日志只读 · OpenAPI §12 / 产品 §1.7.17、前台页面 12。
 * 权限：可访问该谱者（Owner/授权），对齐 GenealogyAccessService.requireActiveAccessible。
 */
@Service
@RequiredArgsConstructor
public class OperationLogService {

  private final OperationLogMapper operationLogMapper;
  private final UserAccountMapper userAccountMapper;
  private final GenealogyAccessService accessService;
  private final ObjectMapper objectMapper;

  public PageResult<OperationLogItemResponse> list(
      Long genealogyId,
      long current,
      long size,
      String logCategory,
      Long operatorUserId,
      String startDate,
      String endDate,
      String keyword) {
    Long userId = requireUserId();
    accessService.requireActiveAccessible(genealogyId, userId);

    LambdaQueryWrapper<OperationLog> q =
        new LambdaQueryWrapper<OperationLog>()
            .eq(OperationLog::getGenealogyId, genealogyId)
            .orderByDesc(OperationLog::getCreatedAt)
            .orderByDesc(OperationLog::getId);

    if (StringUtils.hasText(logCategory)) {
      q.eq(OperationLog::getLogCategory, logCategory.trim());
    }
    if (operatorUserId != null && operatorUserId > 0) {
      q.eq(OperationLog::getOperatorUserId, operatorUserId);
    }
    LocalDateTime startAt = parseStart(startDate);
    if (startAt != null) {
      q.ge(OperationLog::getCreatedAt, startAt);
    }
    LocalDateTime endAt = parseEnd(endDate);
    if (endAt != null) {
      q.le(OperationLog::getCreatedAt, endAt);
    }

    String kw = StringUtils.hasText(keyword) ? keyword.trim() : null;
    List<Long> nameMatchedIds = kw == null ? List.of() : findUserIdsByKeyword(genealogyId, kw);
    if (kw != null) {
      q.and(
          w -> {
            w.like(OperationLog::getChangeSummary, kw).or().like(OperationLog::getAction, kw);
            if (!nameMatchedIds.isEmpty()) {
              w.or().in(OperationLog::getOperatorUserId, nameMatchedIds);
            }
          });
    }

    Page<OperationLog> page = operationLogMapper.selectPage(new Page<>(current, size), q);
    Map<Long, String> nameCache = new HashMap<>();
    List<OperationLogItemResponse> records =
        page.getRecords().stream().map(l -> toItem(l, nameCache)).toList();
    return new PageResult<>(page.getCurrent(), page.getSize(), page.getTotal(), records);
  }

  public List<OperationLogOperatorResponse> listOperators(Long genealogyId) {
    Long userId = requireUserId();
    accessService.requireActiveAccessible(genealogyId, userId);

    List<OperationLog> logs =
        operationLogMapper.selectList(
            new LambdaQueryWrapper<OperationLog>()
                .eq(OperationLog::getGenealogyId, genealogyId)
                .isNotNull(OperationLog::getOperatorUserId)
                .select(OperationLog::getOperatorUserId));

    LinkedHashMap<Long, String> map = new LinkedHashMap<>();
    Map<Long, String> nameCache = new HashMap<>();
    for (OperationLog log : logs) {
      Long opId = log.getOperatorUserId();
      if (opId == null) {
        continue;
      }
      map.putIfAbsent(opId, resolveUserName(opId, nameCache));
    }
    List<OperationLogOperatorResponse> result = new ArrayList<>(map.size());
    map.forEach(
        (id, name) ->
            result.add(OperationLogOperatorResponse.builder().userId(id).displayName(name).build()));
    return result;
  }

  public OperationLogItemResponse detail(Long genealogyId, Long logId) {
    Long userId = requireUserId();
    accessService.requireActiveAccessible(genealogyId, userId);
    OperationLog log = operationLogMapper.selectById(logId);
    if (log == null || !genealogyId.equals(log.getGenealogyId())) {
      throw new BizException(27000, "操作日志不存在");
    }
    return toItem(log, new HashMap<>());
  }

  private List<Long> findUserIdsByKeyword(Long genealogyId, String kw) {
    List<OperationLog> ops =
        operationLogMapper.selectList(
            new LambdaQueryWrapper<OperationLog>()
                .eq(OperationLog::getGenealogyId, genealogyId)
                .isNotNull(OperationLog::getOperatorUserId)
                .select(OperationLog::getOperatorUserId));
    Set<Long> ids =
        ops.stream()
            .map(OperationLog::getOperatorUserId)
            .filter(Objects::nonNull)
            .collect(Collectors.toCollection(HashSet::new));
    if (ids.isEmpty()) {
      return List.of();
    }
    String needle = kw.toLowerCase(Locale.ROOT);
    List<Long> matched = new ArrayList<>();
    for (Long id : ids) {
      UserAccount u = userAccountMapper.selectById(id);
      if (u == null) {
        continue;
      }
      String nick = u.getNickname() == null ? "" : u.getNickname().toLowerCase(Locale.ROOT);
      String phone = u.getPhone() == null ? "" : u.getPhone().toLowerCase(Locale.ROOT);
      if (nick.contains(needle) || phone.contains(needle)) {
        matched.add(id);
      }
    }
    return matched;
  }

  private OperationLogItemResponse toItem(OperationLog log, Map<Long, String> nameCache) {
    String operatorName = null;
    if (log.getOperatorUserId() != null) {
      operatorName = resolveUserName(log.getOperatorUserId(), nameCache);
    } else if (log.getAdminUserId() != null) {
      operatorName = resolveUserName(log.getAdminUserId(), nameCache);
    }
    return OperationLogItemResponse.builder()
        .id(log.getId())
        .genealogyId(log.getGenealogyId())
        .projectId(log.getProjectId())
        .operatorUserId(log.getOperatorUserId())
        .operatorName(operatorName)
        .adminUserId(log.getAdminUserId())
        .logCategory(log.getLogCategory())
        .action(log.getAction())
        .targetType(log.getTargetType())
        .targetId(log.getTargetId())
        .changeSummary(log.getChangeSummary())
        .changeDetail(parseDetail(log.getChangeDetail()))
        .ipAddress(log.getIpAddress() == null ? "" : log.getIpAddress())
        .userAgent(log.getUserAgent())
        .createdAt(DateTimes.format(log.getCreatedAt()))
        .build();
  }

  private String resolveUserName(Long userId, Map<Long, String> nameCache) {
    return nameCache.computeIfAbsent(
        userId,
        id -> {
          UserAccount u = userAccountMapper.selectById(id);
          if (u == null) {
            return "用户" + id;
          }
          if (StringUtils.hasText(u.getNickname())) {
            return u.getNickname();
          }
          if (StringUtils.hasText(u.getPhone())) {
            return u.getPhone();
          }
          return "用户" + id;
        });
  }

  private Map<String, Object> parseDetail(String raw) {
    if (!StringUtils.hasText(raw)) {
      return null;
    }
    try {
      return objectMapper.readValue(raw, new TypeReference<>() {});
    } catch (Exception e) {
      return Map.of("raw", raw);
    }
  }

  private static LocalDateTime parseStart(String date) {
    if (!StringUtils.hasText(date)) {
      return null;
    }
    try {
      return LocalDate.parse(date.trim()).atStartOfDay();
    } catch (DateTimeParseException e) {
      throw new BizException(27001, "开始日期格式无效，应为 YYYY-MM-DD");
    }
  }

  private static LocalDateTime parseEnd(String date) {
    if (!StringUtils.hasText(date)) {
      return null;
    }
    try {
      return LocalDate.parse(date.trim()).atTime(23, 59, 59);
    } catch (DateTimeParseException e) {
      throw new BizException(27001, "结束日期格式无效，应为 YYYY-MM-DD");
    }
  }

  private Long requireUserId() {
    Long id = UserContext.getUserId();
    if (id == null) {
      throw new BizException(401, "未登录");
    }
    return id;
  }
}
