/**
 * 成册版式参数 · 产品 §1.12 / §3.4 · 存 Project.layout_config.volume
 * 对齐 family-tree-chart PlanSeed.pageSetup / fonts / punct / toc
 *
 * 版式几何（边距）以毫米存库/调节；写入 chart 时按 96dpi 换算为 px。
 * bindingOffset 在库内本身即为 mm。
 */
export type VolumePaperPreset = 'a3_landscape' | 'a4_landscape'

/** family-tree-chart BindingType */
export type VolumeBindingType = 'none' | 'staple' | 'sewing' | 'perfect'

/** 版式几何单位；缺省或缺 'mm' 时按历史 px 兼容换算 */
export type VolumeGeometryUnit = 'mm' | 'px'

export interface VolumeLayoutOptions {
  paper: VolumePaperPreset
  /** 几何单位标记，新存一律 'mm' */
  geometryUnit: VolumeGeometryUnit
  /** 左右边距（版框距纸边，mm） */
  margin: number
  /** 天头（mm） */
  topMargin: number
  /** 地脚（mm） */
  bottomMargin: number
  /** 装订类型 */
  bindingType: VolumeBindingType
  /** 装订线离书脊中心偏移（mm，0–15） */
  bindingOffset: number
  /** 骑马钉数量 2–5 */
  stapleCount: number
  /** 锁线槽孔数量 3–12 */
  sewingHoles: number
  /**
   * 正文字体族（CSS font-family）；空=系统默认。
   * 仅存族名/回退栈，不内置商用字体文件 · 产品 §1.12.1
   */
  bodyFontFamily: string
  /** 章名/谱名字体族（CSS font-family）；空=系统默认 */
  titleFontFamily: string
  bodySize: number
  headingSize: number
  punctEnable: boolean
  /** 总目层级：0=仅章，1=章+节 */
  tocMaxLevel: 0 | 1
  compiler: string
  compileDate: string
}

/** family-tree-chart 纸张 px 基于 96dpi（A3 横 420×297mm → 1587×1123） */
export const VOLUME_PX_PER_MM = 96 / 25.4

export function mmToPx(mm: number): number {
  return mm * VOLUME_PX_PER_MM
}

export function pxToMm(px: number): number {
  return px / VOLUME_PX_PER_MM
}

function roundMm(v: number): number {
  return Math.round(v * 10) / 10
}

export const VOLUME_PAPER_PRESETS: Record<
  VolumePaperPreset,
  { label: string; pageWidth: number; pageHeight: number }
> = {
  a3_landscape: { label: 'A3 横版（筒子页）', pageWidth: 1587, pageHeight: 1123 },
  a4_landscape: { label: 'A4 横版', pageWidth: 1123, pageHeight: 794 }
}

export const VOLUME_BINDING_OPTIONS: { value: VolumeBindingType; label: string }[] = [
  { value: 'none', label: '无装订线' },
  { value: 'staple', label: '骑马钉' },
  { value: 'sewing', label: '锁线' },
  { value: 'perfect', label: '胶装' }
]

/** 边距默认约等于旧 px 默认（56/40/32 @96dpi） */
export const DEFAULT_VOLUME_OPTIONS: VolumeLayoutOptions = {
  paper: 'a3_landscape',
  geometryUnit: 'mm',
  margin: 14.8,
  topMargin: 10.6,
  bottomMargin: 8.5,
  bindingType: 'none',
  bindingOffset: 0,
  stapleCount: 2,
  sewingHoles: 6,
  // 正文宋体、标题黑体 · 产品 §1.12.1；值为本机常见系统字体回退栈
  bodyFontFamily:
    '"SimSun", "Songti SC", "STSong", "Noto Serif CJK SC", "Source Han Serif SC", serif',
  titleFontFamily:
    '"SimHei", "Heiti SC", "STHeiti", "Microsoft YaHei", "PingFang SC", sans-serif',
  bodySize: 18.67,
  headingSize: 34.67,
  punctEnable: true,
  tocMaxLevel: 1,
  compiler: '',
  compileDate: ''
}

/** 版式边距可调范围（mm） */
export const VOLUME_MARGIN_MM = {
  margin: { min: 4, max: 32 },
  topMargin: { min: 4, max: 37 },
  bottomMargin: { min: 4, max: 32 }
} as const

