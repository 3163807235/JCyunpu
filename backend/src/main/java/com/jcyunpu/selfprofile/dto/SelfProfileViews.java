package com.jcyunpu.selfprofile.dto;

import com.jcyunpu.person.dto.PersonItemResponse;
import java.util.List;
import lombok.Builder;
import lombok.Data;

public final class SelfProfileViews {
  private SelfProfileViews() {}

  @Data
  @Builder
  public static class Profile {
    /** maintenance | revision */
    private String mode;
    private boolean bound;
    private PersonItemResponse person;
    private ClaimItem pendingClaim;
    private ChangeItem pendingChange;
  }

  @Data
  @Builder
  public static class Candidate {
    private Long id;
    private String nameWei;
    private Integer generation;
    private Integer gender;
  }

  @Data
  @Builder
  public static class ClaimItem {
    private Long id;
    private Long userId;
    private String userLabel;
    private Long personId;
    private String personName;
    private Integer generation;
    private String note;
    private Integer status;
    private String createdAt;
  }

  @Data
  @Builder
  public static class ChangeItem {
    private Long id;
    private Long userId;
    private String userLabel;
    private Long personId;
    private String personName;
    private String nameWei;
    private String nameZi;
    private String nameHao;
    private String xingdi;
    private String zibei;
    private Integer gender;
    private Integer isAlive;
    private String birthDate;
    private String deathDate;
    private String nativePlace;
    private String burialPlace;
    private String biography;
    private Integer status;
    private String createdAt;
  }

  @Data
  @Builder
  public static class SaveResult {
    private String mode;
    /** true=已写入人物；false=已进入待确认 */
    private boolean applied;
    private Long pendingChangeId;
  }

  @Data
  @Builder
  public static class CandidatePage {
    private List<Candidate> records;
  }
}
