package com.jcyunpu.ops.dto;

import java.util.Map;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class OpsOrderItemResponse {
  private Long id;
  private String orderNo;
  private String productType;
  private String productName;
  private Double amount;
  private String paymentMethod;
  private Integer paymentStatus;
  private String paidAt;
  private String createdAt;
  private String refundReason;
  private String refundedAt;
  private String adminRemark;
  private Map<String, Integer> grantedQuota;
  private String userNick;
  private String userPhone;
}
