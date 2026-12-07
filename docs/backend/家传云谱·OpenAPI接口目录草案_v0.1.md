# 家传云谱 · OpenAPI 接口目录草案

**版本**：v0.1.11  
**日期**：2026-12-07  
**状态**：P0 五域路径已评审冻结；§12 族谱操作日志只读已落地配套；§13 增补参数/支付配置（P1）；字段 Schema 开仓后以 `openapi.yaml` 为准，变更需改本文档  
**依据**：产品 v3.1.6（含 v3.1.10 候选）；成员专题 §8；《必读文档》；前端 `src/api/*` 域划分  

> 本文只列 **资源与能力清单**，不写完整 Schema。开仓后用 springdoc 生成正式契约，并与本表对账。

### P0 域评审结论（2026-10-27）

以下五域 **路径与能力清单通过评审**，开仓首期必须实现；增删路径须先改本文档再改代码：

| 域 | 章节 | 结论 |
|----|------|------|
| `auth` / `user` | §1 | **冻结** |
| `genealogy` | §2 | **冻结** |
| `member`（邀请码/成员） | §3 | **冻结**（对齐成员专题 §8） |
| `person` / `relationship` | §5 | **冻结**（含 search；`persons/import` 已落地同步 MVP） |
| `subscription` / `order` / `quota` / 支付回调 | §10 | **冻结**（支付回调验签+幂等；沙箱见《开仓约定与沙箱策略》） |

**非 P0 首期**：§4 协作细改、§6 流程门禁全量、§7 文化、§8 附件、§9 导出归档、§11 锁、§12 日志、§13 ops — 目录保留，开仓第二波再冻结实现顺序（建议：collaborator → lock → workflow → attachment → export/archive → ops）。

---

## 0. 全局约定

| 项 | 约定 |
|----|------|
| Base | `/api`（系统菜单若沿用模板可为 `/api/v3/...`，业务接口统一 `/api/...`） |
| 响应 | `{ code, msg, data }`；成功 `code=200` |
| 鉴权 | Header `Authorization: Bearer <accessToken>`；刷新另议 |
| 分页 | Query：`current`,`size`；`data: { records, total, current, size }` |
| 谱上下文 | 多数业务需 `genealogyId`（路径或查询参数）；服务端校验访问权 |
| 幂等 | 支付回调、建谱、加入成员建议支持 |

**权限图例**：`Public` 未登录；`User` 登录；`Owner` 谱拥有者；`Collab` L2；`Member` L1 只读；`Admin` 运营后台。

---

## 1. 认证与用户 `auth` / `user`

| 方法 | 路径（建议） | 权限 | 说明 | 优先级 |
|------|----------------|------|------|--------|
| POST | `/api/auth/sms/send` | Public | 发送短信验证码；限流 | P0 |
| POST | `/api/auth/register` | Public | 注册；可选 `inviteCode`（成员专题） | P0 |
| POST | `/api/auth/login` | Public | 登录；返回 token / refreshToken | P0 |
| POST | `/api/auth/token/refresh` | Public | 刷新令牌 | P0 |
| POST | `/api/auth/logout` | User | 登出作废 | P0 |
| POST | `/api/auth/password/reset` | Public | 重置密码 | P0 |
| GET | `/api/user/info` | User | 当前用户；含角色、租户摘要 | P0 |
| PUT | `/api/user/profile` | User | 更新姓名、昵称、邮箱、性别、地址、个人介绍 | P1 |

对齐前端：`src/api/auth.ts`。

---

## 2. 族谱 `genealogy`

| 方法 | 路径 | 权限 | 说明 | 优先级 |
|------|------|------|------|--------|
| GET | `/api/genealogy/list` | User | 我的族谱；`membership`: owner/collaborator/member；`genealogyNo` | P0 |
| POST | `/api/genealogy` | User | 创建；校验自建名额与订阅；自动生成邀请码 | P0 |
| GET | `/api/genealogy/{id}` | 可访问者 | 详情 | P0 |
| PUT | `/api/genealogy/{id}` | Owner | 编辑基础信息 | P0 |
| POST | `/api/genealogy/{id}/trash` | Owner | 移入回收站 | P0 |
| POST | `/api/genealogy/{id}/restore` | Owner | 恢复；校验额度 | P0 |
| DELETE | `/api/genealogy/{id}` | Owner | 回收站内彻底删除；返还额度 | P0 |
| GET | `/api/genealogy/trash` | User | 回收站列表 | P0 |

