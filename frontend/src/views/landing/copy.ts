/** 官网首页文案 —— 对齐《家传云谱·官网首页预览.html》 */

export const brand = {
  name: '家传云谱',
  tagline: '专业的数字化修谱 SaaS 平台\n让修谱从此简单，让家族记忆永续传承'
}

export const nav = {
  links: [
    { label: '首页', to: '/' },
    { label: '产品功能', to: '/features' },
    { label: '寻根', to: '/explore' },
    { label: '版式展示', href: '/#layouts' },
    { label: '定价方案', to: '/pricing' },
    { label: '帮助中心', href: '/#faq' }
  ],
  login: '登录',
  trial: '免费试用',
  enterApp: '进入工作台',
  logout: '退出登录'
}

/** 首页寻根轻量条 · 官网 §2.3 */
export const exploreStrip = {
  tag: '寻根',
  title: '公开族谱，寻根问祖',
  desc: '浏览家族主动公开的谱牒，感受成品形态。无需登录；在世人物已脱敏。',
  cta: '去寻根'
}

export const hero = {
  titleLine1: '让修谱从此简单',
  titleAccent: '先录本房，再成全谱',
  subtitle:
    '家传云谱把人丁录入、世系关系与牒记式成稿串在一起。不用先找排版公司，也不用再把名单散落在 Excel 和微信群里——发起人统筹，各房采编分工，预览满意再导出。',
  primaryCta: '免费开始修谱',
  secondaryCta: '看看怎么卡在半路',
  secondaryHref: '#pain',
  trusts: ['30天免费试用', '无需信用卡', '先录几十人看效果']
}

/** 修谱常见卡点 · 官网首页 */
export const painSection = {
  tag: '修谱常见卡点',
  title: '卡在半路的，往往不是决心',
  desc: '对照一下你现在的做法——家传云谱按当前能力直接对症',
  items: [
    {
      icon: 'ri:file-excel-2-line',
      title: '资料太散',
      desc: '各房 Excel、聊天记录、口传对不上。统一字段录入人物与关系，列表和世系图同步。'
    },
    {
      icon: 'ri:printer-line',
      title: '成品太远',
      desc: '先排版再改内容，一改就返工。先理顺人丁，再出牒记式预览，满意后再谈印刷导出。'
    },
    {
      icon: 'ri:team-line',
      title: '协作太累',
      desc: '发起人变成催办中枢。拥有者建谱，采编录本房（一期角色），权限清楚少扯皮。'
    }
  ]
} as const

export const valuesSection = {
  tag: '核心价值',
  title: '为什么选择家传云谱',
  desc: '传统修谱规范 + 线上协作，让中小家族也能跑完首修',
  items: [
    {
      icon: 'ri:file-edit-line',
      title: '降低修谱门槛',
      desc: '结构化录入即可走向牒记式成稿，支持手动录入与 Excel 导入。个人可用快捷成谱，先出一版再扩大。'
    },
    {
      icon: 'ri:checkbox-circle-line',
      title: '保障修谱质量',
      desc: '五步成谱闭环；一期由拥有者代行校对把关，采编分工录入。流程清楚，内容可追溯。'
    },
    {
      icon: 'ri:shield-check-line',
      title: '数据拿得住',
      desc: '默认私有、公开由你定；软删除 + 回收站。对外浏览在世脱敏。先试用验证，再决定年付。'
    }
  ]
} as const

export const processSection = {
  tag: '修谱流程',
  title: '五步成谱，专业严谨',
  desc: '日常人丁管理与修谱流程双区融合；想快就走快捷成谱',
  steps: [
    { no: '壹', title: '项目启动', desc: '创建族谱，设置堂号始祖，配置项目与团队' },
    { no: '贰', title: '内容编排', desc: '规整世系，撰写谱文，完善章节内容' },
    { no: '叁', title: '校对', desc: '校勘批注，疑点复核，整改验收' },
    { no: '肆', title: '智能排版', desc: '选择版式，调整参数，生成定稿谱稿' },
    { no: '伍', title: '发布归档', desc: '版本封存，永久只读，可发起续修' }
  ],
  modes: [
    { strong: '快捷成谱 · 简易模式', text: '— 个人/小家族先跑通：建谱 → 录人 → 预览' },
    { strong: '五步成谱 · 标准模式', text: '— 团队首修：启动 → 编排 → 校对 → 排版 → 归档' }
  ]
}

