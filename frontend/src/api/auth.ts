import request from '@/utils/http'
import {
  isAuthMockEnabled,
  mockGetUserInfo,
  mockLogin,
  mockRegister,
  mockResetPassword,
  mockSendSmsCode
} from '@/mock/auth'

/**
 * 发送短信验证码
 */
export function fetchSendSmsCode(params: Api.Auth.SendSmsParams) {
  if (isAuthMockEnabled()) {
    return mockSendSmsCode(params.phone)
  }
  return request.post<void>({
    url: '/api/auth/sms/send',
    params
  })
}

/**
 * 登录（支持密码 / 验证码）
 */
export function fetchLogin(params: Api.Auth.LoginParams) {
  if (isAuthMockEnabled()) {
    return mockLogin(params)
  }
  return request.post<Api.Auth.LoginResponse>({
    url: '/api/auth/login',
    params
  })
}

/**
 * 注册
 */
export function fetchRegister(params: Api.Auth.RegisterParams) {
  if (isAuthMockEnabled()) {
    return mockRegister(params)
  }
  return request.post<void>({
    url: '/api/auth/register',
    params
  })
}

/**
 * 重置密码
 */
export function fetchResetPassword(params: Api.Auth.ResetPasswordParams) {
  if (isAuthMockEnabled()) {
    return mockResetPassword(params)
  }
  return request.post<void>({
    url: '/api/auth/password/reset',
    params
  })
}

/**
 * 获取用户信息
 */
export function fetchGetUserInfo() {
  if (isAuthMockEnabled()) {
    return mockGetUserInfo()
  }
  return request.get<Api.Auth.UserInfo>({
    url: '/api/user/info'
  })
}

/** 保存个人中心基本设置 */
export function fetchUpdateUserProfile(params: Api.Auth.ProfileParams) {
  if (isAuthMockEnabled()) {
    return Promise.resolve<Api.Auth.UserInfo>({
      buttons: [],
      roles: [],
      userId: 0,
      userName: params.nickName,
      email: params.email || '',
      nickName: params.nickName,
      realName: params.realName,
      sex: params.sex,
      address: params.address || '',
      des: params.des || ''
    })
  }
  return request.put<Api.Auth.UserInfo>({
    url: '/api/user/profile',
    params,
    showErrorMessage: false
  })
}
