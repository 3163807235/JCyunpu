package com.jcyunpu.selfprofile.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.genealogy.entity.Genealogy;
import com.jcyunpu.genealogy.service.GenealogyAccessService;
import com.jcyunpu.person.dto.PersonItemResponse;
import com.jcyunpu.person.entity.Person;
import com.jcyunpu.person.mapper.PersonMapper;
import com.jcyunpu.project.entity.Project;
import com.jcyunpu.project.service.ProjectService;
import com.jcyunpu.quota.service.QuotaService;
import com.jcyunpu.selfprofile.dto.ClaimRequest;
import com.jcyunpu.selfprofile.dto.SelfProfileUpdateRequest;
import com.jcyunpu.selfprofile.dto.SelfProfileViews.Candidate;
import com.jcyunpu.selfprofile.dto.SelfProfileViews.ChangeItem;
import com.jcyunpu.selfprofile.dto.SelfProfileViews.ClaimItem;
import com.jcyunpu.selfprofile.dto.SelfProfileViews.Profile;
import com.jcyunpu.selfprofile.dto.SelfProfileViews.SaveResult;
import com.jcyunpu.selfprofile.entity.PersonBinding;
import com.jcyunpu.selfprofile.entity.PersonClaim;
import com.jcyunpu.selfprofile.entity.PersonSelfChange;
import com.jcyunpu.selfprofile.mapper.PersonBindingMapper;
import com.jcyunpu.selfprofile.mapper.PersonClaimMapper;
import com.jcyunpu.selfprofile.mapper.PersonSelfChangeMapper;
import com.jcyunpu.user.entity.UserAccount;
import com.jcyunpu.user.mapper.UserAccountMapper;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** 本人认领与字/号/籍贯/传记维护。世系字段不在此服务写入。 */
@Service
@RequiredArgsConstructor
public class SelfProfileService {

  private static final int PENDING = 0;
  private static final int APPROVED = 1;
  private static final int REJECTED = 2;
  private static final int CANCELLED = 3;

  private final GenealogyAccessService accessService;
  private final ProjectService projectService;
  private final QuotaService quotaService;
  private final PersonMapper personMapper;
  private final PersonBindingMapper bindingMapper;
  private final PersonClaimMapper claimMapper;
  private final PersonSelfChangeMapper changeMapper;
  private final UserAccountMapper userAccountMapper;

  public Profile mine(Long genealogyId) {
    Long userId = requireUser();
    accessService.requireActiveAccessible(genealogyId, userId);
    PersonBinding binding = findBinding(genealogyId, userId);
    Person person = binding == null ? null : loadPerson(genealogyId, binding.getPersonId());
    return Profile.builder()
        .mode(modeOf(genealogyId))
        .bound(person != null)
        .person(person == null ? null : toPerson(person))
        .pendingClaim(toClaim(findPendingClaim(genealogyId, userId)))
        .pendingChange(toChange(findPendingChange(genealogyId, userId)))
        .build();
  }

  public List<Candidate> candidates(Long genealogyId, String keyword) {
    Long userId = requireUser();
    accessService.requireActiveAccessible(genealogyId, userId);
    if (!StringUtils.hasText(keyword)) {
      throw new BizException(26102, "请输入名讳后再查找");
    }
    String kw = keyword.trim();
    Set<Long> boundIds = boundPersonIds(genealogyId);
    LambdaQueryWrapper<Person> q =
        new LambdaQueryWrapper<Person>()
            .eq(Person::getGenealogyId, genealogyId)
            .eq(Person::getIsAlive, 1)
            .like(Person::getNameWei, kw)
            .orderByAsc(Person::getGeneration)
            .orderByAsc(Person::getId)
            .last("LIMIT 20");
    return personMapper.selectList(q).stream()
        .filter(p -> !boundIds.contains(p.getId()))
        .map(
            p ->
                Candidate.builder()
                    .id(p.getId())
                    .nameWei(p.getNameWei() == null ? "" : p.getNameWei())
                    .generation(p.getGeneration())
                    .gender(p.getGender() == null ? 0 : p.getGender())
                    .build())
        .toList();
  }

