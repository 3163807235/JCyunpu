package com.jcyunpu.share.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.genealogy.entity.Genealogy;
import com.jcyunpu.genealogy.mapper.GenealogyMapper;
import com.jcyunpu.genealogy.service.GenealogyAccessService;
import com.jcyunpu.person.entity.Person;
import com.jcyunpu.person.mapper.PersonMapper;
import com.jcyunpu.quota.service.QuotaService;
import com.jcyunpu.share.dto.CreateShareLinkRequest;
import com.jcyunpu.share.dto.ShareLinkItemResponse;
import com.jcyunpu.share.dto.SharePublicViewResponse;
import com.jcyunpu.share.entity.ShareLink;
import com.jcyunpu.share.mapper.ShareLinkMapper;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 族内只读分享 · 产品 §1.8.6；OpenAPI §9 share
 */
@Service
@RequiredArgsConstructor
public class ShareLinkService {

  private static final SecureRandom RANDOM = new SecureRandom();

  private final ShareLinkMapper shareLinkMapper;
  private final GenealogyAccessService accessService;
  private final GenealogyMapper genealogyMapper;
  private final PersonMapper personMapper;
  private final QuotaService quotaService;

  public List<ShareLinkItemResponse> list(Long genealogyId) {
    Long userId = requireUserId();
    accessService.requireOwned(genealogyId, userId);
    return shareLinkMapper
        .selectList(
            new LambdaQueryWrapper<ShareLink>()
                .eq(ShareLink::getGenealogyId, genealogyId)
                .orderByDesc(ShareLink::getId))
        .stream()
        .map(this::toItem)
        .toList();
  }

  @Transactional
  public ShareLinkItemResponse create(Long genealogyId, CreateShareLinkRequest req) {
    Long userId = requireUserId();
    Genealogy g = accessService.requireOwned(genealogyId, userId);
    quotaService.requireActiveSubscription(g.getTenantId());
    int days = req.getExpireDays() == null ? 90 : req.getExpireDays();
    if (days != 0 && days != 7 && days != 30 && days != 90) {
      throw new BizException(26020, "有效期仅支持 7/30/90 天或永久");
    }

    LocalDateTime now = LocalDateTime.now();
    // 同谱仅保留一条有效链：生成新链时撤销旧链（对齐前端 Mock）
    List<ShareLink> active =
        shareLinkMapper.selectList(
            new LambdaQueryWrapper<ShareLink>()
                .eq(ShareLink::getGenealogyId, genealogyId)
                .isNull(ShareLink::getRevokedAt));
    for (ShareLink old : active) {
      if (old.getExpireAt() != null && old.getExpireAt().isBefore(now)) {
        continue;
      }
      old.setRevokedAt(now);
      shareLinkMapper.updateById(old);
    }

    ShareLink link = new ShareLink();
    link.setGenealogyId(genealogyId);
    link.setToken(randomToken());
    link.setCreatedBy(userId);
    link.setExpireAt(days == 0 ? null : now.plusDays(days));
    link.setAccessCount(0);
    link.setCreatedAt(now);
    shareLinkMapper.insert(link);
    return toItem(link);
  }

  @Transactional
  public void revoke(Long genealogyId, Long shareId) {
    Long userId = requireUserId();
    accessService.requireOwned(genealogyId, userId);
    ShareLink link = shareLinkMapper.selectById(shareId);
    if (link == null || !genealogyId.equals(link.getGenealogyId())) {
      throw new BizException(26021, "分享链接不存在");
    }
    if (link.getRevokedAt() != null) {
      throw new BizException(26022, "链接已撤销");
    }
    link.setRevokedAt(LocalDateTime.now());
    shareLinkMapper.updateById(link);
  }