export const featuresSection = {
  tag: '核心功能',
  title: '一期先把修谱主线做稳',
  desc: '下列表述对齐当前交付重点；更多版式与角色见版式区「规划中」与页尾',
  items: [
    {
      icon: 'ri:group-line',
      title: '人物与世系管理',
      desc: '结构化录入讳字号、世代、生卒等；维护父子、配偶等核心关系，自动生成世系图。'
    },
    {
      icon: 'ri:user-shared-line',
      title: '基础协作修谱',
      desc: '一期开放拥有者 + 采编。邀请房头录本房，汇总在同一部族谱，减少微信群来回。'
    },
    {
      icon: 'ri:book-open-line',
      title: '牒记式排版输出',
      desc: '一期主打牒记式预览与导出路径。排版参数可调；印刷级 PDF 按套餐开通。'
    },
    {
      icon: 'ri:archive-line',
      title: '发布与归档',
      desc: '发布即封存、历史只读。多期续修完整体验在后续规划，模型已预留。'
    },
    {
      icon: 'ri:ancient-pavilion-line',
      title: '家族文化（最小集）',
      desc: '一期可记录家规家训与家族大事记；姓氏源流、相册等后续补齐。'
    },
    {
      icon: 'ri:shield-check-line',
      title: '数据安全保障',
      desc: '回收站 + 软删除；公开模式由拥有者配置；寻根仅展示主动全网公开的谱。'
    }
  ]
} as const

export const layoutsSection = {
  tag: '版式展示',
  title: '先把牒记式用好',
  desc: '已上线突出展示，规划中如实标注，不把未交付能力当主卖点',
  items: [
    {
      badge: '已上线',
      badgeClass: '',
      title: '牒记式',
      desc: '以人物传记为主体，按世系排列，清晰易读，适合中小家族首修',
      preview: 'dieji'
    },
    {
      badge: '规划中',
      badgeClass: 'coming',
      title: '苏式垂丝',
      desc: '苏洵创立，世代为经，父子为纬（后续迭代）',
      preview: 'sushi'
    },
    {
      badge: '规划中',
      badgeClass: 'coming',
      title: '欧式分栏',
      desc: '五世一提，分栏排列（后续迭代）',
      preview: 'oushi'
    },
    {
      badge: '规划中',
      badgeClass: 'coming',
      title: '宝塔式',
      desc: '自上而下展现分支（后续迭代）',
      preview: 'baota'
    }
  ]
}

/** 信任说明 · 替无法核验的口碑案例 */
export const trustSection = {
  tag: '信任说明',
  title: '敢把家族资料放进来之前',
  desc: '口碑案例需真实素材后再上；现阶段把边界讲清楚',
  items: [
    {
      icon: 'ri:lock-line',
      title: '默认私有',
      desc: '全网公开才会进寻根；族内分享走独立链接。'
    },
    {
      icon: 'ri:eye-off-line',
      title: '在世脱敏',
      desc: '对外浏览强制最严在世脱敏，降低误传风险。'
    },
    {
      icon: 'ri:delete-bin-line',
      title: '误删可恢复',
      desc: '软删除进入回收站，按产品规则可恢复。'
    }
  ]
} as const

export const roadmapSection = {
  tag: '后续规划',
  title: '这些会做，但不是现在主推',
  items: ['苏式等更多版式', '主编/校勘等完整角色', '多期续修完整体验', '老谱 OCR 正式能力']
} as const

export const casesSection = {
  tag: '客户案例',
  title: '500+ 家族的共同选择',
  desc: '来自全国各地的家族正在使用家传云谱，记录属于他们的家族故事',
  items: [
    {
      avatar: '李',
      name: '李先生',
      meta: '陇西李氏 · 族谱主编 · 800余人',
      quote:
        '我们家族修谱折腾了三年都没搞定，用了家传云谱后，几个房头的叔叔各自负责录入，三个月就完成了初稿。排版出来的谱书非常专业，老人们都很满意。'
    },
    {
      avatar: '王',
      name: '王老师',
      meta: '三槐堂王氏 · 校勘员 · 300余人',
      quote:
        '作为一名退休教师，我对排版质量要求很高。家传云谱的牒记式排版非常规范，字体、行距、页码都很专业，生成的 PDF 直接送印刷厂就能印，省了一大笔排版费。'
    },
    {
      avatar: '张',
      name: '张先生',
      meta: '百忍堂张氏 · 发起人 · 500余人',
      quote:
        '最让我放心的是数据安全。之前存在电脑里的老谱资料差点丢了，现在用家传云谱，版本封存、回收站、多重备份，再也不怕数据出问题了。而且还能续修，后代可以接着增补。'
    }
  ]
}