  @Transactional
  public ClaimItem submitClaim(Long genealogyId, ClaimRequest req) {
    Long userId = requireUser();
    Genealogy g = accessService.requireActiveAccessible(genealogyId, userId);
    quotaService.requireActiveSubscription(g.getTenantId());
    if (findBinding(genealogyId, userId) != null) {
      throw new BizException(26104, "你已认领人物，请先解除后再申请");
    }
    Person person = requireClaimable(genealogyId, req.getPersonId());
    PersonClaim previous = findPendingClaim(genealogyId, userId);
    if (previous != null) {
      previous.setStatus(CANCELLED);
      previous.setUpdatedAt(LocalDateTime.now());
      claimMapper.updateById(previous);
    }
    LocalDateTime now = LocalDateTime.now();
    PersonClaim claim = new PersonClaim();
    claim.setGenealogyId(genealogyId);
    claim.setUserId(userId);
    claim.setPersonId(person.getId());
    claim.setNote(trimToNull(req.getNote()));
    claim.setStatus(PENDING);
    claim.setCreatedAt(now);
    claim.setUpdatedAt(now);
    claimMapper.insert(claim);
    return toClaim(claim);
  }

  @Transactional
  public void unbind(Long genealogyId, Long targetUserId) {
    Long userId = requireUser();
    Genealogy g = accessService.requireActiveAccessible(genealogyId, userId);
    Long target = targetUserId == null ? userId : targetUserId;
    if (!userId.equals(target) && !userId.equals(g.getOwnerUserId())) {
      throw new BizException(26106, "仅本人或拥有者可解除认领");
    }
    PersonBinding binding = findBinding(genealogyId, target);
    if (binding == null) {
      throw new BizException(26107, "尚未认领人物");
    }
    bindingMapper.deleteById(binding.getId());
    PersonSelfChange pending = findPendingChange(genealogyId, target);
    if (pending != null) {
      pending.setStatus(REJECTED);
      pending.setReviewedBy(userId);
      pending.setReviewedAt(LocalDateTime.now());
      pending.setUpdatedAt(LocalDateTime.now());
      changeMapper.updateById(pending);
    }
  }

  @Transactional
  public SaveResult save(Long genealogyId, SelfProfileUpdateRequest req) {
    Long userId = requireUser();
    Genealogy g = accessService.requireActiveAccessible(genealogyId, userId);
    quotaService.requireActiveSubscription(g.getTenantId());
    PersonBinding binding = findBinding(genealogyId, userId);
    if (binding == null) {
      throw new BizException(26107, "尚未认领人物");
    }
    Person person = loadPerson(genealogyId, binding.getPersonId());
    if (person == null) {
      throw new BizException(26107, "认领的人物已不存在");
    }
    boolean revision = projectService.findActive(genealogyId) != null;
    if (!revision) {
      applyRequest(person, req, userId, genealogyId);
      return SaveResult.builder().mode("maintenance").applied(true).build();
    }
    PersonSelfChange pending = findPendingChange(genealogyId, userId);
    LocalDateTime now = LocalDateTime.now();
    if (pending == null) {
      pending = new PersonSelfChange();
      pending.setGenealogyId(genealogyId);
      pending.setUserId(userId);
      pending.setPersonId(person.getId());
      pending.setStatus(PENDING);
      pending.setCreatedAt(now);
    }
    copyRequest(pending, req);
    pending.setUpdatedAt(now);
    if (pending.getId() == null) {
      changeMapper.insert(pending);
    } else {
      changeMapper.updateById(pending);
    }
    return SaveResult.builder()
        .mode("revision")
        .applied(false)
        .pendingChangeId(pending.getId())
        .build();
  }

  public List<ClaimItem> listClaims(Long genealogyId) {
    requireCommittee(genealogyId);
    return claimMapper
        .selectList(
            new LambdaQueryWrapper<PersonClaim>()
                .eq(PersonClaim::getGenealogyId, genealogyId)
                .eq(PersonClaim::getStatus, PENDING)
                .orderByAsc(PersonClaim::getId))
        .stream()
        .map(this::toClaim)
        .toList();
  }

  public List<ChangeItem> listChanges(Long genealogyId) {
    requireCommittee(genealogyId);
    return changeMapper
        .selectList(
            new LambdaQueryWrapper<PersonSelfChange>()
                .eq(PersonSelfChange::getGenealogyId, genealogyId)
                .eq(PersonSelfChange::getStatus, PENDING)
                .orderByAsc(PersonSelfChange::getId))
        .stream()
        .map(this::toChange)
        .toList();
  }

