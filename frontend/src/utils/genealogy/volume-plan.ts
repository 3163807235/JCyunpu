/**
 * 成册计划装配 · 智能排版预览用
 * 仅收入内容编排「谱书章节」中用户已添加的章节，不强制封面/世系图等
 */
import { createVolumePlan } from 'family-tree-chart'
import type { BookLayoutOptions, ChapterKind, FamilyNode, PlanSeed, TreeTileOptions, VolumePlan } from 'family-tree-chart'
import { isStructuralChapterType } from '@/constants/chapter'
import {
  mmToPx,
  normalizeVolumeOptions,
  VOLUME_PAPER_PRESETS,
  type VolumeLayoutOptions
} from '@/utils/genealogy/volume-options'

/**
 * 业务类型 → 成册语义章（结构章不带 text；同 kind 多章靠唯一 id 并存）
 */
const CHAPTER_KIND_MAP: Record<Api.Chapter.ChapterType, ChapterKind> = {
  cover: 'cover',
  title_page: 'titlePage',
  toc: 'toc',
  preface: 'preface',
  fanli: 'editorialNotes',
  jiaxun: 'familyInstructions',
  ciji: 'hall',
  yiwen: 'literature',
  zhuanji: 'biography',
  xing_shi_yuan_liu: 'surnameOrigin',
  tang_hao_qi_yuan: 'hallOrigin',
  da_shi_ji: 'literature',
  tree_diagram: 'treeDiagram',
  register: 'register',
  postscript: 'postscript',
  other: 'literature'
}

/**
 * 富文本 → 纯文本；块级结束 / &lt;br&gt; 转为换行。
 * 注意：family-tree-chart 竖排会对单个 paragraph.text 执行 replace(/\\n/g,'')，
 * 段内换行无效，必须拆成多个 paragraph 块（见 htmlToTextBlocks）。
 */