---

## 3. 族谱成员与邀请码 `member`（专题）

| 方法 | 路径 | 权限 | 说明 | 优先级 |
|------|------|------|------|--------|
| GET | `/api/genealogy/invite-codes/preview` | Public | `?code=` 预览谱名/堂号（脱敏） | P0 |
| POST | `/api/genealogy/members/join` | User | `{ code }` 加入 L1 | P0 |
| GET | `/api/genealogy/{id}/invite-code` | Owner | 当前有效码 | P0 |
| POST | `/api/genealogy/{id}/invite-code/rotate` | Owner | 重置 | P0 |
| GET | `/api/genealogy/{id}/members` | Owner | 成员列表 | P1 |
| DELETE | `/api/genealogy/{id}/members/{userId}` | Owner | 移除成员 | P1 |
| POST | `/api/genealogy/{id}/members/leave` | Member | 自行退出 | P1 |

### 3.1 本人认领 `self-profile`（v3.1.8 候选）

条文见 [`frontend/家传云谱·族员本人认领与自主维护设计说明_v0.1.md`](../../frontend/家传云谱·族员本人认领与自主维护设计说明_v0.1.md) §6。`mode=maintenance` 时 PUT 直接写活数据；`mode=revision`（存在未归档项目）时 PUT 只产生 `person_self_change`。

| 方法 | 路径 | 权限 | 说明 |
|------|------|------|------|
| GET | `/api/genealogy/{id}/self-profile` | 有访问权 | 模式、绑定、待确认申请 |
| GET | `/api/genealogy/{id}/self-profile/candidates` | 有访问权 | `keyword` 必填；在世未绑定 |
| POST | `/api/genealogy/{id}/self-profile/claims` | 有访问权 | 提交认领 |
| POST | `/api/genealogy/{id}/self-profile/unbind` | 本人或拥有者 | 解除认领 |
| PUT | `/api/genealogy/{id}/self-profile` | 已认领 | 本人人物信息（不含世代与亲属） |
| GET | `/api/genealogy/{id}/self-profile/claims` | 拥有者或采编 | 待确认认领 |
| POST | `/api/genealogy/{id}/self-profile/claims/{claimId}/approve` | 拥有者或采编 | 通过并绑定 |
| POST | `/api/genealogy/{id}/self-profile/claims/{claimId}/reject` | 拥有者或采编 | 驳回 |
| GET | `/api/genealogy/{id}/self-profile/changes` | 拥有者或采编 | 待确认资料 |
| POST | `/api/genealogy/{id}/self-profile/changes/{changeId}/approve` | 拥有者或采编 | 写入人物 |
| POST | `/api/genealogy/{id}/self-profile/changes/{changeId}/reject` | 拥有者或采编 | 驳回 |

---

## 4. 协作 `collaborator`

| 方法 | 路径 | 权限 | 说明 | 优先级 |
|------|------|------|------|--------|
| GET | `/api/genealogy/{id}/collaborators` | Owner/可见角色 | 列表；占席位数 | P0 |
| POST | `/api/genealogy/{id}/collaborators` | Owner | 邀请采编等；占 `max_collaborators` | P0 |
| PUT | `/api/genealogy/{id}/collaborators/{userId}` | Owner | 改角色 / 分支范围 | P1 |
| DELETE | `/api/genealogy/{id}/collaborators/{userId}` | Owner | 移除协作；默认保留 L1 成员 | P0 |

---

## 5. 人物与关系 `person` / `relationship`

