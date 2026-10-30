package com.jcyunpu.lock.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.genealogy.entity.Genealogy;
import com.jcyunpu.genealogy.service.GenealogyAccessService;
import com.jcyunpu.lock.dto.LockHolderResponse;
import com.jcyunpu.lock.dto.LockRequest;
import com.jcyunpu.user.entity.UserAccount;
import com.jcyunpu.user.mapper.UserAccountMapper;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 协作编辑锁 · 产品 §1.6 / 架构 §5.1；Redis 键 lock:{type}:{id}。
 *
 * <p>心跳 30s；Redis TTL 90s（无心跳≈断线释锁）；持锁人写才允许改。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EditLockService {

  private static final Duration LOCK_TTL = Duration.ofSeconds(90);
  private static final Set<String> ALLOWED_TYPES =
      Set.of("person", "chapter", "family_event", "family_rule", "text");

  private final StringRedisTemplate redis;
  private final ObjectMapper objectMapper;
  private final GenealogyAccessService accessService;
  private final UserAccountMapper userAccountMapper;

  public LockHolderResponse acquire(LockRequest req) {
    Long userId = requireUserId();
    Genealogy g = accessService.requireActiveWritable(req.getGenealogyId(), userId);
    String type = normalizeType(req.getResourceType());
    String rid = requireResourceId(req.getResourceId());
    String key = redisKey(type, rid);

    LockPayload existing = read(key);
    if (existing != null && !Objects.equals(existing.getUserId(), userId)) {
      throw conflict(existing);
    }

    LocalDateTime now = LocalDateTime.now();
    LockPayload payload = new LockPayload();
    payload.setGenealogyId(g.getId());
    payload.setResourceType(type);
    payload.setResourceId(rid);
    payload.setUserId(userId);
    payload.setUserName(resolveUserName(userId));
    payload.setAcquiredAt(
        existing != null && StringUtils.hasText(existing.getAcquiredAt())
            ? existing.getAcquiredAt()
            : DateTimes.format(now));
    payload.setExpireAt(DateTimes.format(now.plus(LOCK_TTL)));

    if (existing == null) {
      Boolean ok = redis.opsForValue().setIfAbsent(key, write(payload), LOCK_TTL);
      if (!Boolean.TRUE.equals(ok)) {
        LockPayload raced = read(key);
        if (raced != null && !Objects.equals(raced.getUserId(), userId)) {
          throw conflict(raced);
        }
        // 同用户并发抢锁：覆盖续租
        redis.opsForValue().set(key, write(payload), LOCK_TTL);
      }
    } else {
      redis.opsForValue().set(key, write(payload), LOCK_TTL);
    }
    return toResponse(payload, userId);
  }

  public LockHolderResponse heartbeat(LockRequest req) {
    Long userId = requireUserId();
    accessService.requireActiveAccessible(req.getGenealogyId(), userId);
    String type = normalizeType(req.getResourceType());
    String rid = requireResourceId(req.getResourceId());
    String key = redisKey(type, rid);
    LockPayload existing = read(key);
    if (existing == null) {
      throw new BizException(60003, "锁已失效，请重新进入编辑");
    }
    if (!Objects.equals(existing.getUserId(), userId)) {
      throw conflict(existing);
    }
    if (!Objects.equals(existing.getGenealogyId(), req.getGenealogyId())) {
      throw new BizException(60004, "锁与族谱不匹配");
    }
    LocalDateTime now = LocalDateTime.now();
    existing.setExpireAt(DateTimes.format(now.plus(LOCK_TTL)));
    redis.opsForValue().set(key, write(existing), LOCK_TTL);
    return toResponse(existing, userId);
  }

  public void release(LockRequest req) {
    Long userId = requireUserId();
    accessService.requireActiveAccessible(req.getGenealogyId(), userId);
    String type = normalizeType(req.getResourceType());
    String rid = requireResourceId(req.getResourceId());
    String key = redisKey(type, rid);
    LockPayload existing = read(key);
    if (existing == null) {
      return;
    }
    if (!Objects.equals(existing.getUserId(), userId)) {
      throw new BizException(60002, "仅持锁人可释放编辑锁");
    }
    redis.delete(key);
  }

  /** P1：拥有者强制接管（产品 §1.6）；主编角色 MVP 未开放 */
  public LockHolderResponse forceRelease(LockRequest req) {
    Long userId = requireUserId();
    accessService.requireOwned(req.getGenealogyId(), userId);
    String type = normalizeType(req.getResourceType());
    String rid = requireResourceId(req.getResourceId());
    String key = redisKey(type, rid);
    LockPayload existing = read(key);
    if (existing != null) {
      redis.delete(key);
      log.info(
          "[LOCK-FORCE] genealogyId={} type={} rid={} by={} wasUser={}",
          req.getGenealogyId(),
          type,
          rid,
          userId,
          existing.getUserId());
    }
    return acquire(req);
  }

  public LockHolderResponse status(Long genealogyId, String resourceType, String resourceId) {
    Long userId = requireUserId();
    accessService.requireActiveAccessible(genealogyId, userId);
    String type = normalizeType(resourceType);
    String rid = requireResourceId(resourceId);
    LockPayload existing = read(redisKey(type, rid));
    if (existing == null) {
      return null;
    }
    if (!Objects.equals(existing.getGenealogyId(), genealogyId)) {
      return null;
    }
    return toResponse(existing, userId);
  }

  /** 写路径校验：非持锁人禁止改（架构 §5.1） */
  public void requireHeldByCurrentUser(Long genealogyId, String resourceType, Long resourceId) {
    if (resourceId == null) {
      return;
    }
    Long userId = requireUserId();
    LockPayload existing = read(redisKey(normalizeType(resourceType), String.valueOf(resourceId)));
    if (existing == null) {
      throw new BizException(60003, "请先获取编辑锁再保存");
    }
    if (!Objects.equals(existing.getGenealogyId(), genealogyId)
        || !Objects.equals(existing.getUserId(), userId)) {
      throw conflict(existing);
    }
  }

  private BizException conflict(LockPayload existing) {
    String name =
        existing != null && StringUtils.hasText(existing.getUserName())
            ? existing.getUserName()
            : "其他用户";
    return new BizException(60001, "「" + name + "」正在编辑，请稍后再试");
  }

  private LockHolderResponse toResponse(LockPayload p, Long currentUserId) {
    return LockHolderResponse.builder()
        .genealogyId(p.getGenealogyId())
        .resourceType(p.getResourceType())
        .resourceId(p.getResourceId())
        .userId(p.getUserId())
        .userName(p.getUserName())
        .acquiredAt(p.getAcquiredAt())
        .expireAt(p.getExpireAt())
        .heldByMe(Objects.equals(p.getUserId(), currentUserId))
        .build();
  }

  private String normalizeType(String type) {
    if (!StringUtils.hasText(type)) {
      throw new BizException(60005, "资源类型无效");
    }
    String t = type.trim().toLowerCase(Locale.ROOT);
    if (!ALLOWED_TYPES.contains(t)) {
      throw new BizException(60005, "资源类型无效");
    }
    return t;
  }

  private String requireResourceId(String resourceId) {
    if (!StringUtils.hasText(resourceId)) {
      throw new BizException(60006, "资源 ID 无效");
    }
    return resourceId.trim();
  }

  private String redisKey(String type, String resourceId) {
    return "lock:" + type + ":" + resourceId;
  }

  private LockPayload read(String key) {
    String json = redis.opsForValue().get(key);
    if (!StringUtils.hasText(json)) {
      return null;
    }
    try {
      return objectMapper.readValue(json, LockPayload.class);
    } catch (Exception e) {
      log.warn("[LOCK] corrupt payload key={}", key);
      redis.delete(key);
      return null;
    }
  }

  private String write(LockPayload payload) {
    try {
      return objectMapper.writeValueAsString(payload);
    } catch (Exception e) {
      throw new BizException(500, "锁序列化失败");
    }
  }

  private String resolveUserName(Long userId) {
    UserAccount u = userAccountMapper.selectById(userId);
    if (u == null) {
      return "用户" + userId;
    }
    if (StringUtils.hasText(u.getNickname())) {
      return u.getNickname();
    }
    if (StringUtils.hasText(u.getPhone()) && u.getPhone().length() >= 4) {
      return "用户" + u.getPhone().substring(u.getPhone().length() - 4);
    }
    return "用户" + userId;
  }

  private Long requireUserId() {
    Long id = UserContext.getUserId();
    if (id == null) {
      throw new BizException(401, "未登录");
    }
    return id;
  }

  @Data
  public static class LockPayload {
    private Long genealogyId;
    private String resourceType;
    private String resourceId;
    private Long userId;
    private String userName;
    private String acquiredAt;
    private String expireAt;
  }
}
