package com.jcyunpu;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.jcyunpu.**.mapper")
@EnableScheduling
public class JcyunpuApplication {

  public static void main(String[] args) {
    SpringApplication.run(JcyunpuApplication.class, args);
  }
}