| 方法 | 路径 | 权限 | 说明 | 优先级 |
|------|------|------|------|--------|
| GET | `/api/genealogy/{id}/persons` | 可访问者 | 分页列表。族谱成员仅三辈：父母、自己与兄弟姊妹、自己与兄弟姊妹的子女（含侄甥）；未认领为空。列表项可含 `contactPhone`（认领账号手机）、`boundUserId`、`boundNickname` | P0 |
| GET | `/api/genealogy/{id}/persons/search` | 可访问者 | 姓名/字号/字辈等；≤300ms 目标 | P0 |
| POST | `/api/genealogy/{id}/persons` | Collab+额度 | 新增；扣人物额度 | P0 |
| GET | `/api/genealogy/{id}/persons/{personId}` | 可访问者 | 详情；在世脱敏。成员超出三辈返回 26110 | P0 |
| PUT | `/api/genealogy/{id}/persons/{personId}` | Collab | 编辑；流程期可能重置 review_status | P0 |
| DELETE | `/api/genealogy/{id}/persons/{personId}` | Collab | 软删进回收；仅有子女时 23008 拒绝；无子女时自动软删其父/配偶等关系边 | P0 |
| GET | `/api/genealogy/{id}/relationships` | 可访问者 | 关系列表 / 图谱数据 | P0 |
| POST | `/api/genealogy/{id}/relationships` | Collab | 新增关系；父系边禁止指向子孙（24010）；关联人 review 重置规则 | P0 |
| POST | `/api/genealogy/{id}/relationships/set-father` | Collab | 替换生父；禁止环路 24010 | P0 |
| POST | `/api/genealogy/{id}/persons/{personId}/father-above` | Collab+额度 | 仅无父系边的顶端人物可向上新建父亲；第1世则子孙世代+1 | P0 |
| PUT | `/api/genealogy/{id}/relationships/{rid}` | Collab | 修改 | P0 |
| DELETE | `/api/genealogy/{id}/relationships/{rid}` | Collab | 删除 | P0 |
| POST | `/api/genealogy/{id}/persons/import` | Collab+额度 | 人物批量导入（同步 MVP：请求体为前端解析后的行 `rows[]`，含 `personNo`/`form`/`fatherNo`/`motherNo`/`spouseNos`；返回 `{success,failed,errors}`；按行扣额度、部分成功不整单回滚；对齐产品 §1.10.1） | **已落地** |

---

## 6. 修谱项目与流程 `project` / `workflow`

| 方法 | 路径 | 权限 | 说明 | 优先级 |
|------|------|------|------|--------|
| GET | `/api/genealogy/{id}/projects` | 可访问者 | 项目列表 | P0 |
| POST | `/api/genealogy/{id}/projects` | Owner/主编 | 启动初始/续修；额度门禁 | P0 |
| GET | `/api/genealogy/{id}/projects/{pid}` | 可访问者 | 详情含 current_stage、layout_dirty | P0 |
| PUT | `/api/genealogy/{id}/projects/{pid}` | 授权角色 | 团队配置等 | P0 |
| POST | `/api/genealogy/{id}/projects/{pid}/advance` | 授权角色 | 推进阶段；服务端门禁 | P0 |
| POST | `/api/genealogy/{id}/projects/{pid}/rollback` | 授权角色 | 回退；解锁规则 | P0 |
| GET | `/api/genealogy/{id}/projects/{pid}/review/pending` | 校勘/拥有者 | 待审列表（未审/待整改人物） | P0 |
| GET | `/api/genealogy/{id}/projects/{pid}/review/doubts` | 校勘/拥有者 | 疑点台账 | P0 |
| GET | `/api/genealogy/{id}/projects/{pid}/review/state` | 校勘/拥有者 | 终审状态与审核日志 | P0 |
| POST | `/api/genealogy/{id}/projects/{pid}/review/persons/{personId}` | 校勘/拥有者 | 审核人物（通过/存疑/驳回） | P0 |
| POST | `/api/genealogy/{id}/projects/{pid}/review/doubts/{personId}/resolve` | 校勘/拥有者 | 解除存疑 / 补备注 | P0 |
| POST | `/api/genealogy/{id}/projects/{pid}/review/final-pass` | 校勘/拥有者 | 终审放行（标准模式；3→4 门禁）；**MVP 基础版不校验逻辑冲突清零** | P0 |
| GET | `/api/genealogy/{id}/logic-conflicts` | 校勘/拥有者 | 全量逻辑冲突检测（五维同步计算，items+计数；`blocksFinalPass=false`） | P1 |
| PATCH | `/api/genealogy/{id}/logic-conflicts/{conflictKey}` | 校勘/拥有者 | 冲突状态：`open` / `acked` / `doubt`（写入活跃项目 layout_config） | P1 |
| PUT | `/api/genealogy/{id}/projects/{pid}/layout/type` | 授权 | 设置版式（MVP 仅 dieji） | P0 |
| GET | `/api/genealogy/{id}/projects/{pid}/layout/dieji-preview` | 可访问者 | 牒记式预览条目 | P0 |
| POST | `/api/genealogy/{id}/projects/{pid}/layout/lock` | 授权 | 版式锁定 | P0 |
| POST | `/api/genealogy/{id}/projects/{pid}/layout/confirm-dirty` | 简易模式 | 活数据变更一键确认 | P0 |

