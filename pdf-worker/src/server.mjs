/**
 * 成册 PDF Worker · Playwright
 * POST /render { pages: string[], watermark?: string, pageWidthPx?, pageHeightPx? }
 * → application/pdf
 */
import express from 'express'
import { chromium } from 'playwright'
import { readFileSync, existsSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { dirname, join } from 'node:path'

const __dirname = dirname(fileURLToPath(import.meta.url))
const PORT = Number(process.env.PDF_WORKER_PORT || 3091)
const PAGE_W = 1587
const PAGE_H = 1123

/** 注入 family-tree-chart 样式，保证 getPageSvg 类名可着色 */
function loadVolumeCss() {
  const candidates = [
    join(__dirname, '../../frontend/node_modules/family-tree-chart/dist/style.css'),
    join(
      __dirname,
      '../../frontend/node_modules/.pnpm/family-tree-chart@1.7.3_vue@3.5.22_typescript@5.6.3_/node_modules/family-tree-chart/dist/style.css'
    )
  ]
  for (const p of candidates) {
    if (existsSync(p)) return readFileSync(p, 'utf8')
  }
  return ''
}

function escapeHtml(s) {
  return String(s)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}

function buildHtml({ pages, watermark, pageWidthPx, pageHeightPx, css }) {
  const w = pageWidthPx || PAGE_W
  const h = pageHeightPx || PAGE_H
  const body = pages
    .map((svg, i) => `<section class="leaf" data-leaf="${i}">${svg}</section>`)
    .join('\n')
  const wmLayer = watermark
    ? `<div class="wm">${Array.from({ length: 24 }, () => `<span>${escapeHtml(watermark)}</span>`).join('')}</div>`
    : ''

  return `<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8" />
<style>
@page { size: ${w}px ${h}px; margin: 0; }
html, body { margin: 0; padding: 0; background: #fff; }
.leaf {
  width: ${w}px;
  height: ${h}px;
  overflow: hidden;
  page-break-after: always;
  break-after: page;
  position: relative;
  background: #fffdf7;
}
.leaf:last-child { page-break-after: auto; break-after: auto; }
.leaf svg { display: block; width: ${w}px; height: ${h}px; }
.wm {
  position: fixed;
  inset: 0;
  z-index: 9999;
  pointer-events: none;
  display: flex;
  flex-wrap: wrap;
  align-content: space-around;
  justify-content: space-around;
  opacity: 0.18;
  font-size: 42px;
  color: #666;
  transform: rotate(-28deg);
  transform-origin: center;
}
.wm span { margin: 80px; white-space: nowrap; }
${css}
</style>
</head>
<body>
${wmLayer}
${body}
</body>
</html>`
}

const app = express()
app.use(express.json({ limit: '80mb' }))

app.get('/health', (_req, res) => {
  res.json({ ok: true, service: 'jcyunpu-pdf-worker' })
})

app.post('/render', async (req, res) => {
  const pages = req.body?.pages
  if (!Array.isArray(pages) || pages.length === 0) {
    res.status(400).json({ message: 'pages 不能为空' })
    return
  }
  if (pages.length > 800) {
    res.status(400).json({ message: '页数过多' })
    return
  }

  const pageWidthPx = Number(req.body.pageWidthPx) || PAGE_W
  const pageHeightPx = Number(req.body.pageHeightPx) || PAGE_H
  const watermark = req.body.watermark ? String(req.body.watermark) : ''
  const css = loadVolumeCss()
  const html = buildHtml({ pages, watermark, pageWidthPx, pageHeightPx, css })

  let browser
  try {
    browser = await chromium.launch({
      headless: true,
      args: ['--disable-dev-shm-usage', '--no-sandbox']
    })
    const page = await browser.newPage()
    await page.setViewportSize({ width: pageWidthPx, height: pageHeightPx })
    await page.setContent(html, { waitUntil: 'networkidle', timeout: 120_000 })
    await page.waitForTimeout(400)
    const pdf = await page.pdf({
      width: `${pageWidthPx}px`,
      height: `${pageHeightPx}px`,
      printBackground: true,
      margin: { top: '0', right: '0', bottom: '0', left: '0' },
      preferCSSPageSize: true
    })
    res.setHeader('Content-Type', 'application/pdf')
    res.setHeader('Content-Disposition', 'attachment; filename="volume.pdf"')
    res.send(Buffer.from(pdf))
  } catch (e) {
    console.error('[pdf-worker]', e)
    res.status(500).json({ message: e?.message || 'PDF 渲染失败' })
  } finally {
    if (browser) await browser.close().catch(() => {})
  }
})

app.listen(PORT, () => {
  console.log(`[pdf-worker] http://127.0.0.1:${PORT}  (POST /render)`)
})
