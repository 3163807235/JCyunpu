package com.jcyunpu.person.service;

import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.genealogy.entity.Genealogy;
import com.jcyunpu.genealogy.service.GenealogyAccessService;
import com.jcyunpu.person.dto.PersonFormRequest;
import com.jcyunpu.person.dto.PersonImportRequest;
import com.jcyunpu.person.dto.PersonImportResultResponse;
import com.jcyunpu.person.dto.PersonImportRowRequest;
import com.jcyunpu.person.dto.PersonItemResponse;
import com.jcyunpu.quota.service.QuotaService;
import com.jcyunpu.relationship.dto.RelationCreateRequest;
import com.jcyunpu.relationship.service.RelationshipService;
import com.jcyunpu.subscription.entity.Subscription;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

// Person batch import (product 1.10.1 / OpenAPI persons/import). Partial success, no whole-batch rollback.
@Service
@RequiredArgsConstructor
public class PersonImportService {

  private static final int MAX_IMPORT_ROWS = 1000;

  private final GenealogyAccessService accessService;
  private final QuotaService quotaService;
  private final PersonService personService;
  private final RelationshipService relationshipService;

  public PersonImportResultResponse importPersons(Long genealogyId, PersonImportRequest req) {
    Long userId = requireUserId();
    Genealogy g = accessService.requireActiveWritable(genealogyId, userId);
    quotaService.requireActiveSubscription(g.getTenantId());

    List<PersonImportRowRequest> raw =
        req == null || req.getRows() == null ? List.of() : req.getRows();
    if (raw.isEmpty()) {
      throw new BizException(23020, "导入数据为空");
    }
    if (raw.size() > MAX_IMPORT_ROWS) {
      throw new BizException(23021, "单次导入上限 " + MAX_IMPORT_ROWS + " 行，请分批导入");
    }

    List<String> errors = new ArrayList<>();
    List<PersonImportRowRequest> accepted = precheckRows(raw, errors);

    Subscription sub = quotaService.requireActiveSubscription(g.getTenantId());
    int used = sub.getPersonUsed() == null ? 0 : sub.getPersonUsed();
    int limit = sub.getPersonQuota() == null ? 0 : sub.getPersonQuota();
    int remaining = Math.max(0, limit - used);
    int preFailedCount = Math.max(0, raw.size() - accepted.size());
    if (remaining <= 0 && !accepted.isEmpty()) {
      for (PersonImportRowRequest row : accepted) {
        errors.add(labelOf(row) + "：人物额度已用尽，请先扩容");
      }
      return PersonImportResultResponse.builder()
          .success(0)
          .failed(preFailedCount + accepted.size())
          .errors(errors)
          .build();
    }

    Map<String, Long> noToId = new LinkedHashMap<>();
    int successCount = 0;
    int failedCount = preFailedCount;

    for (PersonImportRowRequest row : accepted) {
      try {
        PersonFormRequest form = prepareForm(row);
        PersonItemResponse created = personService.create(genealogyId, form);
        if (StringUtils.hasText(row.getPersonNo())) {
          noToId.put(row.getPersonNo().trim(), created.getId());
        }
        successCount++;
      } catch (BizException e) {
        failedCount++;
        errors.add(labelOf(row) + "：" + e.getMessage());
      } catch (Exception e) {
        failedCount++;
        errors.add(labelOf(row) + "：" + (e.getMessage() == null ? "创建失败" : e.getMessage()));
      }
    }

    Set<String> spousePairs = new HashSet<String>();
    for (PersonImportRowRequest row : accepted) {
      String no = trimToNull(row.getPersonNo());
      if (!StringUtils.hasText(no)) {
        continue;
      }
      Long childId = noToId.get(no);
      if (childId == null) {
        continue;
      }
      try {
        linkParent(genealogyId, childId, row.getFatherNo(), "father", noToId);
        linkParent(genealogyId, childId, row.getMotherNo(), "mother", noToId);
        if (row.getSpouseNos() != null) {
          for (String sn : row.getSpouseNos()) {
            String spouseNo = trimToNull(sn);
            if (!StringUtils.hasText(spouseNo)) {
              continue;
            }
            Long spouseId = noToId.get(spouseNo);
            if (spouseId == null) {
              continue;
            }
            String pairKey =
                childId < spouseId ? childId + "-" + spouseId : spouseId + "-" + childId;
            if (!spousePairs.add(pairKey)) {
              continue;
            }
            createRelation(genealogyId, childId, spouseId, "spouse");
          }
        }
      } catch (BizException e) {
        errors.add(labelOf(row) + "：关系挂接失败 " + e.getMessage());
      } catch (Exception e) {
        errors.add(
            labelOf(row) + "：关系挂接失败 " + (e.getMessage() == null ? "" : e.getMessage()));
      }
    }

    return PersonImportResultResponse.builder()
        .success(successCount)
        .failed(failedCount)
        .errors(errors)
        .build();
  }

