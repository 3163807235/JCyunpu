package com.jcyunpu.ops.support;

import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.user.entity.UserAccount;
import com.jcyunpu.user.mapper.UserAccountMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@RequiredArgsConstructor
public class AdminGuard {

  public static final String ROLE_ADMIN = "R_ADMIN";

  private final UserAccountMapper userAccountMapper;

  public UserAccount requireAdmin() {
    Long userId = UserContext.getUserId();
    if (userId == null) {
      throw new BizException(401, "未登录");
    }
    UserAccount user = userAccountMapper.selectById(userId);
    if (user == null) {
      throw new BizException(401, "未登录");
    }
    if (!hasAdminRole(user.getRoles())) {
      throw new BizException(403, "需要运营管理员权限");
    }
    if (user.getStatus() != null && user.getStatus() != 1) {
      throw new BizException(20015, "账号已禁用");
    }
    return user;
  }

  public static boolean hasAdminRole(String roles) {
    if (!StringUtils.hasText(roles)) {
      return false;
    }
    for (String r : roles.split(",")) {
      if (ROLE_ADMIN.equalsIgnoreCase(r.trim())) {
        return true;
      }
    }
    return false;
  }
}