阶段取值与五步规则严格对齐产品 §0.6 / §1.4，禁止六步遗留。

---

## 7. 章节与家族文化 `chapter` / `culture`

| 方法 | 路径 | 权限 | 说明 | 优先级 |
|------|------|------|------|--------|
| CRUD | `/api/genealogy/{id}/chapters` | 读写分权 | 谱书章节；项目级/族谱级 | P0 |
| CRUD | `/api/genealogy/{id}/family-events` | 读写分权 | 大事记（**已落地**；扁平 `/api/family-events/{id}`） | P1→已开 |
| CRUD | `/api/genealogy/{id}/family-rules` | 读写分权 | 家规家训（**已落地**；含 reorder；扁平 `/api/family-rules/{id}`） | P1→已开 |

---

## 8. 附件 `attachment`

| 方法 | 路径 | 权限 | 说明 | 优先级 |
|------|------|------|------|--------|
| POST | `/api/genealogy/{id}/attachments/upload-token` | Collab+存储额度 | 预签名 | P0 |
| POST | `/api/genealogy/{id}/attachments/confirm` | Collab | 确认入库写元数据 | P0 |
| GET | `/api/genealogy/{id}/attachments` | 可访问者 | 列表；成员只预览 | P0 |
| DELETE | `/api/genealogy/{id}/attachments/{aid}` | Collab | 删；回收站策略 | P0 |

---

## 9. 导出、归档、分享 `export` / `archive` / `share`

| 方法 | 路径 | 权限 | 说明 | 优先级 |
|------|------|------|------|--------|
| POST | `/api/genealogy/{id}/projects/{pid}/pdf` | 授权+套餐 | 创建 PDF 任务；layout_dirty=1 禁止 | P0 |
| GET | `/api/tasks/{taskId}` | User | 查询异步任务状态 | P0 |
| POST | `/api/genealogy/{id}/projects/{pid}/archive` | 授权 | 发布归档；写快照 | P0 |
| DELETE | `/api/genealogy/{id}/projects/{pid}/archived` | R_ADMIN | 强制删除已归档修谱项目及其 VersionSnapshot；写运营审计；不删活数据 | P0 |
| GET | `/api/genealogy/{id}/versions` | 可访问者 | 版本列表 | P0 |
| GET | `/api/genealogy/{id}/versions/{vid}` | 可访问者 | 快照元信息 | P1 |
| POST | `/api/genealogy/{id}/share-links` | Owner/授权 | 只读分享；返回 token | P0 |
| GET | `/api/s/{token}` 或 `/api/share/{token}` | Public | 分享只读数据 | P0 |
| DELETE | `/api/genealogy/{id}/share-links/{sid}` | Owner | 撤销 | P1 |

### 9.1 寻根 · 全网公开发现（`privacy_mode=3`）

> 产品 §1.8.1 模式 3；官网「寻根」入口。仅返回已设为全网公开的族谱；访客强制最严格在世脱敏；人物仅 `privacy_level=1`。

| 方法 | 路径 | 权限 | 说明 | 优先级 |
|------|------|------|------|--------|
| GET | `/api/public/genealogies` | Public | 公开族谱分页检索（keyword / surname） | P1 |
| GET | `/api/public/genealogies/{id}` | Public | 公开族谱只读详情（脱敏人物 + 关系，供世系图） | P1 |

---

## 10. 订阅、订单、额度 `subscription`