export const pricingSection = {
  tag: '定价方案',
  title: '透明定价，按需选择',
  desc: '建议先试用跑通建谱与录入，再按家族规模选年付',
  note: '所有套餐均支持 7 天无理由退款 · 可随时升级套餐 · 详细对比见定价页',
  plans: [
    {
      id: 'trial',
      name: '试用套餐',
      desc: '想先体验的用户',
      amount: '免费',
      unit: '',
      period: '30 天体验期',
      featured: false,
      cta: '免费开始',
      ctaClass: 'btn-secondary',
      features: [
        { text: '1 个族谱', disabled: false },
        { text: '50 人额度', disabled: false },
        { text: '100MB 存储', disabled: false },
        { text: '仅自己使用', disabled: false },
        { text: '牒记式预览（水印）', disabled: false },
        { text: 'PDF 印刷版导出', disabled: true },
        { text: 'Excel 批量导入', disabled: true }
      ]
    },
    {
      id: 'basic',
      name: '基础年付',
      desc: '中小家族首选',
      amount: '¥299',
      unit: '/年',
      period: '约 ¥25 / 月',
      featured: true,
      badge: '最受欢迎',
      cta: '立即购买',
      ctaClass: 'btn-primary',
      features: [
        { text: '1 个族谱', disabled: false },
        { text: '500 人额度', disabled: false },
        { text: '2GB 存储空间', disabled: false },
        { text: '5 人协作', disabled: false },
        { text: '3 次续修', disabled: false },
        { text: '牒记式排版', disabled: false },
        { text: '印刷版 PDF 导出', disabled: false },
        { text: 'Excel 批量导入', disabled: false },
        { text: '工单客服支持', disabled: false }
      ]
    },
    {
      id: 'pro',
      name: '专业年付',
      desc: '大家族 / 专业团队',
      amount: '¥899',
      unit: '/年',
      period: '约 ¥75 / 月',
      featured: false,
      cta: '立即购买',
      ctaClass: 'btn-secondary',
      features: [
        { text: '5 个族谱', disabled: false },
        { text: '3000 人额度', disabled: false },
        { text: '10GB 存储空间', disabled: false },
        { text: '20 人协作', disabled: false },
        { text: '无限次续修', disabled: false },
        { text: '全部版式支持', disabled: false },
        { text: '印刷版 PDF + 批量导出', disabled: false },
        { text: 'Excel 批量导入', disabled: false },
        { text: '家族文化全量模块', disabled: false },
        { text: '工单 + 1对1 专属客服', disabled: false }
      ]
    }
  ]
}

export const faqSection = {
  tag: '常见问题',
  title: '试用前先看这些',
  desc: '决策类问题优先；完整帮助仍以产品内说明为准',
  items: [
    {
      q: '家人年纪大、电脑一般，能用吗？',
      a: '录入以表单为主。可先由发起人建谱，再请各房采编只录本房，降低单人负担。'
    },
    {
      q: '纸质老谱能直接变成电子谱吗？',
      a: '一期以手动录入和 Excel 导入为主。AI 老谱识别仍在验证，通过后再正式推广。'
    },
    {
      q: '数据安全吗？到期会清掉吗？',
      a: '支持回收站与软删除；公开范围由拥有者配置。订阅与留存以产品说明和套餐为准。'
    },
    {
      q: '现在有苏式垂丝吗？',
      a: '一期主打牒记式。苏式等版式在规划中，版式区已标注，不作为当前交付承诺。'
    },
    {
      q: '可以多人一起修吗？',
      a: '可以。一期为拥有者 + 采编；更细角色与双审流程后续迭代。'
    },
    {
      q: '生成的稿能拿去印刷吗？',
      a: '试用侧重预览核对；印刷级 PDF 导出按套餐开通，避免未定稿就付排版费。'
    }
  ]
}

export const ctaSection = {
  title: '开始你的家族修谱之旅',
  desc: '30 天免费试用，无需信用卡。\n先录本房一版，再召集全族。',
  button: '立即免费注册',
  trust: '7 天无理由退款保障 · 注册即可创建族谱'
}

