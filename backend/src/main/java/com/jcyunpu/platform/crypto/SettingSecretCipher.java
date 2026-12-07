package com.jcyunpu.platform.crypto;

import com.jcyunpu.common.config.JcyunpuProperties;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** 参数配置密钥字段 AES-GCM；前缀 enc: 标识密文 */
@Component
@RequiredArgsConstructor
public class SettingSecretCipher {

  public static final String PREFIX = "enc:";
  private static final int GCM_IV_LENGTH = 12;
  private static final int GCM_TAG_LENGTH = 128;

  private final JcyunpuProperties properties;
  private final SecureRandom secureRandom = new SecureRandom();

  public String encrypt(String plain) {
    if (!StringUtils.hasText(plain)) {
      return plain;
    }
    if (plain.startsWith(PREFIX)) {
      return plain;
    }
    try {
      byte[] iv = new byte[GCM_IV_LENGTH];
      secureRandom.nextBytes(iv);
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.ENCRYPT_MODE, secretKey(), new GCMParameterSpec(GCM_TAG_LENGTH, iv));
      byte[] cipherText = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
      ByteBuffer buf = ByteBuffer.allocate(iv.length + cipherText.length);
      buf.put(iv);
      buf.put(cipherText);
      return PREFIX + Base64.getEncoder().encodeToString(buf.array());
    } catch (Exception e) {
      throw new IllegalStateException("参数密钥加密失败", e);
    }
  }

  public String decrypt(String stored) {
    if (!StringUtils.hasText(stored) || !stored.startsWith(PREFIX)) {
      return stored;
    }
    try {
      byte[] raw = Base64.getDecoder().decode(stored.substring(PREFIX.length()));
      ByteBuffer buf = ByteBuffer.wrap(raw);
      byte[] iv = new byte[GCM_IV_LENGTH];
      buf.get(iv);
      byte[] cipherText = new byte[buf.remaining()];
      buf.get(cipherText);
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.DECRYPT_MODE, secretKey(), new GCMParameterSpec(GCM_TAG_LENGTH, iv));
      return new String(cipher.doFinal(cipherText), StandardCharsets.UTF_8);
    } catch (Exception e) {
      throw new IllegalStateException("参数密钥解密失败", e);
    }
  }

  public boolean isEncrypted(String value) {
    return StringUtils.hasText(value) && value.startsWith(PREFIX);
  }

  private SecretKeySpec secretKey() {
    String material = properties.getSettings().getCryptoSecret();
    if (!StringUtils.hasText(material)) {
      material = properties.getJwt().getAccessSecret();
    }
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] key = digest.digest(material.getBytes(StandardCharsets.UTF_8));
      return new SecretKeySpec(key, "AES");
    } catch (Exception e) {
      throw new IllegalStateException("派生加密密钥失败", e);
    }
  }
}
