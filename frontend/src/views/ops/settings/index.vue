<!-- 参数配置 · §2.3 后台页面 06 Tab5 / v3.1.10 支付商户 -->
<template>
  <div class="ops-settings art-full-height flex flex-col min-h-0">
    <ElCard shadow="never" class="art-table-card ops-settings__card flex-1 min-h-0 !mt-0">
      <div class="mb-4 flex items-center gap-2 shrink-0">
        <span class="text-base font-medium">参数配置</span>
        <PageTipIcon
          content="基础参数与支付商户配置。密钥脱敏展示，空值保存表示保持原值；变更写入审计日志。"
        />
      </div>

      <ElTabs v-model="activeTab" class="ops-settings__tabs">
        <ElTabPane label="基础配置" name="basic">
          <ElForm
            ref="basicFormRef"
            :model="basicForm"
            label-width="140px"
            class="max-w-xl"
            v-loading="basicLoading"
          >
            <ElFormItem label="平台名称">
              <ElInput v-model="basicForm.platformName" maxlength="64" show-word-limit />
            </ElFormItem>
            <ElFormItem label="开放注册">
              <ElSwitch v-model="basicForm.registerEnabled" />
            </ElFormItem>
            <ElFormItem label="试用人物额度">
              <ElInputNumber v-model="basicForm.trialPersonQuota" :min="1" :max="100000" />
            </ElFormItem>
            <ElFormItem label="默认存储(MB)">
              <ElInputNumber v-model="basicForm.defaultStorageMb" :min="1" :max="1048576" />
            </ElFormItem>
            <ElFormItem>
              <ElButton type="primary" :loading="basicSaving" @click="saveBasic">保存</ElButton>
              <span v-if="basicUpdatedAt" class="ml-3 text-xs text-g-500"
                >上次更新 {{ basicUpdatedAt }}</span
              >
            </ElFormItem>
          </ElForm>
        </ElTabPane>

        <ElTabPane label="支付商户" name="payment" :disabled="!isSuper">
          <ElAlert
            v-if="!isSuper"
            type="warning"
            :closable="false"
            title="支付商户配置仅超级管理员可查看与修改"
            class="mb-4"
          />
          <template v-else>
            <ElAlert
              type="info"
              :closable="false"
              class="mb-4"
              title="库内配置优先于环境变量。密钥留空表示不修改；生产请关闭 Mock。"
            />
            <div v-loading="paymentLoading" class="max-w-3xl">
              <ElTabs v-model="paymentSubTab" type="card" class="payment-sub-tabs">
                <ElTabPane label="总开关" name="runtime">
                  <ElForm label-width="140px" class="pt-2">
                    <ElFormItem label="Mock 支付">
                      <ElSwitch v-model="paymentForm.mockEnabled" />
                      <span class="ml-2 text-xs text-g-500">local/dev 可用；预发/生产强制关闭</span>
                    </ElFormItem>
                    <ElFormItem label="启用微信">
                      <ElSwitch v-model="paymentForm.wechatEnabled" />
                    </ElFormItem>
                    <ElFormItem label="启用支付宝">
                      <ElSwitch v-model="paymentForm.alipayEnabled" />
                    </ElFormItem>
                  </ElForm>
                </ElTabPane>

                <ElTabPane label="微信支付" name="wechat">
                  <ElForm label-width="140px" class="pt-2">
                    <ElFormItem label="商户号">
                      <ElInput v-model="paymentForm.wechat.mchId" placeholder="mch_id" />
                    </ElFormItem>
                    <ElFormItem label="AppID">
                      <ElInput v-model="paymentForm.wechat.appId" />
                    </ElFormItem>
                    <ElFormItem label="证书序列号">
                      <ElInput v-model="paymentForm.wechat.serialNo" />
                    </ElFormItem>
                    <ElFormItem label="APIv3 密钥">
                      <ElInput
                        v-model="paymentForm.wechat.apiV3Key"
                        type="password"
                        show-password
                        :placeholder="secretPlaceholder(paymentMeta.wechat.apiV3Key)"
                      />
                    </ElFormItem>
                    <ElFormItem label="商户私钥">
                      <ElInput
                        v-model="paymentForm.wechat.privateKey"
                        type="textarea"
                        :rows="3"
                        :placeholder="secretPlaceholder(paymentMeta.wechat.privateKey)"
                      />
                    </ElFormItem>
                    <ElFormItem label="平台证书/公钥">
                      <ElInput
                        v-model="paymentForm.wechat.platformCert"
                        type="textarea"
                        :rows="3"
                        :placeholder="secretPlaceholder(paymentMeta.wechat.platformCert)"
                      />
                    </ElFormItem>
                    <ElFormItem label="回调 URL">
                      <ElInput v-model="paymentForm.wechat.notifyUrl" readonly>
                        <template #append>
                          <ElButton @click="copyText(paymentForm.wechat.notifyUrl)">复制</ElButton>
                        </template>
                      </ElInput>
                    </ElFormItem>
                    <ElFormItem label="沙箱环境">
                      <ElSwitch v-model="paymentForm.wechat.sandbox" />
                    </ElFormItem>
                  </ElForm>
                </ElTabPane>

                <ElTabPane label="支付宝" name="alipay">
                  <ElForm label-width="140px" class="pt-2">
                    <ElFormItem label="AppID">
                      <ElInput v-model="paymentForm.alipay.appId" />
                    </ElFormItem>
                    <ElFormItem label="签名类型">
                      <ElSelect v-model="paymentForm.alipay.signType" class="w-full">
                        <ElOption label="RSA2" value="RSA2" />
                        <ElOption label="RSA" value="RSA" />
                      </ElSelect>
                    </ElFormItem>
                    <ElFormItem label="网关">
                      <ElInput v-model="paymentForm.alipay.gateway" placeholder="https://..." />
                    </ElFormItem>
                    <ElFormItem label="商户私钥">
                      <ElInput
                        v-model="paymentForm.alipay.privateKey"
                        type="textarea"
                        :rows="3"
                        :placeholder="secretPlaceholder(paymentMeta.alipay.privateKey)"
                      />
                    </ElFormItem>
                    <ElFormItem label="支付宝公钥">
                      <ElInput
                        v-model="paymentForm.alipay.alipayPublicKey"
                        type="textarea"
                        :rows="3"
                        :placeholder="secretPlaceholder(paymentMeta.alipay.alipayPublicKey)"
                      />
                    </ElFormItem>
                    <ElFormItem label="回调 URL">
                      <ElInput v-model="paymentForm.alipay.notifyUrl" readonly>
                        <template #append>
                          <ElButton @click="copyText(paymentForm.alipay.notifyUrl)">复制</ElButton>
                        </template>
                      </ElInput>
                      <p class="text-xs text-g-500 mt-1">
                        由环境变量 PAYMENT_PUBLIC_BASE_URL 与路径拼装；需为支付宝可访问的公网 HTTPS。
                      </p>
                    </ElFormItem>
                    <ElFormItem label="沙箱环境">
                      <ElSwitch v-model="paymentForm.alipay.sandbox" />
                    </ElFormItem>
                  </ElForm>
                </ElTabPane>
              </ElTabs>

              <div class="flex items-center gap-3 mt-4 pb-2">
                <ElButton type="primary" :loading="paymentSaving" @click="savePayment"
                  >保存支付配置</ElButton
                >
                <span v-if="paymentUpdatedAt" class="text-xs text-g-500"
                  >上次更新 {{ paymentUpdatedAt }}</span
                >
              </div>
            </div>
          </template>
        </ElTabPane>
      </ElTabs>
    </ElCard>
  </div>