export const footer = {
  about: '专业的数字化修谱 SaaS 平台<br>让修谱从此简单，让家族记忆永续传承',
  columns: [
    {
      title: '产品',
      links: [
        { label: '功能介绍', to: '/features' },
        { label: '寻根', to: '/explore' },
        { label: '定价方案', to: '/pricing' },
        { label: '版式展示', href: '/#layouts' },
        { label: '更新日志', href: '#', badge: 'V1.5' },
        { label: '路线图', href: '#', badge: 'V1.5' }
      ]
    },
    {
      title: '资源',
      links: [
        { label: '帮助中心', href: '/#faq' },
        { label: '使用教程', href: '/#faq' },
        { label: '常见问题', href: '/#faq' },
        { label: '修谱指南', href: '#', badge: 'V1.5' },
        { label: '博客', href: '#', badge: 'V1.5' }
      ]
    },
    {
      title: '公司',
      links: [
        { label: '关于我们', to: '/about' },
        { label: '品牌故事', to: '/about' },
        { label: '联系我们', href: 'mailto:support@jcyunpu.com' },
        { label: '合作伙伴', href: '#', badge: 'V1.5' },
        { label: '加入我们', href: '#', badge: 'V1.5' }
      ]
    },
    {
      title: '联系方式',
      links: [
        { label: '客服邮箱：support@jcyunpu.com', href: 'mailto:support@jcyunpu.com' },
        { label: '商务合作：bd@jcyunpu.com', href: 'mailto:bd@jcyunpu.com' },
        { label: '微信公众号', href: '#' },
        { label: '工作时间：9:00-18:00', href: '#' }
      ]
    }
  ],
  copyright: '© 2026 家传云谱. 保留所有权利.',
  legal: [
    { label: '用户协议', href: '#' },
    { label: '隐私政策', href: '#' },
    { label: '服务条款', href: '#' }
  ],
  /** 备案号；链接保持工信部 / 公安部查询入口 */
  filings: [
    {
      label: '黔ICP备2026015573号',
      href: 'https://beian.miit.gov.cn/',
      icon: undefined as string | undefined,
      image: false
    },
    {
      label: '贵公网安备52032702000223号',
      href: 'https://www.beian.gov.cn/portal/registerSystemInfo?recordcode=52032702000223',
      icon: undefined as string | undefined,
      /** 公安联网备案图标（见 assets/images/Filing icon.png） */
      image: true
    }
  ]
}

/** 产品功能页 · 官网设计文档 §四（简化 6 模块） */
export const featuresPage = {
  hero: {
    title: '六大核心能力，覆盖修谱全流程',
    desc: '从人丁录入到印刷定稿，从单人修谱到多人协作，家传云谱把专业修谱能力做成可落地的产品能力。'
  },
  modules: [
    {
      id: 'collect',
      icon: 'ri:group-line',
      title: '人物与世系管理',
      value: '结构化录入人丁与关系，世系清晰可查，为排版与校对打好数据底座。',
      points: [
        '讳、字、号、世代、生卒、籍贯、事迹等完整字段',
        'Excel 批量导入：模板填写 → 校验 → 一键入库',
        '父子、配偶、出继、嗣子等核心亲属关系',
        '人物照片与老谱扫描件等附件归档'
      ]
    },
    {
      id: 'collab',
      icon: 'ri:user-shared-line',
      title: '协作修谱',
      value: '按角色分工采编与校对，编辑锁防冲突，进度一目了然。',
      points: [
        'MVP 支持拥有者 + 采编；主编/校勘等角色 V1.5 扩展',
        '邀请协作、席位按套餐管控',
        '编辑锁机制，降低多人同时改写风险',
        '操作日志可追溯关键协作动作'
      ]
    },
    {
      id: 'layout',
      icon: 'ri:book-open-line',
      title: '智能排版',
      value: '传统版式参数可调，预览所见即所得，输出印刷级 PDF。',
      points: [
        'MVP 上线牒记式；苏式等版式按路线图扩展',
        '版式参数可调，锁定后可导出',
        '实时预览，调整后即时反馈',
        '印刷级 PDF 任务（套餐权限控制）'
      ]
    },
    {
      id: 'version',
      icon: 'ri:archive-line',
      title: '版本管理',
      value: '发布即封存，历史只读；续修增量增补，不篡改史料。',
      points: [
        '归档时全量快照封存',
        '历史版本只读不可篡改',
        '多期续修能力按套餐与版本节奏开放',
        '版本对比入口标注 V1.5'
      ]
    },
    {
      id: 'culture',
      icon: 'ri:ancient-pavilion-line',
      title: '家族文化',
      value: '家规家训与大事记结构化沉淀，让族谱不止名录。',
      points: [
        '家规家训：分类、排序、富文本条目',
        '家族大事记：时间轴 + 列表双视图',
        '姓氏源流 / 堂号 / 相册：V1.5 开放',
        '文化内容可纳入谱书相应篇章'
      ]
    },
    {
      id: 'security',
      icon: 'ri:shield-check-line',
      title: '数据安全',
      value: '回收站与软删除兜底，平台不主动删用户数据，传输加密。',
      points: [
        '删除进回收站，30 天可恢复',
        '额度占用规则清晰，彻底删除后释放',
        '用户数据自主权：平台不因欠费主动删库',
        'HTTPS 传输；关键操作审计留存'
      ]
    }
  ],
  cta: {
    title: '立刻体验完整修谱能力',
    button: '免费开始修谱'
  }
} as const

