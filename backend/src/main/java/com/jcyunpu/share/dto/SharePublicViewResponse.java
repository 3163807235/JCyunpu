package com.jcyunpu.share.dto;

import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class SharePublicViewResponse {
  private Map<String, Object> genealogy;
  private List<Map<String, Object>> persons;
  private List<Object> rules;
  private List<Object> events;
  private Boolean readonly;
}
