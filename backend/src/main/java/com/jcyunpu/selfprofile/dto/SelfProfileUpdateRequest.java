package com.jcyunpu.selfprofile.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SelfProfileUpdateRequest {
  @Size(max = 32)
  private String nameWei;

  @Size(max = 32)
  private String nameZi;

  @Size(max = 64)
  private String nameHao;

  @NotNull
  @Min(0)
  @Max(2)
  private Integer gender;

  @Size(max = 32)
  private String xingdi;

  @Size(max = 16)
  private String zibei;

  @NotNull
  @Min(0)
  @Max(1)
  private Integer isAlive;

  @Size(max = 32)
  private String birthDate;

  @Size(max = 32)
  private String deathDate;

  @Size(max = 128)
  private String nativePlace;

  @Size(max = 256)
  private String burialPlace;

  @Size(max = 4000)
  private String biography;
}
