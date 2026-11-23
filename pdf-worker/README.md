# 家传云谱 · PDF Worker（Playwright）

将成册页 SVG（`FamilyTreeVolume.getPageSvg`）合成为完整多页 PDF。

## 启动

```bash
cd pdf-worker
npm install
npm run install:browser
npm start
```

默认端口 `3091`。健康检查：`GET /health`

## 接口

`POST /render`

```json
{
  "pages": ["<svg>...</svg>", "..."],
  "watermark": "家传云谱试用版",
  "pageWidthPx": 1587,
  "pageHeightPx": 1123
}
```

返回 `application/pdf`。

后端环境变量：`PDF_WORKER_URL=http://127.0.0.1:3091`