  @Transactional
  public SharePublicViewResponse publicView(String token) {
    if (token == null || token.isBlank()) {
      throw new BizException(26023, "分享链接无效");
    }
    ShareLink link =
        shareLinkMapper.selectOne(
            new LambdaQueryWrapper<ShareLink>().eq(ShareLink::getToken, token.trim()).last("LIMIT 1"));
    if (link == null) {
      throw new BizException(26023, "分享链接无效");
    }
    LocalDateTime now = LocalDateTime.now();
    if (link.getRevokedAt() != null) {
      throw new BizException(26024, "分享链接已撤销");
    }
    if (link.getExpireAt() != null && link.getExpireAt().isBefore(now)) {
      throw new BizException(26025, "分享链接已过期");
    }

    link.setAccessCount((link.getAccessCount() == null ? 0 : link.getAccessCount()) + 1);
    link.setLastAccessAt(now);
    shareLinkMapper.updateById(link);

    Genealogy g = genealogyMapper.selectById(link.getGenealogyId());
    if (g == null || (g.getStatus() != null && g.getStatus() == 3) || g.getDeletedAt() != null) {
      throw new BizException(26026, "族谱不存在或已删除");
    }

    Map<String, Object> genealogy = new LinkedHashMap<>();
    genealogy.put("id", g.getId());
    genealogy.put("name", g.getName());
    genealogy.put("surname", g.getSurname());
    genealogy.put("hallName", g.getTanghao());
    genealogy.put("ancestor", g.getShizuName());
    genealogy.put("privacy", g.getPrivacyMode());
    genealogy.put("livingDesensitize", g.getLivingDesensitize());

    List<Person> persons =
        personMapper.selectList(
            new LambdaQueryWrapper<Person>()
                .eq(Person::getGenealogyId, g.getId())
                .eq(Person::getIsDeleted, 0)
                .orderByAsc(Person::getGeneration)
                .orderByAsc(Person::getId));
    List<Map<String, Object>> publicPersons = new ArrayList<>();
    for (Person p : persons) {
      if (p.getPrivacyLevel() != null && p.getPrivacyLevel() == 3) {
        continue;
      }
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("id", p.getId());
      row.put("personNo", p.getPersonNo());
      row.put("generation", p.getGeneration());
      row.put("nameWei", p.getNameWei());
      row.put("gender", p.getGender());
      boolean alive = p.getIsAlive() != null && p.getIsAlive() == 1;
      row.put("birthDate", desensitizeBirth(p.getBirthDate(), alive));
      row.put("deathDate", alive ? null : p.getDeathDate());
      row.put("isAlive", alive ? 1 : 0);
      row.put("zibei", p.getZibei());
      publicPersons.add(row);
    }

    return SharePublicViewResponse.builder()
        .genealogy(genealogy)
        .persons(publicPersons)
        .rules(List.of())
        .events(List.of())
        .readonly(true)
        .build();
  }

  /** 访客按最严格脱敏（§1.8.2 / Mock 对齐） */
  private static String desensitizeBirth(String birthDate, boolean alive) {
    if (birthDate == null || !alive) {
      return birthDate;
    }
    return "生卒已脱敏";
  }

  private ShareLinkItemResponse toItem(ShareLink link) {
    return ShareLinkItemResponse.builder()
        .id(link.getId())
        .genealogyId(link.getGenealogyId())
        .token(link.getToken())
        .expireAt(DateTimes.format(link.getExpireAt()))
        .revokedAt(DateTimes.format(link.getRevokedAt()))
        .createdBy(link.getCreatedBy())
        .createdAt(DateTimes.format(link.getCreatedAt()))
        .accessCount(link.getAccessCount() == null ? 0 : link.getAccessCount())
        .lastAccessAt(DateTimes.format(link.getLastAccessAt()))
        .build();
  }

  private static String randomToken() {
    byte[] buf = new byte[24];
    RANDOM.nextBytes(buf);
    return HexFormat.of().formatHex(buf);
  }

  private Long requireUserId() {
    Long userId = UserContext.getUserId();
    if (userId == null) {
      throw new BizException(401, "未登录");
    }
    return userId;
  }
}
