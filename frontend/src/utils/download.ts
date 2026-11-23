import { useUserStore } from '@/store/modules/user'

async function fetchAuthedBlob(url: string): Promise<{ blob: Blob; filename?: string }> {
  if (!url) throw new Error('下载地址未就绪')

  // mock / 绝对外链：无鉴权头场景由调用方自行打开
  if (url.startsWith('mock://') || /^https?:\/\//i.test(url)) {
    const res = await fetch(url)
    if (!res.ok) throw new Error(`下载失败（${res.status}）`)
    return { blob: await res.blob(), filename: inferFilename(url, res) }
  }

  const token = useUserStore().accessToken
  const headers: HeadersInit = {}
  if (token) {
    headers.Authorization = token.startsWith('Bearer ') ? token : `Bearer ${token}`
  }

  const res = await fetch(url, { headers })
  if (!res.ok) {
    let msg = `下载失败（${res.status}）`
    try {
      const body = await res.json()
      if (body?.msg) msg = body.msg
    } catch {
      /* ignore */
    }
    throw new Error(msg)
  }

  return { blob: await res.blob(), filename: inferFilename(url, res) }
}

/**
 * 带鉴权下载受保护文件（window.open 不会带 Authorization，会 401）
 */
export async function downloadAuthedFile(url: string, filename?: string) {
  if (!url) throw new Error('下载地址未就绪')
  if (url.startsWith('mock://') || /^https?:\/\//i.test(url)) {
    window.open(url, '_blank')
    return
  }

  const { blob, filename: inferred } = await fetchAuthedBlob(url)
  const objectUrl = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = objectUrl
  a.download = filename || inferred || 'download.pdf'
  document.body.appendChild(a)
  a.click()
  a.remove()
  URL.revokeObjectURL(objectUrl)
}

/** 带鉴权打开 PDF（新标签），可选自动调起打印 */
export async function openAuthedPdf(url: string, opts?: { print?: boolean }) {
  if (!url) throw new Error('地址未就绪')
  if (url.startsWith('mock://') || /^https?:\/\//i.test(url)) {
    const win = window.open(url, '_blank')
    if (!win) throw new Error('请允许弹窗后重试')
    return
  }

  const { blob } = await fetchAuthedBlob(url)
  const objectUrl = URL.createObjectURL(blob)
  const win = window.open(objectUrl, '_blank')
  if (!win) {
    URL.revokeObjectURL(objectUrl)
    throw new Error('请允许弹窗后重试')
  }
  if (opts?.print) {
    win.addEventListener('load', () => {
      try {
        win.focus()
        win.print()
      } catch {
        /* ignore */
      }
    })
  }
  // 延迟释放，避免标签页未加载完就失效
  setTimeout(() => URL.revokeObjectURL(objectUrl), 60_000)
}

function inferFilename(url: string, res: Response): string | undefined {
  const cd = res.headers.get('Content-Disposition') || ''
  const m = /filename\*?=(?:UTF-8''|")?([^\";]+)/i.exec(cd)
  if (m?.[1]) {
    try {
      return decodeURIComponent(m[1].replace(/"/g, ''))
    } catch {
      return m[1].replace(/"/g, '')
    }
  }
  const path = url.split('?')[0]
  const last = path.split('/').pop()
  return last && last.includes('.') ? last : undefined
}