function stripHtml(html: string): string {
  return (html || '')
    .replace(/\r\n/g, '\n')
    .replace(/\r/g, '\n')
    .replace(/<br\s*\/?>/gi, '\n')
    .replace(/<\/(?:p|div|li|h[1-6]|tr|blockquote)>/gi, '\n')
    .replace(/<(?:p|div|li|h[1-6]|tr|blockquote)(?:\s[^>]*)?>/gi, '\n')
    .replace(/<[^>]+>/g, '')
    .replace(/&nbsp;/gi, ' ')
    .replace(/&#160;/g, ' ')
    .replace(/&lt;/gi, '<')
    .replace(/&gt;/gi, '>')
    .replace(/&amp;/gi, '&')
    .replace(/&quot;/gi, '"')
    .replace(/\u00a0/g, ' ')
    .replace(/[ \t]+\n/g, '\n')
    .replace(/\n[ \t]+/g, '\n')
    .replace(/\n{3,}/g, '\n\n')
    .trim()
}

/** 按回车/段落拆成多个竖排 paragraph 块（换段≈换列起笔） */
function htmlToTextBlocks(html: string): { kind: 'paragraph'; text: string }[] {
  const parts = stripHtml(html)
    .split(/\n+/)
    .map((s) => s.trim())
    .filter(Boolean)
  if (!parts.length) {
    return [{ kind: 'paragraph', text: '（正文待补）' }]
  }
  return parts.map((text) => ({ kind: 'paragraph', text }))
}

export interface BuildVolumePlanInput {
  title: string
  clanName?: string
  edition?: string
  tree: FamilyNode
  chapters?: Api.Chapter.Item[]
  options?: Partial<VolumeLayoutOptions> | null
}

function treeTilesFromOptions(opt: VolumeLayoutOptions): TreeTileOptions {
  const tree = opt.tree
  const tiles: TreeTileOptions = {
    showRank: tree.showRank,
    showInherit: tree.showInherit,
    spouseFormat: tree.spouseFormat,
    gapX: tree.gapX,
    gapY: tree.gapY,
    mainSize: tree.mainSize,
    auxSize: tree.auxSize,
    spGap: tree.spGap,
    padding: tree.padding
  }
  return tiles
}

function registerOptionsFromVolume(opt: VolumeLayoutOptions): BookLayoutOptions {
  const reg = opt.register
  return {
    nameSize: reg.nameSize,
    bioSize: reg.bioSize,
    bioLineSpacing: reg.bioLineSpacing,
    nameFontWeight: reg.nameFontWeight,
    nameFontFamily: reg.nameFontFamily || opt.titleFontFamily || undefined,
    bioFontFamily: reg.bioFontFamily || opt.bodyFontFamily || undefined,
    enablePunct: opt.punctEnable,
    punctColor: opt.punctColor
  }
}

function chapterOverride(
  ch: Api.Chapter.Item,
  tree: FamilyNode,
  opt: VolumeLayoutOptions
): NonNullable<PlanSeed['chapters']>[number] {
  const kind = CHAPTER_KIND_MAP[ch.chapterType] || 'custom'
  const id = `chapter-${ch.id}`
  const title = ch.title?.trim() || '未命名章节'
  if (ch.chapterType === 'tree_diagram') {
    return {
      id,
      kind,
      title,
      enabled: true,
      content: { type: 'tree', root: tree, tiles: treeTilesFromOptions(opt) }
    }
  }
  if (ch.chapterType === 'register') {
    return {
      id,
      kind,
      title,
      enabled: true,
      content: { type: 'register', root: tree, options: registerOptionsFromVolume(opt) }
    }
  }
  if (isStructuralChapterType(ch.chapterType)) {
    return { id, kind, title, enabled: true }
  }
  return {
    id,
    kind,
    title,
    enabled: true,
    content: {
      type: 'text',
      blocks: htmlToTextBlocks(ch.contentHtml || '')
    }
  }
}

function applyVolumeOptions(seed: PlanSeed, raw?: Partial<VolumeLayoutOptions> | null): PlanSeed {
  const opt = normalizeVolumeOptions(raw)
  const paper = VOLUME_PAPER_PRESETS[opt.paper]
  return {
    ...seed,
    compiler: opt.compiler || undefined,
    compileDate: opt.compileDate || undefined,
    pageSetup: {
      pageWidth: paper.pageWidth,
      pageHeight: paper.pageHeight,
      // 边距 UI/存库为 mm；chart pageSetup 几何为 96dpi px
      margin: mmToPx(opt.margin),
      topMargin: mmToPx(opt.topMargin),
      bottomMargin: mmToPx(opt.bottomMargin),
      bindingType: opt.bindingType,
      bindingOffset: opt.bindingOffset,
      stapleCount: opt.stapleCount,
      sewingHoles: opt.sewingHoles
    },
    fonts: {
      bodySize: opt.bodySize,
      headingSize: opt.headingSize,
      bodyFontFamily: opt.bodyFontFamily || undefined,
      titleFontFamily: opt.titleFontFamily || undefined
    },
    punct: { enable: opt.punctEnable, color: opt.punctColor },
    toc: { maxLevel: opt.tocMaxLevel }
  }
}

/**
 * 成册结构 = 用户在谱书章节中添加并排序的全部章节（含封面/世系图等，若未添加则不出现）
 */
export function buildVolumePlan(input: BuildVolumePlanInput): VolumePlan {
  const bizChapters = [...(input.chapters || [])].sort(
    (a, b) => a.sortOrder - b.sortOrder || a.id - b.id
  )

  const opt = normalizeVolumeOptions(input.options)
  const chapterOverrides: NonNullable<PlanSeed['chapters']> = bizChapters.map((ch) =>
    chapterOverride(ch, input.tree, opt)
  )

  return createVolumePlan(
    applyVolumeOptions(
      {
        title: input.title || '族谱',
        clanName: input.clanName || undefined,
        edition: input.edition || undefined,
        tree: input.tree,
        includeStandard: false,
        chapters: chapterOverrides,
        order: chapterOverrides.map((c) => String(c.id))
      },
      input.options
    )
  )
}

/** 弹窗草稿预览用占位树（封面/序跋等不依赖真实世系） */
export const PREVIEW_STUB_TREE: FamilyNode = {
  id: 'preview-root',
  name: '始祖',
  gender: 'm',
  children: []
}

export interface BuildChapterDraftInput {
  bookTitle: string
  clanName?: string
  edition?: string
  /** 世系图/世系录必须提供；其它类型可省略 */
  tree?: FamilyNode | null
  chapterType: Api.Chapter.ChapterType
  chapterTitle: string
  contentHtml?: string
  options?: Partial<VolumeLayoutOptions> | null
}

/**
 * 单章成册计划 · 谱书章节弹窗左侧首叶预览
 * 世系图/世系录无树时返回 null
 */
export function buildChapterDraftPlan(input: BuildChapterDraftInput): VolumePlan | null {
  const needsTree = input.chapterType === 'tree_diagram' || input.chapterType === 'register'
  if (needsTree && !input.tree) return null

  const title = input.chapterTitle?.trim() || '未命名章节'
  const tree = input.tree || PREVIEW_STUB_TREE

  const opt = normalizeVolumeOptions(input.options)
  const chapter = chapterOverride(
    {
      id: 0,
      genealogyId: 0,
      chapterType: input.chapterType,
      title,
      contentHtml: input.contentHtml || '',
      sortOrder: 0,
      createdAt: ''
    },
    tree,
    opt
  )
  chapter.id = 'draft-preview'

  return createVolumePlan(
    applyVolumeOptions(
      {
        title: input.bookTitle || '族谱',
        clanName: input.clanName || undefined,
        edition: input.edition || undefined,
        tree,
        includeStandard: false,
        chapters: [chapter],
        order: ['draft-preview']
      },
      input.options
    )
  )
}