  @Transactional
  public void approveClaim(Long genealogyId, Long claimId) {
    Long reviewer = requireCommittee(genealogyId);
    PersonClaim claim = requirePendingClaim(genealogyId, claimId);
    if (findBinding(genealogyId, claim.getUserId()) != null) {
      throw new BizException(26104, "该账号已认领人物");
    }
    Person person = requireClaimable(genealogyId, claim.getPersonId());
    LocalDateTime now = LocalDateTime.now();
    PersonBinding binding = new PersonBinding();
    binding.setGenealogyId(genealogyId);
    binding.setUserId(claim.getUserId());
    binding.setPersonId(person.getId());
    binding.setBoundBy(reviewer);
    binding.setBoundAt(now);
    binding.setCreatedAt(now);
    bindingMapper.insert(binding);
    claim.setStatus(APPROVED);
    claim.setReviewedBy(reviewer);
    claim.setReviewedAt(now);
    claim.setUpdatedAt(now);
    claimMapper.updateById(claim);
  }

  @Transactional
  public void rejectClaim(Long genealogyId, Long claimId) {
    Long reviewer = requireCommittee(genealogyId);
    PersonClaim claim = requirePendingClaim(genealogyId, claimId);
    LocalDateTime now = LocalDateTime.now();
    claim.setStatus(REJECTED);
    claim.setReviewedBy(reviewer);
    claim.setReviewedAt(now);
    claim.setUpdatedAt(now);
    claimMapper.updateById(claim);
  }

  @Transactional
  public void approveChange(Long genealogyId, Long changeId) {
    Long reviewer = requireCommittee(genealogyId);
    Genealogy g = accessService.requireActive(genealogyId);
    quotaService.requireActiveSubscription(g.getTenantId());
    PersonSelfChange change = requirePendingChange(genealogyId, changeId);
    PersonBinding binding = findBinding(genealogyId, change.getUserId());
    if (binding == null || !binding.getPersonId().equals(change.getPersonId())) {
      throw new BizException(26107, "认领已解除，无法写入");
    }
    Person person = loadPerson(genealogyId, change.getPersonId());
    if (person == null) {
      throw new BizException(26107, "人物已不存在");
    }
    applyChange(person, change, reviewer, genealogyId);
    LocalDateTime now = LocalDateTime.now();
    change.setStatus(APPROVED);
    change.setReviewedBy(reviewer);
    change.setReviewedAt(now);
    change.setUpdatedAt(now);
    changeMapper.updateById(change);
  }

  @Transactional
  public void rejectChange(Long genealogyId, Long changeId) {
    Long reviewer = requireCommittee(genealogyId);
    PersonSelfChange change = requirePendingChange(genealogyId, changeId);
    LocalDateTime now = LocalDateTime.now();
    change.setStatus(REJECTED);
    change.setReviewedBy(reviewer);
    change.setReviewedAt(now);
    change.setUpdatedAt(now);
    changeMapper.updateById(change);
  }

  private void copyRequest(PersonSelfChange row, SelfProfileUpdateRequest req) {
    row.setNameWei(blankToEmpty(req.getNameWei()));
    row.setNameZi(blankToEmpty(req.getNameZi()));
    row.setNameHao(blankToEmpty(req.getNameHao()));
    row.setXingdi(blankToEmpty(req.getXingdi()));
    row.setZibei(blankToEmpty(req.getZibei()));
    row.setGender(req.getGender() == null ? 0 : req.getGender());
    row.setIsAlive(req.getIsAlive() == null ? 1 : req.getIsAlive());
    row.setBirthDate(blankToEmpty(req.getBirthDate()));
    row.setDeathDate(blankToEmpty(req.getDeathDate()));
    row.setNativePlace(blankToEmpty(req.getNativePlace()));
    row.setBurialPlace(blankToEmpty(req.getBurialPlace()));
    row.setBiography(blankToEmpty(req.getBiography()));
  }

  private void applyRequest(Person person, SelfProfileUpdateRequest req, Long operatorId, Long genealogyId) {
    person.setNameWei(blankToEmpty(req.getNameWei()));
    person.setNameZi(blankToEmpty(req.getNameZi()));
    person.setNameHao(blankToEmpty(req.getNameHao()));
    person.setXingdi(blankToEmpty(req.getXingdi()));
    person.setZibei(blankToEmpty(req.getZibei()));
    person.setGender(req.getGender() == null ? 0 : req.getGender());
    person.setIsAlive(req.getIsAlive() == null ? 1 : req.getIsAlive());
    person.setBirthDate(blankToEmpty(req.getBirthDate()));
    person.setDeathDate(blankToEmpty(req.getDeathDate()));
    person.setNativePlace(blankToEmpty(req.getNativePlace()));
    person.setBurialPlace(blankToEmpty(req.getBurialPlace()));
    person.setBiography(blankToEmpty(req.getBiography()));
    stampPersonWrite(person, operatorId, genealogyId);
  }

