/**
 * 成册正文字体 · 产品 §1.12.1
 * 不内置商用字体文件，仅使用系统/本机已安装字体族名，避免版权纠纷。
 */

export interface VolumeFontPreset {
  /** 写入 pageSetup.fonts 的 CSS font-family 值 */
  value: string
  label: string
  /** 选项预览用短名 */
  sample?: string
}

/** 与产品表一致的系统常见族（Windows / macOS 本地名回退） */
export const VOLUME_SYSTEM_FONT_PRESETS: VolumeFontPreset[] = [
  {
    value: '',
    label: '系统默认',
    sample: '默认'
  },
  {
    value: '"SimSun", "Songti SC", "STSong", "Noto Serif CJK SC", "Source Han Serif SC", serif',
    label: '宋体',
    sample: '宋体'
  },
  {
    value: '"FangSong", "STFangsong", "仿宋", "Songti SC", serif',
    label: '仿宋',
    sample: '仿宋'
  },
  {
    value: '"KaiTi", "STKaiti", "Kaiti SC", "楷体", serif',
    label: '楷体',
    sample: '楷体'
  },
  {
    value: '"SimHei", "Heiti SC", "STHeiti", "Microsoft YaHei", "PingFang SC", sans-serif',
    label: '黑体',
    sample: '黑体'
  }
]

declare global {
  interface Window {
    queryLocalFonts?: (options?: { postscriptNames?: string[] }) => Promise<
      Array<{
        family: string
        fullName: string
        postscriptName: string
        style: string
      }>
    >
  }
}

export function canQueryLocalFonts(): boolean {
  return typeof window !== 'undefined' && typeof window.queryLocalFonts === 'function'
}

/** 读取本机已安装字体族（需浏览器 Local Font Access 授权；失败返回空） */
export async function listLocalFontFamilies(): Promise<string[]> {
  if (!canQueryLocalFonts()) return []
  try {
    const faces = await window.queryLocalFonts!()
    const set = new Set<string>()
    for (const f of faces) {
      const name = String(f.family || '').trim()
      if (name) set.add(name)
    }
    return [...set].sort((a, b) => a.localeCompare(b, 'zh-CN'))
  } catch {
    return []
  }
}

/** 将本机族名包成可写入 CSS 的 font-family（带引号 + 通用回退） */
export function wrapLocalFontFamily(family: string): string {
  const name = String(family || '').trim()
  if (!name) return ''
  if (name.includes(',')) return name.slice(0, 200)
  const quoted = name.includes('"') ? name : `"${name.replace(/"/g, '')}"`
  return `${quoted}, serif`.slice(0, 200)
}

export function sanitizeFontFamily(raw: unknown, max = 200): string {
  const s = String(raw ?? '')
    .replace(/[\u0000-\u001f<>]/g, '')
    .trim()
  return s.slice(0, max)
}