| 方法 | 路径 | 权限 | 说明 | 优先级 |
|------|------|------|------|--------|
| GET | `/api/subscription/summary` | User | 套餐、额度、过期状态 | P0 |
| GET | `/api/subscription/plans` | User | 套餐/扩容包 | P0 |
| POST | `/api/orders` | User | 下单；Mock 即时已支付；非 Mock 支付宝返回 `payQrUrl`（page.pay `qr_pay_mode=4` 弹窗 iframe）+ `payFormHtml`（完整收银台兜底） | P0 |
| GET | `/api/orders` | User | 我的订单 | P0 |
| GET | `/api/orders/{orderNo}` | User | 订单详情/支付状态（前端轮询） | P0 |
| POST | `/api/payments/wechat/notify` | Public | 微信回调；幂等入账。APIv3 密文需 SDK（未引入）；沙箱明文简化体可入账，应答 `code=SUCCESS` | P0 |
| POST | `/api/payments/alipay/notify` | Public | 支付宝异步通知；验签+幂等入账；应答纯文本 success/failure | P0 |
| GET | `/api/quota/transactions` | User | 额度流水 | P0 |

写路径统一走「订阅守卫」等价后端校验（过期 / 额度用尽分场景，§1.5）。

---

## 11. 协作锁 `lock`

| 方法 | 路径 | 权限 | 说明 | 优先级 |
|------|------|------|------|--------|
| POST | `/api/locks/acquire` | Collab | 抢锁 | P0 |
| POST | `/api/locks/heartbeat` | 持锁人 | 续租 | P0 |
| POST | `/api/locks/release` | 持锁人 | 释放 | P0 |
| POST | `/api/locks/force-release` | Owner/主编 | 强制接管；审计 | P1 |
| GET | `/api/locks` | 可访问者 | 查询资源锁状态 | P0 |

Body 含 `resourceType` + `resourceId`（person/chapter/…）。

---

## 12. 操作日志 `operation-log`

| 方法 | 路径 | 权限 | 说明 | 优先级 |
|------|------|------|------|--------|
| GET | `/api/genealogy/{id}/operation-logs` | Owner/授权（可访问该谱） | 分页审计；Query：`current`/`size`/`logCategory`/`operatorUserId`/`startDate`/`endDate`/`keyword` | P1 |
| GET | `/api/genealogy/{id}/operation-logs/operators` | 同上 | 本谱操作人下拉（`userId`/`displayName`） | P1 |
| GET | `/api/genealogy/{id}/operation-logs/{logId}` | 同上 | 单条详情（对齐 `Api.OperationLog.Item`） | P1 |

---

## 13. 运营后台 `ops`

| 方法 | 路径 | 权限 | 说明 | 优先级 |
|------|------|------|------|--------|
| GET | `/api/ops/dashboard` | Admin | 工作台摘要 | P1 |
| GET | `/api/ops/users` | Admin | 用户列表；可选 `alert=expireSoon\|quotaExhausted`；项含 `email`/`avatarUrl`（昵称列展示） | P0 |
| GET | `/api/ops/users/{id}` | Admin | 用户详情（含 `email`/`avatarUrl`） | P0 |
| PUT | `/api/ops/users/{id}/remark` | Admin | 运营备注（写审计） | P0 |
| POST | `/api/ops/users/{id}/freeze` | Admin | 冻结 | P0 |
| POST | `/api/ops/users/{id}/unfreeze` | Admin | 解冻 | P0 |
| GET | `/api/ops/orders` | Admin | 全平台订单；可选 keyword | P0 |
| PUT | `/api/ops/orders/{id}/remark` | Admin | 订单备注（写审计） | P0 |
| POST | `/api/ops/orders/{id}/refund` | Admin | 售后退款标记（写审计；额度不自动冲正） | P0 |
| GET | `/api/ops/audit-logs` | Admin | 审计 | P0 |
| GET | `/api/ops/catalog` | Admin | 商品配置（套餐/扩容包价目与上下架；§2.3 页面04 Tab1） | P1 |
| PUT | `/api/ops/catalog` | Admin | 调价/上下架；写审计；前台与官网即时读新价 | P1 |
| GET | `/api/ops/roles` | Admin | 平台运营角色列表（需 ops:roles:view） | P1 |
| PUT | `/api/ops/roles/{roleCode}/permissions` | Super | 更新角色权限勾选（R_SUPER 不可改） | P1 |
| GET | `/api/ops/admins` | Admin | 运营管理员列表（需 ops:admins:view） | P1 |
| POST | `/api/ops/admins` | Super | 按手机号授予运营角色 | P1 |
| PUT | `/api/ops/admins/{id}` | Super | 调整角色/启停 | P1 |
| POST | `/api/ops/admins/{id}/revoke` | Super | 收回全部运营角色 | P1 |
| GET | `/api/ops/settings` | Admin | 平台参数配置（基础/开关/额度；密钥字段脱敏） | P1 |
| PUT | `/api/ops/settings` | Admin | 更新基础/开关/额度参数（写审计） | P1 |
| GET | `/api/ops/settings/payment` | SuperAdmin | 支付商户配置（密钥脱敏；产品 §2.3 Tab5 / v3.1.10） | P1 |
| PUT | `/api/ops/settings/payment` | SuperAdmin | 更新微信/支付宝商户与渠道开关；空密钥字段=保持原值；写审计（不记密文） | P1 |
| GET | `/api/public/plans` | Public | 官网定价只读套餐价目（与 catalog 同价） | P1 |
| GET | `/api/public/expand-packs` | Public | 公开扩容包价目 | P1 |
| GET | `/api/v3/system/menus/simple` | User/Admin | 若继续后端菜单模式 | P1 |

