package com.jcyunpu.ops.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.Data;

@Data
public class UpdateOpsCatalogRequest {
  @Valid private List<PlanPatch> plans;
  @Valid private List<PackPatch> packs;

  @Data
  public static class PlanPatch {
    @Size(max = 32)
    private String planType;

    @Size(max = 64)
    private String name;

    @Min(0)
    @Max(999999)
    private Integer price;

    private Boolean enabled;

    @Min(1)
    @Max(3650)
    private Integer durationDays;

    @Min(1)
    @Max(1000000)
    private Integer personQuota;

    @Min(1)
    @Max(1024 * 1024)
    private Integer storageQuotaMb;

    @Min(0)
    @Max(1000)
    private Integer maxCollaborators;

    /** -1 = 无限 */
    @Min(-1)
    @Max(10000)
    private Integer maxContinuationCount;

    @Min(1)
    @Max(100)
    private Integer maxGenealogyCount;

    private Boolean allowPdfExport;
    private Boolean allowBatchExport;

    @Min(-1)
    @Max(100000)
    private Integer ocrMonthly;
  }

  @Data
  public static class PackPatch {
    @Size(max = 64)
    private String id;

    @Size(max = 64)
    private String name;

    @Min(0)
    @Max(999999)
    private Integer amount;

    private Boolean enabled;

    @Min(0)
    @Max(1000000)
    private Integer personAdd;

    @Min(0)
    @Max(1024 * 1024)
    private Integer storageAddMb;
  }
}
