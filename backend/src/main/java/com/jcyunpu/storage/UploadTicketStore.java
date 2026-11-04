package com.jcyunpu.storage;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** local 模式上传票据（进程内；生产可换 Redis） */
@Component
public class UploadTicketStore {

  public record Ticket(
      String ticketId,
      Long genealogyId,
      Long userId,
      String objectKey,
      String contentType,
      long maxBytes,
      Instant expireAt) {}

  private final Map<String, Ticket> tickets = new ConcurrentHashMap<>();

  public Ticket issue(
      Long genealogyId, Long userId, String objectKey, String contentType, long maxBytes, int ttlSeconds) {
    purgeExpired();
    String id = UUID.randomUUID().toString().replace("-", "");
    Ticket t =
        new Ticket(
            id,
            genealogyId,
            userId,
            objectKey,
            contentType,
            maxBytes,
            Instant.now().plusSeconds(ttlSeconds));
    tickets.put(id, t);
    return t;
  }

  public Optional<Ticket> consume(String ticketId) {
    purgeExpired();
    Ticket t = tickets.remove(ticketId);
    if (t == null) {
      return Optional.empty();
    }
    if (t.expireAt().isBefore(Instant.now())) {
      return Optional.empty();
    }
    return Optional.of(t);
  }

  public Optional<Ticket> peek(String ticketId) {
    purgeExpired();
    Ticket t = tickets.get(ticketId);
    if (t == null || t.expireAt().isBefore(Instant.now())) {
      return Optional.empty();
    }
    return Optional.of(t);
  }

  private void purgeExpired() {
    Instant now = Instant.now();
    tickets.entrySet().removeIf(e -> e.getValue().expireAt().isBefore(now));
  }
}
