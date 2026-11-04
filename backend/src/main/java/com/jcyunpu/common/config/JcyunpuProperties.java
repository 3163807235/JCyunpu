package com.jcyunpu.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "jcyunpu")
public class JcyunpuProperties {

  private final Jwt jwt = new Jwt();
  private final Sms sms = new Sms();
  private final Payment payment = new Payment();
  private final Storage storage = new Storage();
  private final Recycle recycle = new Recycle();

  @Data
  public static class Jwt {
    private String accessSecret = "change_me_access";
    private String refreshSecret = "change_me_refresh";
    private long accessTtlSeconds = 7200;
    private long refreshTtlSeconds = 604800;
  }

  @Data
  public static class Sms {
    private boolean mockEnabled = true;
    private String mockCode = "123456";
  }

  @Data
  public static class Payment {
    private boolean mockEnabled = true;
  }

  /** 回收站期满 · 产品 §1.3.1；架构 Spring Schedule */
  @Data
  public static class Recycle {
    /** 回收站可恢复天数，期满 auto_purge */
    private int retentionDays = 30;
    /** 是否启用定时任务 */
    private boolean scheduleEnabled = true;
    /** 默认每天 03:15 */
    private String cron = "0 15 3 * * ?";
  }

  /** 对象存储 · 开仓约定：local 落盘 / minio 预签名 */
  @Data
  public static class Storage {
    /** local | minio */
    private String type = "local";
    private String localRoot = "./data/objects";
    private final Minio minio = new Minio();

    @Data
    public static class Minio {
      private String endpoint = "http://127.0.0.1:9000";
      private String accessKey = "minioadmin";
      private String secretKey = "minioadmin";
      private String bucket = "jcyunpu";
    }
  }
}
