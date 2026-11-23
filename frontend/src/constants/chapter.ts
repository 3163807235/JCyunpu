/** 谱书章节类型文案 · 产品 §1.7.15（含成册结构章，均自主添加） */
export const CHAPTER_TYPE_LABELS: Record<Api.Chapter.ChapterType, string> = {
  cover: '封面',
  title_page: '扉页',
  toc: '总目',
  preface: '谱序',
  fanli: '凡例',
  jiaxun: '家训',
  ciji: '祠记',
  yiwen: '艺文',
  zhuanji: '传记',
  xing_shi_yuan_liu: '姓氏源流',
  tang_hao_qi_yuan: '堂号起源',
  da_shi_ji: '大事记',
  tree_diagram: '世系图',
  register: '世系录',
  postscript: '后记',
  other: '其他'
}

/** 成册结构章：由排版引擎按版式生成，无需富文本正文 */
export const STRUCTURAL_CHAPTER_TYPES: ReadonlySet<Api.Chapter.ChapterType> = new Set([
  'cover',
  'title_page',
  'toc',
  'tree_diagram',
  'register'
])

export function isStructuralChapterType(type: Api.Chapter.ChapterType): boolean {
  return STRUCTURAL_CHAPTER_TYPES.has(type)
}