</template>

<script setup lang="ts">
  import { ElMessage } from 'element-plus'
  import {
    fetchOpsPaymentSettings,
    fetchOpsSettings,
    fetchOpsUpdatePaymentSettings,
    fetchOpsUpdateSettings,
    type OpsPaymentSettings,
    type OpsSecretField
  } from '@/api/ops'
  import { hasOpsPermission } from '@/utils/ops-permission'

  type OpsPaymentWechat = OpsPaymentSettings['wechat']
  type OpsPaymentAlipay = OpsPaymentSettings['alipay']

  defineOptions({ name: 'OpsSettings' })

  const isSuper = computed(() => hasOpsPermission('ops:settings:payment'))

  const activeTab = ref('basic')
  const paymentSubTab = ref('runtime')
  const basicLoading = ref(false)
  const basicSaving = ref(false)
  const basicUpdatedAt = ref('')
  const basicForm = reactive({
    platformName: '家传云谱',
    registerEnabled: true,
    trialPersonQuota: 100,
    defaultStorageMb: 512
  })

  const paymentLoading = ref(false)
  const paymentSaving = ref(false)
  const paymentUpdatedAt = ref('')
  const emptySecret = (): OpsSecretField => ({ configured: false, masked: '' })
  const paymentMeta = reactive({
    wechat: {
      apiV3Key: emptySecret(),
      privateKey: emptySecret(),
      platformCert: emptySecret()
    },
    alipay: {
      privateKey: emptySecret(),
      alipayPublicKey: emptySecret()
    }
  })
  const paymentForm = reactive({
    mockEnabled: true,
    wechatEnabled: true,
    alipayEnabled: true,
    wechat: {
      mchId: '',
      appId: '',
      serialNo: '',
      notifyUrl: '/api/payments/wechat/notify',
      sandbox: true,
      apiV3Key: '',
      privateKey: '',
      platformCert: ''
    },
    alipay: {
      appId: '',
      signType: 'RSA2',
      gateway: '',
      notifyUrl: '/api/payments/alipay/notify',
      sandbox: true,
      privateKey: '',
      alipayPublicKey: ''
    }
  })

  function secretPlaceholder(field: OpsSecretField) {
    if (field?.configured) {
      return `已配置 ${field.masked || '********'}（留空不修改）`
    }
    return '未配置'
  }

  async function copyText(text: string) {
    if (!text) return
    try {
      await navigator.clipboard.writeText(text)
      ElMessage.success('已复制')
    } catch {
      ElMessage.error('复制失败')
    }
  }

  async function loadBasic() {
    basicLoading.value = true
    try {
      const res = await fetchOpsSettings()
      basicForm.platformName = res.platformName
      basicForm.registerEnabled = res.registerEnabled
      basicForm.trialPersonQuota = res.trialPersonQuota
      basicForm.defaultStorageMb = res.defaultStorageMb
      basicUpdatedAt.value = res.updatedAt || ''
    } catch (e: unknown) {
      ElMessage.error(e instanceof Error ? e.message : '加载基础配置失败')
    } finally {
      basicLoading.value = false
    }
  }

  async function saveBasic() {
    basicSaving.value = true
    try {
      const res = await fetchOpsUpdateSettings({ ...basicForm })
      basicUpdatedAt.value = res.updatedAt || ''
      ElMessage.success('基础配置已保存')
    } catch (e: unknown) {
      ElMessage.error(e instanceof Error ? e.message : '保存失败')
    } finally {
      basicSaving.value = false
    }
  }

  async function loadPayment() {
    if (!isSuper.value) return
    paymentLoading.value = true
    try {
      const res = await fetchOpsPaymentSettings()
      paymentForm.mockEnabled = !!res.mockEnabled
      paymentForm.wechatEnabled = res.wechatEnabled !== false
      paymentForm.alipayEnabled = res.alipayEnabled !== false
      const wechat = res.wechat || ({} as OpsPaymentWechat)
      const alipay = res.alipay || ({} as OpsPaymentAlipay)
      paymentForm.wechat.mchId = wechat.mchId || ''
      paymentForm.wechat.appId = wechat.appId || ''
      paymentForm.wechat.serialNo = wechat.serialNo || ''
      paymentForm.wechat.notifyUrl = wechat.notifyUrl || '/api/payments/wechat/notify'
      paymentForm.wechat.sandbox = wechat.sandbox !== false
      paymentForm.wechat.apiV3Key = ''
      paymentForm.wechat.privateKey = ''
      paymentForm.wechat.platformCert = ''
      paymentMeta.wechat.apiV3Key = wechat.apiV3Key || emptySecret()
      paymentMeta.wechat.privateKey = wechat.privateKey || emptySecret()
      paymentMeta.wechat.platformCert = wechat.platformCert || emptySecret()
      paymentForm.alipay.appId = alipay.appId || ''
      paymentForm.alipay.signType = alipay.signType || 'RSA2'
      paymentForm.alipay.gateway = alipay.gateway || ''
      paymentForm.alipay.notifyUrl = alipay.notifyUrl || '/api/payments/alipay/notify'
      paymentForm.alipay.sandbox = alipay.sandbox !== false
      paymentForm.alipay.privateKey = ''
      paymentForm.alipay.alipayPublicKey = ''
      paymentMeta.alipay.privateKey = alipay.privateKey || emptySecret()
      paymentMeta.alipay.alipayPublicKey = alipay.alipayPublicKey || emptySecret()
      paymentUpdatedAt.value = res.updatedAt || ''
    } catch (e: unknown) {
      ElMessage.error(e instanceof Error ? e.message : '加载支付配置失败')
    } finally {
      paymentLoading.value = false
    }
  }

  async function savePayment() {
    paymentSaving.value = true
    try {
      const payload: Record<string, unknown> = {
        mockEnabled: paymentForm.mockEnabled,
        wechatEnabled: paymentForm.wechatEnabled,
        alipayEnabled: paymentForm.alipayEnabled,
        wechat: {
          mchId: paymentForm.wechat.mchId,
          appId: paymentForm.wechat.appId,
          serialNo: paymentForm.wechat.serialNo,
          notifyUrl: paymentForm.wechat.notifyUrl,
          sandbox: paymentForm.wechat.sandbox,
          ...(paymentForm.wechat.apiV3Key ? { apiV3Key: paymentForm.wechat.apiV3Key } : {}),
          ...(paymentForm.wechat.privateKey ? { privateKey: paymentForm.wechat.privateKey } : {}),
          ...(paymentForm.wechat.platformCert
            ? { platformCert: paymentForm.wechat.platformCert }
            : {})
        },
        alipay: {
          appId: paymentForm.alipay.appId,
          signType: paymentForm.alipay.signType,
          gateway: paymentForm.alipay.gateway,
          notifyUrl: paymentForm.alipay.notifyUrl,
          sandbox: paymentForm.alipay.sandbox,
          ...(paymentForm.alipay.privateKey ? { privateKey: paymentForm.alipay.privateKey } : {}),
          ...(paymentForm.alipay.alipayPublicKey
            ? { alipayPublicKey: paymentForm.alipay.alipayPublicKey }
            : {})
        }
      }
      const res = await fetchOpsUpdatePaymentSettings(payload)
      paymentUpdatedAt.value = res.updatedAt || ''
      ElMessage.success('支付配置已保存')
      await loadPayment()
    } catch (e: unknown) {
      ElMessage.error(e instanceof Error ? e.message : '保存失败')
    } finally {
      paymentSaving.value = false
    }
  }

  watch(activeTab, (tab) => {
    if (tab === 'payment') loadPayment()
  })

  onMounted(() => {
    loadBasic()
  })
</script>

<style scoped>
  .ops-settings__card :deep(.el-card__body) {
    height: 100%;
    display: flex;
    flex-direction: column;
    min-height: 0;
    overflow: auto;
  }

  .ops-settings__tabs {
    flex: 1;
    min-height: 0;
  }
</style>