/** 定价页 · 官网设计文档 §五 */
export const pricingPage = {
  hero: {
    title: '透明定价，按需选择',
    desc: '试用即可建谱体验；年付套餐覆盖协作、额度与印刷导出。可随时升级，数据永久留存。'
  },
  compareTitle: '详细权益对比',
  compareRows: [
    { name: '价格', trial: '免费', basic: '¥299/年', pro: '¥899/年' },
    { name: '有效期', trial: '30天', basic: '365天', pro: '365天' },
    { name: '族谱数量', trial: '1个', basic: '1个', pro: '5个' },
    { name: '人物额度', trial: '50人', basic: '500人', pro: '3000人' },
    { name: '存储额度', trial: '100MB', basic: '2GB', pro: '10GB' },
    { name: '协作人数', trial: '1人', basic: '5人', pro: '20人' },
    { name: '续修次数', trial: '0次', basic: '3次', pro: '无限' },
    { name: '版式支持', trial: '牒记式预览', basic: '牒记式', pro: '牒记式 + 苏式' },
    { name: 'PDF导出', trial: '预览水印版', basic: '印刷版无水印', pro: '印刷版 + 批量' },
    { name: '批量导入', trial: '—', basic: '✓', pro: '✓' },
    { name: '家族文化', trial: '家规+大事记', basic: '家规+大事记', pro: '全量' },
    { name: '扩容包', trial: '—', basic: '✓', pro: '✓' },
    { name: '客服支持', trial: '帮助中心', basic: '工单', pro: '工单 + 1对1' }
  ],
  enterprise: {
    title: '企业 / 文化机构定制',
    desc: '面向姓氏研究会、大型宗族与文化机构：专属客户经理、培训实施、按需扩展协作与额度。',
    points: ['定制化协作与权限', '数据与合规咨询', '培训与实施服务', '商务一对一对接'],
    cta: '联系商务咨询',
    mailto: 'mailto:bd@jcyunpu.com'
  },
  faqs: [
    {
      q: '试用结束后数据会丢吗？',
      a: '不会。到期仅进入只读，续费后恢复编辑；平台不因欠费主动删除用户族谱数据。'
    },
    {
      q: '可以中途升级套餐吗？',
      a: '可以。升级后额度与协作人数按新套餐生效，历史数据完整保留。'
    },
    {
      q: '支持退款吗？',
      a: '支持 7 天无理由退款（以订单与协议约定为准）。'
    }
  ]
} as const

/** 关于我们 · 官网设计文档 §八（简化） */
export const aboutPage = {
  hero: {
    title: '我们为什么做家传云谱',
    desc: '修谱是中国人的文化传统，但传统方式门槛高、效率低、难以永续。我们希望用现代产品能力，让更多家族轻松修好谱、留住记忆。'
  },
  story: {
    title: '品牌故事',
    paragraphs: [
      '家谱不仅是名录，更是家族精神与历史脉络的载体。纸质修谱依赖专业班底，成本高、协作难、续修更难。',
      '家传云谱把「日常人丁管理」与「五步修谱流程」做成一体：平时可广录族人，需要时走标准或简易成谱路径，归档后版本可续修继承。',
      '我们坚持文档驱动的产品边界：先跑通最短可用路径，再按版本节奏扩展角色、版式与文化全量能力。'
    ]
  },
  principles: [
    {
      icon: 'ri:book-read-line',
      title: '文化优先',
      desc: '版式与流程尊重传统修谱习惯，而不是套用通用表格工具。'
    },
    {
      icon: 'ri:shield-check-line',
      title: '数据自主',
      desc: '用户数据归用户；回收站与审计兜底，平台不主动删库。'
    },
    {
      icon: 'ri:route-line',
      title: '节奏清晰',
      desc: 'MVP / V1.5 边界写进产品文档，避免把未上线能力卖成已交付。'
    }
  ],
  contact: {
    title: '联系我们',
    items: [
      { label: '客服邮箱', value: 'support@jcyunpu.com', href: 'mailto:support@jcyunpu.com' },
      { label: '商务合作', value: 'bd@jcyunpu.com', href: 'mailto:bd@jcyunpu.com' },
      { label: '工作时间', value: '工作日 9:00–18:00', href: '#' }
    ]
  },
  cta: {
    title: '一起把家族记忆交给时间',
    button: '免费开始修谱'
  }
} as const
