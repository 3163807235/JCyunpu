<!-- 成册版式参数侧栏 · 产品 §1.12 / §3.4 · 分「版式 / 正文」 -->
<template>
  <aside class="volume-options-panel">
    <div class="volume-options-panel__head">
      <span>版式参数</span>
      <PageTipIcon
        content="版式与装订以毫米调节。世系图、世系录的分幅和行款只在谱书章节里添加了对应章节后出现。字体只引用本机或系统字体，不附带字体文件。"
      />
    </div>

    <ElForm label-position="top" size="small" class="volume-options-panel__form" @submit.prevent>
      <ElCollapse v-model="openPanels">
        <ElCollapseItem title="版式" name="layout">
          <ElFormItem label="纸张">
            <ElSelect
              v-model="local.paper"
              class="w-full"
              :disabled="paperLocked"
              @change="emitChange"
            >
              <ElOption v-for="(p, key) in paperPresets" :key="key" :label="p.label" :value="key" />
            </ElSelect>
            <p v-if="paperLocked" class="hint">版式已锁定，纸张尺寸不可改</p>
          </ElFormItem>

          <ElFormItem class="num-item" label="左右边距（mm）">
            <ElInputNumber
              v-model="local.margin"
              :min="marginRange.margin.min"
              :max="marginRange.margin.max"
              :step="0.5"
              :precision="1"
              controls-position="right"
              @change="emitChange"
            />
          </ElFormItem>
          <ElFormItem class="num-item" label="天头（mm）">
            <ElInputNumber
              v-model="local.topMargin"
              :min="marginRange.topMargin.min"
              :max="marginRange.topMargin.max"
              :step="0.5"
              :precision="1"
              controls-position="right"
              @change="emitChange"
            />
          </ElFormItem>
          <ElFormItem class="num-item" label="地脚（mm）">
            <ElInputNumber
              v-model="local.bottomMargin"
              :min="marginRange.bottomMargin.min"
              :max="marginRange.bottomMargin.max"
              :step="0.5"
              :precision="1"
              controls-position="right"
              @change="emitChange"
            />
          </ElFormItem>

          <ElFormItem label="装订线">
            <ElSelect v-model="local.bindingType" class="w-full" @change="emitChange">
              <ElOption
                v-for="opt in bindingOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
            <p class="hint">书脊装订示意，预览与导出 PDF 一并呈现</p>
          </ElFormItem>
          <ElFormItem v-if="local.bindingType !== 'none'" class="num-item" label="装订偏移（mm）">
            <ElInputNumber
              v-model="local.bindingOffset"
              :min="0"
              :max="15"
              :step="1"
              controls-position="right"
              @change="emitChange"
            />
          </ElFormItem>
          <ElFormItem v-if="local.bindingType === 'staple'" class="num-item" label="骑马钉数量">
            <ElInputNumber
              v-model="local.stapleCount"
              :min="2"
              :max="5"
              :step="1"
              controls-position="right"
              @change="emitChange"
            />
          </ElFormItem>
          <ElFormItem v-if="local.bindingType === 'sewing'" class="num-item" label="锁线槽孔">
            <ElInputNumber
              v-model="local.sewingHoles"
              :min="3"
              :max="12"
              :step="1"
              controls-position="right"
              @change="emitChange"
            />
          </ElFormItem>

          <ElFormItem label="总目层级">
            <ElRadioGroup v-model="local.tocMaxLevel" @change="emitChange">
              <ElRadioButton :value="0">仅章</ElRadioButton>
              <ElRadioButton :value="1">章+节</ElRadioButton>
            </ElRadioGroup>
          </ElFormItem>
          <ElFormItem label="纂修者">
            <ElInput
              v-model="local.compiler"
              maxlength="64"
              show-word-limit
              placeholder="如：二十三世孙某某主修"
              @change="emitChange"
            />
          </ElFormItem>
          <ElFormItem label="纂修年月">
            <ElInput
              v-model="local.compileDate"
              maxlength="32"
              show-word-limit
              placeholder="如：二〇二六年孟冬"
              @change="emitChange"
            />
          </ElFormItem>
        </ElCollapseItem>

        <ElCollapseItem title="正文" name="body">
          <ElFormItem>
            <template #label>
              <span class="field-label">
                正文字体
                <PageTipIcon
                  icon="ri:spam-line"
                  content="仅引用本机已安装字体族名，平台不附带字体文件"
                  :width="220"
                  aria-label="正文字体说明"
                />
              </span>
            </template>
            <ElSelect
              v-model="local.bodyFontFamily"
              class="w-full font-select"
              filterable
              allow-create
              default-first-option
              clearable
              placeholder="系统默认 / 本机字体"
              @change="onBodyFontChange"
            >
              <ElOption
                v-if="orphanBodyFont"
                :label="orphanBodyFont.label"
                :value="orphanBodyFont.value"
              />
              <ElOptionGroup label="推荐（系统字体）">
                <ElOption
                  v-for="p in systemFonts"
                  :key="`body-${p.label}`"
                  :label="p.label"
                  :value="p.value"
                >
                  <span :style="previewStyle(p.value)">{{ p.sample || p.label }}</span>
                </ElOption>
              </ElOptionGroup>
              <ElOptionGroup v-if="localFonts.length" label="本机已安装">
                <ElOption
                  v-for="name in localFonts"
                  :key="`body-local-${name}`"
                  :label="name"
                  :value="wrapLocal(name)"
                >
                  <span :style="{ fontFamily: wrapLocal(name) }">{{ name }}</span>
                </ElOption>
              </ElOptionGroup>
            </ElSelect>
            <div class="font-actions">
              <ElButton
                text
                type="primary"
                size="small"
                :loading="loadingLocalFonts"
                @click="loadLocalFonts"
              >
                {{ localFontBtnLabel }}
              </ElButton>
            </div>
          </ElFormItem>

          <ElFormItem label="章名字体">
            <ElSelect
              v-model="local.titleFontFamily"
              class="w-full font-select"
              filterable
              allow-create
              default-first-option
              clearable
              placeholder="系统默认 / 本机字体"
              @change="onTitleFontChange"
            >
              <ElOption
                v-if="orphanTitleFont"
                :label="orphanTitleFont.label"
                :value="orphanTitleFont.value"
              />
              <ElOptionGroup label="推荐（系统字体）">
                <ElOption
                  v-for="p in systemFonts"
                  :key="`title-${p.label}`"
                  :label="p.label"
                  :value="p.value"
                >
                  <span :style="previewStyle(p.value)">{{ p.sample || p.label }}</span>
                </ElOption>
              </ElOptionGroup>
              <ElOptionGroup v-if="localFonts.length" label="本机已安装">
                <ElOption
                  v-for="name in localFonts"
                  :key="`title-local-${name}`"
                  :label="name"
                  :value="wrapLocal(name)"
                >
                  <span :style="{ fontFamily: wrapLocal(name) }">{{ name }}</span>
                </ElOption>
              </ElOptionGroup>
            </ElSelect>
          </ElFormItem>

          <ElFormItem class="num-item" label="正文字号">
            <ElInputNumber
              v-model="local.bodySize"
              :min="12"
              :max="45"
              :step="0.01"
              :precision="2"
              controls-position="right"
              @change="emitChange"
            />
          </ElFormItem>
          <ElFormItem class="num-item" label="章名字号">
            <ElInputNumber
              v-model="local.headingSize"
              :min="20"
              :max="48"
              :step="0.01"
              :precision="2"
              controls-position="right"
              @change="emitChange"
            />
          </ElFormItem>
          <ElFormItem label="古籍句读">
            <div class="punct-row">
              <ElSwitch v-model="local.punctEnable" @change="emitChange" />
              <ElColorPicker
                v-if="local.punctEnable"
                v-model="local.punctColor"
                :predefine="punctColors"
                @change="onPunctColorChange"
              />
            </div>
          </ElFormItem>
        </ElCollapseItem>

        <ElCollapseItem v-if="showTree" title="世系图" name="tree">
          <ElFormItem label="排行">
            <ElSwitch v-model="local.tree.showRank" @change="emitChange" />
          </ElFormItem>
          <ElFormItem label="承继">
            <ElSwitch v-model="local.tree.showInherit" @change="emitChange" />
          </ElFormItem>
          <ElFormItem label="配偶">
            <ElRadioGroup v-model="local.tree.spouseFormat" @change="emitChange">
              <ElRadioButton value="full">全名</ElRadioButton>
              <ElRadioButton value="surname">某氏</ElRadioButton>
            </ElRadioGroup>
          </ElFormItem>
          <ElFormItem class="num-item" label="主字号">
            <ElInputNumber
              v-model="local.tree.mainSize"
              :min="8"
              :max="28"
              :step="1"
              controls-position="right"
              @change="emitChange"
            />
          </ElFormItem>
          <ElFormItem class="num-item" label="辅字号">
            <ElInputNumber
              v-model="local.tree.auxSize"
              :min="6"
              :max="25"
              :step="1"
              controls-position="right"
              @change="emitChange"
            />
          </ElFormItem>
          <ElFormItem class="num-item" label="横向间距">
            <ElInputNumber
              v-model="local.tree.gapX"
              :min="8"
              :max="80"
              :step="1"
              controls-position="right"
              @change="emitChange"
            />
          </ElFormItem>
          <ElFormItem class="num-item" label="层距">
            <ElInputNumber
              v-model="local.tree.gapY"
              :min="40"
              :max="140"
              :step="1"
              controls-position="right"
              @change="emitChange"
            />
          </ElFormItem>
          <ElFormItem class="num-item" label="配偶距">
            <ElInputNumber
              v-model="local.tree.spGap"
              :min="0"
              :max="36"
              :step="1"
              controls-position="right"
              @change="emitChange"
            />
          </ElFormItem>
          <ElFormItem class="num-item" label="取景留白">
            <ElInputNumber
              v-model="local.tree.padding"
              :min="0"
              :max="120"
              :step="1"
              controls-position="right"
              @change="emitChange"
            />
          </ElFormItem>
        </ElCollapseItem>

        <ElCollapseItem v-if="showRegister" title="世系录" name="register">
          <ElFormItem class="num-item" label="姓名字号">
            <ElInputNumber
              v-model="local.register.nameSize"
              :min="16"
              :max="48"
              :step="1"
              controls-position="right"
              @change="emitChange"
            />
          </ElFormItem>
          <ElFormItem class="num-item" label="传文字号">
            <ElInputNumber
              v-model="local.register.bioSize"
              :min="10"
              :max="24"
              :step="1"
              controls-position="right"
              @change="emitChange"
            />
          </ElFormItem>
          <ElFormItem class="num-item" label="传文行距">
            <ElInputNumber
              v-model="local.register.bioLineSpacing"
              :min="1"
              :max="2"
              :step="0.05"
              :precision="2"
              controls-position="right"
              @change="emitChange"
            />
          </ElFormItem>
          <ElFormItem label="姓名字重">
            <ElRadioGroup v-model="local.register.nameFontWeight" @change="emitChange">
              <ElRadioButton value="bold">加粗</ElRadioButton>
              <ElRadioButton value="normal">常规</ElRadioButton>
            </ElRadioGroup>
          </ElFormItem>
          <ElFormItem label="姓名字体">
            <ElSelect
              v-model="local.register.nameFontFamily"
              class="w-full font-select"
              filterable
              allow-create
              default-first-option
              clearable
              placeholder="沿用章名字体"
              @change="emitChange"
            >
              <ElOptionGroup label="推荐（系统字体）">
                <ElOption
                  v-for="p in systemFonts"
                  :key="`reg-name-${p.label}`"
                  :label="p.label"
                  :value="p.value"
                >
                  <span :style="previewStyle(p.value)">{{ p.sample || p.label }}</span>
                </ElOption>
              </ElOptionGroup>
              <ElOptionGroup v-if="localFonts.length" label="本机已安装">
                <ElOption
                  v-for="name in localFonts"
                  :key="`reg-name-local-${name}`"
                  :label="name"
                  :value="wrapLocal(name)"
                >
                  <span :style="{ fontFamily: wrapLocal(name) }">{{ name }}</span>
                </ElOption>
              </ElOptionGroup>
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="传文字体">
            <ElSelect
              v-model="local.register.bioFontFamily"
              class="w-full font-select"
              filterable
              allow-create
              default-first-option
              clearable
              placeholder="沿用正文字体"
              @change="emitChange"
            >
              <ElOptionGroup label="推荐（系统字体）">
                <ElOption
                  v-for="p in systemFonts"
                  :key="`reg-bio-${p.label}`"
                  :label="p.label"
                  :value="p.value"
                >
                  <span :style="previewStyle(p.value)">{{ p.sample || p.label }}</span>
                </ElOption>
              </ElOptionGroup>
              <ElOptionGroup v-if="localFonts.length" label="本机已安装">
                <ElOption
                  v-for="name in localFonts"
                  :key="`reg-bio-local-${name}`"
                  :label="name"
                  :value="wrapLocal(name)"
                >
                  <span :style="{ fontFamily: wrapLocal(name) }">{{ name }}</span>
                </ElOption>
              </ElOptionGroup>
            </ElSelect>
          </ElFormItem>
        </ElCollapseItem>
      </ElCollapse>
    </ElForm>

    <div class="volume-options-panel__actions">
      <ElButton :loading="saving" @click="onReset">恢复默认</ElButton>
      <ElButton type="primary" :loading="saving" @click="onSave">保存参数</ElButton>
    </div>
  </aside>