  private void applyChange(Person person, PersonSelfChange change, Long operatorId, Long genealogyId) {
    person.setNameWei(blankToEmpty(change.getNameWei()));
    person.setNameZi(blankToEmpty(change.getNameZi()));
    person.setNameHao(blankToEmpty(change.getNameHao()));
    person.setXingdi(blankToEmpty(change.getXingdi()));
    person.setZibei(blankToEmpty(change.getZibei()));
    person.setGender(change.getGender() == null ? 0 : change.getGender());
    person.setIsAlive(change.getIsAlive() == null ? 1 : change.getIsAlive());
    person.setBirthDate(blankToEmpty(change.getBirthDate()));
    person.setDeathDate(blankToEmpty(change.getDeathDate()));
    person.setNativePlace(blankToEmpty(change.getNativePlace()));
    person.setBurialPlace(blankToEmpty(change.getBurialPlace()));
    person.setBiography(blankToEmpty(change.getBiography()));
    stampPersonWrite(person, operatorId, genealogyId);
  }

  private void stampPersonWrite(Person person, Long operatorId, Long genealogyId) {
    Integer beforeReview = person.getReviewStatus();
    Integer changed = person.getIsChangedSinceArchive();
    if (changed == null || changed == 0) {
      person.setIsChangedSinceArchive(2);
    }
    Project active = projectService.findActive(genealogyId);
    Integer stage = active == null ? null : active.getCurrentStage();
    boolean inReviewOrLayout = stage != null && (stage == 3 || stage == 4);
    if (inReviewOrLayout && beforeReview != null && beforeReview == 1) {
      person.setReviewStatus(0);
    }
    person.setUpdatedBy(operatorId);
    person.setUpdatedAt(LocalDateTime.now());
    personMapper.updateById(person);
    if (inReviewOrLayout) {
      projectService.onLivePersonChanged(genealogyId);
    }
  }

  private Long requireCommittee(Long genealogyId) {
    Long userId = requireUser();
    Genealogy g = accessService.requireActive(genealogyId);
    accessService.requireWritable(g, userId);
    return userId;
  }

  private Person requireClaimable(Long genealogyId, Long personId) {
    Person person = loadPerson(genealogyId, personId);
    if (person == null || person.getIsAlive() == null || person.getIsAlive() != 1) {
      throw new BizException(26103, "只能认领在世且未删除的人物");
    }
    if (boundPersonIds(genealogyId).contains(person.getId())) {
      throw new BizException(26103, "该人物已被认领");
    }
    return person;
  }

  private PersonClaim requirePendingClaim(Long genealogyId, Long claimId) {
    PersonClaim claim = claimMapper.selectById(claimId);
    if (claim == null || !genealogyId.equals(claim.getGenealogyId())) {
      throw new BizException(26105, "认领申请不存在");
    }
    if (claim.getStatus() == null || claim.getStatus() != PENDING) {
      throw new BizException(26109, "该申请已处理");
    }
    return claim;
  }

  private PersonSelfChange requirePendingChange(Long genealogyId, Long changeId) {
    PersonSelfChange change = changeMapper.selectById(changeId);
    if (change == null || !genealogyId.equals(change.getGenealogyId())) {
      throw new BizException(26105, "资料申请不存在");
    }
    if (change.getStatus() == null || change.getStatus() != PENDING) {
      throw new BizException(26109, "该申请已处理");
    }
    return change;
  }

  private String modeOf(Long genealogyId) {
    return projectService.findActive(genealogyId) == null ? "maintenance" : "revision";
  }

  private PersonBinding findBinding(Long genealogyId, Long userId) {
    return bindingMapper.selectOne(
        new LambdaQueryWrapper<PersonBinding>()
            .eq(PersonBinding::getGenealogyId, genealogyId)
            .eq(PersonBinding::getUserId, userId)
            .last("LIMIT 1"));
  }

  private PersonClaim findPendingClaim(Long genealogyId, Long userId) {
    return claimMapper.selectOne(
        new LambdaQueryWrapper<PersonClaim>()
            .eq(PersonClaim::getGenealogyId, genealogyId)
            .eq(PersonClaim::getUserId, userId)
            .eq(PersonClaim::getStatus, PENDING)
            .orderByDesc(PersonClaim::getId)
            .last("LIMIT 1"));
  }

  private PersonSelfChange findPendingChange(Long genealogyId, Long userId) {
    return changeMapper.selectOne(
        new LambdaQueryWrapper<PersonSelfChange>()
            .eq(PersonSelfChange::getGenealogyId, genealogyId)
            .eq(PersonSelfChange::getUserId, userId)
            .eq(PersonSelfChange::getStatus, PENDING)
            .orderByDesc(PersonSelfChange::getId)
            .last("LIMIT 1"));
  }