  // Keep first duplicate personNo; refs must exist in batch; gender/relation conflicts skip the row.
  private List<PersonImportRowRequest> precheckRows(
      List<PersonImportRowRequest> raw, List<String> errors) {
    Map<String, PersonImportRowRequest> byNo = new LinkedHashMap<>();
    List<PersonImportRowRequest> ordered = new ArrayList<>();
    Set<String> seenNo = new HashSet<String>();

    int index = 0;
    for (PersonImportRowRequest row : raw) {
      index++;
      String no = trimToNull(row == null ? null : row.getPersonNo());
      if (row == null || row.getForm() == null) {
        errors.add("第" + index + "行：数据不完整");
        continue;
      }
      if (!StringUtils.hasText(no)) {
        errors.add("第" + index + "行：人物编号不能为空");
        continue;
      }
      if (!seenNo.add(no)) {
        errors.add(labelOf(row) + "：人物编号重复，已保留首条");
        continue;
      }
      PersonFormRequest form = row.getForm();
      if (!StringUtils.hasText(form.getNameWei())) {
        form.setNameWei(no);
      }
      if (form.getPrivacyLevel() == null) {
        form.setPrivacyLevel(1);
      }
      if (form.getGeneration() == null
          || form.getGeneration() < 1
          || form.getGeneration() > 99) {
        errors.add(labelOf(row) + "：世代须为 1-99 的正整数");
        continue;
      }
      if (form.getGender() == null) {
        errors.add(labelOf(row) + "：请选择性别");
        continue;
      }
      if (form.getIsAlive() == null) {
        errors.add(labelOf(row) + "：请选择在世状态");
        continue;
      }
      row.setPersonNo(no);
      byNo.put(no, row);
      ordered.add(row);
    }

    List<PersonImportRowRequest> accepted = new ArrayList<>();
    for (PersonImportRowRequest row : ordered) {
      String fail = validateRefs(row, byNo);
      if (fail != null) {
        errors.add(labelOf(row) + "：" + fail);
        continue;
      }
      accepted.add(row);
    }
    return accepted;
  }

  private String validateRefs(
      PersonImportRowRequest row, Map<String, PersonImportRowRequest> byNo) {
    String fatherNo = trimToNull(row.getFatherNo());
    if (StringUtils.hasText(fatherNo)) {
      PersonImportRowRequest father = byNo.get(fatherNo);
      if (father == null) {
        return "生父编号不在本批次: " + fatherNo;
      }
      Integer g = father.getForm().getGender();
      if (g != null && g == 2) {
        return "生父性别为女，关系冲突";
      }
      row.setFatherNo(fatherNo);
    } else {
      row.setFatherNo(null);
    }

    String motherNo = trimToNull(row.getMotherNo());
    if (StringUtils.hasText(motherNo)) {
      PersonImportRowRequest mother = byNo.get(motherNo);
      if (mother == null) {
        return "生母编号不在本批次: " + motherNo;
      }
      Integer g = mother.getForm().getGender();
      if (g != null && g == 1) {
        return "生母性别为男，关系冲突";
      }
      row.setMotherNo(motherNo);
    } else {
      row.setMotherNo(null);
    }

    List<String> spouses = row.getSpouseNos();
    if (spouses == null || spouses.isEmpty()) {
      row.setSpouseNos(List.of());
      return null;
    }
    List<String> cleaned = new ArrayList<>();
    for (String sn : spouses) {
      String spouseNo = trimToNull(sn);
      if (!StringUtils.hasText(spouseNo)) {
        continue;
      }
      if (!byNo.containsKey(spouseNo)) {
        return "配偶编号不在本批次: " + spouseNo;
      }
      if (spouseNo.equals(row.getPersonNo())) {
        return "配偶编号不能指向本人";
      }
      cleaned.add(spouseNo);
    }
    row.setSpouseNos(cleaned);
    return null;
  }

  private PersonFormRequest prepareForm(PersonImportRowRequest row) {
    PersonFormRequest form = row.getForm();
    form.setPersonNo(row.getPersonNo());
    if (!StringUtils.hasText(form.getNameWei())) {
      form.setNameWei(row.getPersonNo());
    }
    if (form.getPrivacyLevel() == null) {
      form.setPrivacyLevel(1);
    }
    return form;
  }

  private void linkParent(
      Long genealogyId,
      Long childId,
      String parentNo,
      String relType,
      Map<String, Long> noToId) {
    String no = trimToNull(parentNo);
    if (!StringUtils.hasText(no)) {
      return;
    }
    Long parentId = noToId.get(no);
    if (parentId == null) {
      return;
    }
    createRelation(genealogyId, childId, parentId, relType);
  }

  private void createRelation(Long genealogyId, Long fromId, Long toId, String relType) {
    RelationCreateRequest req = new RelationCreateRequest();
    req.setGenealogyId(genealogyId);
    req.setFromPersonId(fromId);
    req.setToPersonId(toId);
    req.setRelType(relType);
    req.setRemark("批量导入");
    relationshipService.create(req);
  }

  private static String labelOf(PersonImportRowRequest row) {
    if (row == null) {
      return "未命名";
    }
    if (row.getForm() != null && StringUtils.hasText(row.getForm().getNameWei())) {
      return row.getForm().getNameWei().trim();
    }
    if (StringUtils.hasText(row.getPersonNo())) {
      return row.getPersonNo().trim();
    }
    return "未命名";
  }

  private static String trimToNull(String s) {
    return s == null ? null : s.trim();
  }

  private Long requireUserId() {
    Long id = UserContext.getUserId();
    if (id == null) {
      throw new BizException(401, "未登录");
    }
    return id;
  }
}