</template>

<script setup lang="ts">
  import { ElMessage } from 'element-plus'
  import {
    canQueryLocalFonts,
    listLocalFontFamilies,
    VOLUME_SYSTEM_FONT_PRESETS,
    wrapLocalFontFamily
  } from '@/utils/genealogy/local-fonts'
  import {
    DEFAULT_VOLUME_OPTIONS,
    VOLUME_BINDING_OPTIONS,
    VOLUME_MARGIN_MM,
    VOLUME_PAPER_PRESETS,
    normalizeVolumeOptions,
    type VolumeLayoutOptions
  } from '@/utils/genealogy/volume-options'

  defineOptions({ name: 'VolumeOptionsPanel' })

  const props = defineProps<{
    modelValue: VolumeLayoutOptions
    locked?: boolean
    saving?: boolean
    /** 谱书章节类型；世系图/世系录参数仅在对应章节已添加时展示 */
    chapterTypes?: Api.Chapter.ChapterType[]
  }>()

  const emit = defineEmits<{
    'update:modelValue': [VolumeLayoutOptions]
    change: [VolumeLayoutOptions]
    save: [VolumeLayoutOptions]
  }>()

  const paperPresets = VOLUME_PAPER_PRESETS
  const bindingOptions = VOLUME_BINDING_OPTIONS
  const marginRange = VOLUME_MARGIN_MM
  const systemFonts = VOLUME_SYSTEM_FONT_PRESETS
  const punctColors = ['#1a1208', '#c23b22', '#8c4a2f', '#1f4e79', '#2f6b4f']
  const paperLocked = computed(() => !!props.locked)
  const showTree = computed(() => (props.chapterTypes || []).includes('tree_diagram'))
  const showRegister = computed(() => (props.chapterTypes || []).includes('register'))
  const openPanels = ref<string[]>([])

  const local = reactive<VolumeLayoutOptions>(normalizeVolumeOptions(props.modelValue))
  const localFonts = ref<string[]>([])
  const loadingLocalFonts = ref(false)
  const localFontsLoaded = ref(false)

  const localFontBtnLabel = computed(() => {
    if (!canQueryLocalFonts()) return '本机字体需 Chrome/Edge'
    if (localFontsLoaded.value) return `已载入 ${localFonts.value.length} 个本机字体`
    return '读取本机字体'
  })

  const wrapLocal = (name: string) => wrapLocalFontFamily(name)
  const previewStyle = (family: string) => (family ? { fontFamily: family } : undefined)

  const knownFontValues = computed(() => {
    const set = new Set(systemFonts.map((p) => p.value))
    for (const name of localFonts.value) set.add(wrapLocal(name))
    return set
  })

  /** 当前值不在选项里时补一条，避免 ElSelect 显示空白像被还原 */
  const fontOrphan = (value: string) => {
    if (value === undefined || value === null) return null
    if (knownFontValues.value.has(value)) return null
    const short = value.split(',')[0]?.replace(/"/g, '').trim() || value
    return { value, label: short.slice(0, 32) }
  }
  const orphanBodyFont = computed(() => fontOrphan(local.bodyFontFamily))
  const orphanTitleFont = computed(() => fontOrphan(local.titleFontFamily))

  const snapshot = (): VolumeLayoutOptions =>
    normalizeVolumeOptions({ ...(local as VolumeLayoutOptions) })

  const syncFromProps = (v: VolumeLayoutOptions) => {
    const next = normalizeVolumeOptions(v)
    Object.assign(local, next)
  }

  watch(
    () => props.modelValue,
    (v) => {
      if (props.saving) return
      const next = normalizeVolumeOptions(v)
      const cur = snapshot()
      if (JSON.stringify(next) === JSON.stringify(cur)) return
      Object.assign(local, next)
    },
    { deep: true }
  )

  // 保存结束后强制与父级对齐（saving 期间 watch 会跳过）
  watch(
    () => props.saving,
    (saving, wasSaving) => {
      if (wasSaving && !saving) syncFromProps(props.modelValue)
    }
  )

  const emitChange = () => {
    const next = snapshot()
    if (props.locked && next.paper !== props.modelValue.paper) {
      local.paper = props.modelValue.paper
      next.paper = props.modelValue.paper
    }
    emit('update:modelValue', next)
    emit('change', next)
  }

  /** allow-create 时用户可能输入裸族名，包一层引号 */
  const normalizePickedFont = (v: unknown) => {
    const s = String(v ?? '').trim()
    if (!s) return ''
    if (s.includes(',')) return s
    return wrapLocalFontFamily(s)
  }

  const onBodyFontChange = (v: unknown) => {
    local.bodyFontFamily = normalizePickedFont(v)
    emitChange()
  }

  const onTitleFontChange = (v: unknown) => {
    local.titleFontFamily = normalizePickedFont(v)
    emitChange()
  }

  const onPunctColorChange = (v: string | null) => {
    local.punctColor = v || DEFAULT_VOLUME_OPTIONS.punctColor
    emitChange()
  }

  const loadLocalFonts = async () => {
    if (!canQueryLocalFonts()) {
      ElMessage.info('当前浏览器不支持读取本机字体，请使用 Chrome / Edge，或从推荐系统字体中选择')
      return
    }
    loadingLocalFonts.value = true
    try {
      const list = await listLocalFontFamilies()
      localFonts.value = list
      localFontsLoaded.value = true
      if (!list.length) {
        ElMessage.warning('未获取到本机字体（可能未授权或环境受限），请改用推荐系统字体')
      } else {
        ElMessage.success(`已载入 ${list.length} 个本机字体族`)
      }
    } finally {
      loadingLocalFonts.value = false
    }
  }

  const onReset = () => {
    Object.assign(local, { ...DEFAULT_VOLUME_OPTIONS })
    if (props.locked) local.paper = props.modelValue.paper
    emitChange()
  }

  const onSave = () => {
    // 先同步 v-model，再提交纯对象，避免保存瞬间被 watch/默认值冲掉
    const next = snapshot()
    emit('update:modelValue', next)
    emit('change', next)
    emit('save', next)
  }
</script>

<style scoped lang="scss">
  .volume-options-panel {
    display: flex;
    flex-direction: column;
    width: 280px;
    min-width: 260px;
    max-width: 320px;
    min-height: 0;
    border: 1px solid var(--art-card-border, var(--el-border-color-lighter));
    border-radius: 8px;
    background: var(--el-bg-color);
  }

  .volume-options-panel__head {
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 10px 12px;
    border-bottom: 1px solid var(--el-border-color-extra-light);
    font-size: 13px;
    font-weight: 600;
    flex-shrink: 0;
  }

  .volume-options-panel__form {
    flex: 1;
    min-height: 0;
    overflow: auto;
    padding: 4px 8px 4px;

    :deep(.el-collapse) {
      border: none;
    }

    :deep(.el-collapse-item__header) {
      height: 36px;
      line-height: 36px;
      font-size: 13px;
      font-weight: 600;
      background: transparent;
      border-bottom-color: var(--el-border-color-extra-light);
    }

    :deep(.el-collapse-item__wrap) {
      border-bottom: none;
      background: transparent;
    }

    :deep(.el-collapse-item__content) {
      padding: 8px 4px 4px;
    }

    :deep(.el-form-item) {
      margin-bottom: 12px;
    }

    :deep(.el-form-item.num-item) {
      display: flex;
      flex-direction: row;
      align-items: center;
      justify-content: space-between;

      .el-form-item__label {
        width: auto;
        height: 32px;
        margin-bottom: 0;
        padding: 0 8px 0 0;
        line-height: 32px;
      }

      .el-form-item__content {
        flex: 0 0 112px;
      }

      .el-input-number {
        width: 112px;
      }
    }
  }

  .punct-row {
    display: flex;
    align-items: center;
    gap: 10px;
  }

  .field-label {
    display: inline-flex;
    align-items: center;
    gap: 4px;
  }

  .hint {
    margin: 4px 0 0;
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }

  .font-actions {
    margin-top: 2px;
  }

  .font-select {
    :deep(.el-select__wrapper) {
      font-family: inherit;
    }
  }

  .volume-options-panel__actions {
    display: flex;
    justify-content: flex-end;
    gap: 8px;
    padding: 10px 12px;
    border-top: 1px solid var(--el-border-color-extra-light);
    flex-shrink: 0;
  }

  @media (max-width: 960px) {
    .volume-options-panel {
      width: 100%;
      max-width: none;
      max-height: 42vh;
    }
  }
</style>