  private Set<Long> boundPersonIds(Long genealogyId) {
    List<PersonBinding> rows =
        bindingMapper.selectList(
            new LambdaQueryWrapper<PersonBinding>().eq(PersonBinding::getGenealogyId, genealogyId));
    Set<Long> ids = new HashSet<>();
    for (PersonBinding row : rows) {
      if (row.getPersonId() != null) {
        ids.add(row.getPersonId());
      }
    }
    return ids;
  }

  private Person loadPerson(Long genealogyId, Long personId) {
    if (personId == null) {
      return null;
    }
    Person person = personMapper.selectById(personId);
    if (person == null || !genealogyId.equals(person.getGenealogyId())) {
      return null;
    }
    return person;
  }

  private ClaimItem toClaim(PersonClaim claim) {
    if (claim == null) {
      return null;
    }
    Person person = loadPerson(claim.getGenealogyId(), claim.getPersonId());
    return ClaimItem.builder()
        .id(claim.getId())
        .userId(claim.getUserId())
        .userLabel(userLabel(claim.getUserId()))
        .personId(claim.getPersonId())
        .personName(person == null ? "" : person.getNameWei())
        .generation(person == null ? null : person.getGeneration())
        .note(claim.getNote())
        .status(claim.getStatus())
        .createdAt(DateTimes.format(claim.getCreatedAt()))
        .build();
  }

  private ChangeItem toChange(PersonSelfChange change) {
    if (change == null) {
      return null;
    }
    Person person = loadPerson(change.getGenealogyId(), change.getPersonId());
    return ChangeItem.builder()
        .id(change.getId())
        .userId(change.getUserId())
        .userLabel(userLabel(change.getUserId()))
        .personId(change.getPersonId())
        .personName(person == null ? "" : person.getNameWei())
        .nameWei(change.getNameWei())
        .nameZi(change.getNameZi())
        .nameHao(change.getNameHao())
        .xingdi(change.getXingdi())
        .zibei(change.getZibei())
        .gender(change.getGender())
        .isAlive(change.getIsAlive())
        .birthDate(change.getBirthDate())
        .deathDate(change.getDeathDate())
        .nativePlace(change.getNativePlace())
        .burialPlace(change.getBurialPlace())
        .biography(change.getBiography())
        .status(change.getStatus())
        .createdAt(DateTimes.format(change.getCreatedAt()))
        .build();
  }

  private PersonItemResponse toPerson(Person p) {
    return PersonItemResponse.builder()
        .id(p.getId())
        .genealogyId(p.getGenealogyId())
        .personNo(p.getPersonNo())
        .generation(p.getGeneration())
        .nameWei(p.getNameWei() == null ? "" : p.getNameWei())
        .nameZi(p.getNameZi())
        .nameHao(p.getNameHao())
        .xingdi(p.getXingdi())
        .zibei(p.getZibei())
        .gender(p.getGender() == null ? 0 : p.getGender())
        .birthDate(p.getBirthDate())
        .deathDate(p.getDeathDate())
        .isAlive(p.getIsAlive() == null ? 1 : p.getIsAlive())
        .nativePlace(p.getNativePlace())
        .burialPlace(p.getBurialPlace())
        .biography(p.getBiography())
        .reviewStatus(p.getReviewStatus() == null ? 0 : p.getReviewStatus())
        .isChangedSinceArchive(
            p.getIsChangedSinceArchive() == null ? 0 : p.getIsChangedSinceArchive())
        .build();
  }

  private String userLabel(Long userId) {
    if (userId == null) {
      return "";
    }
    UserAccount user = userAccountMapper.selectById(userId);
    if (user == null) {
      return "用户" + userId;
    }
    if (StringUtils.hasText(user.getNickname())) {
      return user.getNickname();
    }
    return maskPhone(user.getPhone());
  }

  private static String maskPhone(String phone) {
    if (!StringUtils.hasText(phone) || phone.length() < 7) {
      return "族员";
    }
    return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
  }

  private static String trimToNull(String s) {
    if (!StringUtils.hasText(s)) {
      return null;
    }
    return s.trim();
  }

  private static String blankToEmpty(String s) {
    return s == null ? "" : s.trim();
  }

  private static Long requireUser() {
    Long userId = UserContext.getUserId();
    if (userId == null) {
      throw new BizException(26101, "请先登录");
    }
    return userId;
  }
}