export function normalizeVolumeOptions(raw?: Partial<VolumeLayoutOptions> | null): VolumeLayoutOptions {
  const incoming = { ...(raw || {}) } as Partial<VolumeLayoutOptions> & Record<string, unknown>
  const unit = incoming.geometryUnit === 'mm' || incoming.geometryUnit === 'px'
    ? incoming.geometryUnit
    : undefined

  let margin = Number(incoming.margin)
  let topMargin = Number(incoming.topMargin)
  let bottomMargin = Number(incoming.bottomMargin)
  // 仅明确为历史 px，或无标记且数值像旧 px（>35，超出 mm 常用上限）时才换算
  const looksLikeLegacyPx =
    unit === 'px' ||
    (unit == null &&
      [margin, topMargin, bottomMargin].some((n) => Number.isFinite(n) && n > 35))
  if (looksLikeLegacyPx) {
    if (Number.isFinite(margin)) margin = roundMm(pxToMm(margin))
    if (Number.isFinite(topMargin)) topMargin = roundMm(pxToMm(topMargin))
    if (Number.isFinite(bottomMargin)) bottomMargin = roundMm(pxToMm(bottomMargin))
  }

  const base: VolumeLayoutOptions = {
    ...DEFAULT_VOLUME_OPTIONS,
    ...incoming,
    geometryUnit: 'mm',
    margin: Number.isFinite(margin) ? margin : DEFAULT_VOLUME_OPTIONS.margin,
    topMargin: Number.isFinite(topMargin) ? topMargin : DEFAULT_VOLUME_OPTIONS.topMargin,
    bottomMargin: Number.isFinite(bottomMargin) ? bottomMargin : DEFAULT_VOLUME_OPTIONS.bottomMargin
  }

  if (base.paper !== 'a3_landscape' && base.paper !== 'a4_landscape') {
    base.paper = 'a3_landscape'
  }
  const bindings: VolumeBindingType[] = ['none', 'staple', 'sewing', 'perfect']
  if (!bindings.includes(base.bindingType)) {
    base.bindingType = 'none'
  }
  base.tocMaxLevel = base.tocMaxLevel === 0 ? 0 : 1
  base.punctEnable = !!base.punctEnable
  base.margin = roundMm(
    clampNum(base.margin, VOLUME_MARGIN_MM.margin.min, VOLUME_MARGIN_MM.margin.max, DEFAULT_VOLUME_OPTIONS.margin)
  )
  base.topMargin = roundMm(
    clampNum(
      base.topMargin,
      VOLUME_MARGIN_MM.topMargin.min,
      VOLUME_MARGIN_MM.topMargin.max,
      DEFAULT_VOLUME_OPTIONS.topMargin
    )
  )
  base.bottomMargin = roundMm(
    clampNum(
      base.bottomMargin,
      VOLUME_MARGIN_MM.bottomMargin.min,
      VOLUME_MARGIN_MM.bottomMargin.max,
      DEFAULT_VOLUME_OPTIONS.bottomMargin
    )
  )
  base.bindingOffset = clampNum(base.bindingOffset, 0, 15, DEFAULT_VOLUME_OPTIONS.bindingOffset)
  base.stapleCount = Math.round(
    clampNum(base.stapleCount, 2, 5, DEFAULT_VOLUME_OPTIONS.stapleCount)
  )
  base.sewingHoles = Math.round(
    clampNum(base.sewingHoles, 3, 12, DEFAULT_VOLUME_OPTIONS.sewingHoles)
  )
  base.bodySize = clampNum(base.bodySize, 12, 28, DEFAULT_VOLUME_OPTIONS.bodySize)
  base.headingSize = clampNum(base.headingSize, 20, 48, DEFAULT_VOLUME_OPTIONS.headingSize)
  // 显式传入（含空串=系统默认）才覆盖；缺省字段保持 DEFAULT，避免被 undefined 洗成空
  base.bodyFontFamily =
    incoming.bodyFontFamily === undefined
      ? DEFAULT_VOLUME_OPTIONS.bodyFontFamily
      : sanitizeFontFamily(incoming.bodyFontFamily)
  base.titleFontFamily =
    incoming.titleFontFamily === undefined
      ? DEFAULT_VOLUME_OPTIONS.titleFontFamily
      : sanitizeFontFamily(incoming.titleFontFamily)
  base.compiler = String(base.compiler || '').slice(0, 64)
  base.compileDate = String(base.compileDate || '').slice(0, 32)
  base.geometryUnit = 'mm'
  return base
}

function sanitizeFontFamily(raw: unknown, max = 200): string {
  if (raw === undefined || raw === null) return ''
  return String(raw)
    .replace(/[\u0000-\u001f<>]/g, '')
    .trim()
    .slice(0, max)
}

function clampNum(v: unknown, min: number, max: number, fallback: number) {
  const n = Number(v)
  if (!Number.isFinite(n)) return fallback
  return Math.min(max, Math.max(min, n))
}

/** 从项目 layout_config 整包或 volume 子对象解析 */
export function volumeOptionsFromLayoutConfig(layoutConfig: unknown): VolumeLayoutOptions {
  if (!layoutConfig || typeof layoutConfig !== 'object') {
    return { ...DEFAULT_VOLUME_OPTIONS }
  }
  const root = layoutConfig as Record<string, unknown>
  const vol = (
    root.volume && typeof root.volume === 'object' ? root.volume : root
  ) as Partial<VolumeLayoutOptions>
  return normalizeVolumeOptions(vol)
}