**支付配置约定（§13 增补）**

- 响应：公开字段明文；`*_secret` / 私钥 / APIv3 key 等仅返回 `masked` + `configured: boolean`，不回传原文。  
- 请求：PUT 时未传或空字符串的密钥字段 **不覆盖** 已存值；显式清除需另定字段（MVP 不做「清空密钥」）。  
- 生效：服务端缓存失效后新订单使用新配置；`PAYMENT_MOCK` 仅在 profile=`local`/`dev` 且配置允许时生效。  
- 与 §10 回调：`/api/payments/wechat|alipay/notify` 验签密钥从本配置读取（非空优先于环境变量）。

---

## 14. 开仓后交付物

1. `openapi/openapi.yaml`（或分模块 yaml）与本目录表 **逐条可对账**。  
2. 错误码表 `docs/backend/error-codes.md`。  
3. 前端关闭对应 Mock 的 checklist（按域）。

---

## 15. 修订记录

| 版本 | 日期 | 说明 |
|------|------|------|
| v0.1 | 2026-10-27 | 初稿：按域列出 MVP 优先接口目录 |
| v0.1.1 | 2026-10-27 | P0 五域（auth/genealogy/member/person/subscription）路径评审冻结 |
| v0.1.2 | 2026-11-29 | 增补 §3.1 本人认领（v3.1.8 候选，未并入 P0 冻结域） |
| v0.1.3 | 2026-11-29 | 人物列表项增补认领联系方式与账号 ID/昵称 |
| v0.1.4 | 2026-12-02 | §13 增补平台参数 / 支付商户配置（对齐产品 v3.1.10 候选：参数配置 Tab） |
| v0.1.5 | 2026-12-04 | §13 商品配置调价；公开 `/api/public/plans` 映射官网定价 |
| v0.1.6 | 2026-12-04 | §13 平台运营角色/管理员 API（对齐产品 v3.1.11） |
| v0.1.7 | 2026-12-06 | §10 下单响应增补 `payQrUrl`（电脑网站支付 qr_pay_mode=4 弹窗扫码） |
| v0.1.8 | 2026-12-06 | §13 用户项增补 `email`/`avatarUrl`（对齐脚手架用户名列展示） |
| v0.1.9 | 2026-12-07 | §6 增补逻辑冲突检测 GET/PATCH（产品 §1.4 五维基础版，不拦终审） |
| v0.1.10 | 2026-12-07 | §5 `POST .../persons/import` 同步 MVP 已落地（JSON 行导入，非异步任务） |
| v0.1.11 | 2026-12-07 | §12 族谱操作日志增补 operators / detail 与列表筛选参数（对齐前端设置页） |
