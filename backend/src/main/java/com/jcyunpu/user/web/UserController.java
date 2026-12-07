package com.jcyunpu.user.web;

import com.jcyunpu.auth.dto.UpdateProfileRequest;
import com.jcyunpu.auth.dto.UserInfoResponse;
import com.jcyunpu.auth.service.AuthService;
import com.jcyunpu.common.api.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

  private final AuthService authService;

  @GetMapping("/info")
  public ApiResponse<UserInfoResponse> info() {
    return ApiResponse.ok(authService.currentUserInfo());
  }

  @PutMapping("/profile")
  public ApiResponse<UserInfoResponse> updateProfile(@Valid @RequestBody UpdateProfileRequest req) {
    return ApiResponse.ok(authService.updateProfile(req));
  }
}
