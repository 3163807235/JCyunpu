/**
 * 修谱年份：公元 ⇄ 干支 双向换算
 * 产品 §3.4 项目启动 · 修谱年份（干支+公元）
 *
 * 公元→干支：取该公历年年中（6 月 1 日）对应农历年干支，
 * 使整年主要时段与民间纪年一致（如 2026→丙午）。
 */

import { Solar } from 'lunar-javascript'

const STEM = '甲乙丙丁戊己庚辛壬癸'
const BRANCH = '子丑寅卯辰巳午未申酉戌亥'

/** 规范化干支输入（去空白） */
export function normalizeGanZhi(raw: string): string {
  return String(raw || '')
    .trim()
    .replace(/\s+/g, '')
}

/** 是否合法干支二字 */
export function isValidGanZhi(raw: string): boolean {
  const g = normalizeGanZhi(raw)
  if (g.length !== 2) return false
  return STEM.includes(g[0]) && BRANCH.includes(g[1])
}

/** 公元年份 → 干支（如 2026 → 丙午） */
export function adYearToGanZhi(yearAd: number): string {
  if (!Number.isFinite(yearAd) || yearAd < 1 || yearAd > 9999) return ''
  const y = Math.trunc(yearAd)
  return Solar.fromYmd(y, 6, 1).getLunar().getYearInGanZhi()
}

/**
 * 干支 → 最接近 aroundYear 的公元年（60 年一循环）
 * 无效干支返回 null
 */
export function ganZhiToNearestAdYear(
  ganZhi: string,
  aroundYear = new Date().getFullYear()
): number | null {
  const target = normalizeGanZhi(ganZhi)
  if (!isValidGanZhi(target)) return null
  const base = Number.isFinite(aroundYear) ? Math.trunc(aroundYear) : new Date().getFullYear()
  let best: number | null = null
  let bestDist = Number.POSITIVE_INFINITY
  // 在 ±120 年内搜索最近匹配（覆盖两个甲子）
  for (let y = base - 120; y <= base + 120; y++) {
    if (y < 1 || y > 9999) continue
    if (adYearToGanZhi(y) !== target) continue
    const dist = Math.abs(y - base)
    if (dist < bestDist) {
      bestDist = dist
      best = y
    }
  }
  return best
}
