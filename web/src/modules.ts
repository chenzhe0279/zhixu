import { defineAsyncComponent, type Component } from 'vue'
import { BookOpenText, GraduationCap, Gamepad2, ListChecks, Sparkles, Sun, Swords, Earth, CodeXml } from '@lucide/vue'

export type SpaceApp = {
  id: string
  title: string
  description: string
  path: string
  image: string
  icon: Component
  accent: string
  access: 'login' | 'public'
  load?: () => Promise<{ default: Component }>
}

// Only trusted, build-time entries are accepted. Register new internal modules under /apps/<id>.
export const modules: SpaceApp[] = [
  {
    id: 'campus',
    title: '学生管理系统',
    description: '管理学籍、班级、课程与成绩',
    path: '/campus',
    image: '/covers/campus.svg',
    icon: GraduationCap,
    accent: '#3169e8',
    access: 'login',
    load: () => import('./App.vue'),
  },
  {
    id: 'blog',
    title: '个人博客',
    description: '阅读随笔、技术笔记与生活记录',
    path: '/blog',
    image: '/covers/ridge.svg',
    icon: BookOpenText,
    accent: '#187666',
    access: 'public',
    load: () => import('./Blog.vue'),
  },
  {
    id: 'arcade',
    title: '摸鱼街机',
    description: '贪吃蛇、扫雷等 8 款小游戏',
    path: '/apps/arcade',
    image: '/covers/arcade.png',
    icon: Gamepad2,
    accent: '#7046cf',
    access: 'public',
    load: () => import('./Arcade.vue'),
  },
  {
    id: 'planner',
    title: '待办与打卡',
    description: '安排待办，追踪每日习惯',
    path: '/apps/planner',
    image: '/covers/planner.svg',
    icon: ListChecks,
    accent: '#087fb7',
    access: 'login',
    load: () => import('./Planner.vue'),
  },
  {
    id: 'fortune',
    title: '星月占卜',
    description: '每日塔罗、星座运势与宜忌',
    path: '/apps/fortune',
    image: '/covers/fortune.webp',
    icon: Sparkles,
    accent: '#7357bc',
    access: 'public',
    load: () => import('./Fortune.vue'),
  },
  {
    id: 'quotes',
    title: '每日一笺',
    description: '每日励志语录与五种风格海报',
    path: '/apps/quotes',
    image: '/covers/quotes.webp',
    icon: Sun,
    accent: '#bd6623',
    access: 'public',
    load: () => import('./DailyQuote.vue'),
  },
  {
    id: 'rpg',
    title: '人生 RPG',
    description: '角色成长、目标关卡与每周复盘',
    path: '/apps/rpg',
    image: '/covers/rpg.webp',
    icon: Swords,
    accent: '#277b62',
    access: 'login',
    load: () => import('./LifeRpg.vue'),
  },
  {
    id: 'earth',
    title: '地球Online',
    description: '从出生到晚年的模拟人生',
    path: '/apps/earth',
    image: '/covers/earth.webp',
    icon: Earth,
    accent: '#2275c0',
    access: 'public',
    load: () => import('./EarthOnline.vue'),
  },
  {
    id: 'practice',
    title: '算法练习场',
    description: '分专题刷题、在线运行与题解',
    path: '/apps/practice',
    image: '/covers/practice.webp',
    icon: CodeXml,
    accent: '#355adb',
    access: 'public',
    load: () => import('./Practice.vue'),
  },
]

export function resolveApp(path: string) {
  const entry = modules.find((item) => item.load && (path === item.path || path.startsWith(item.path + '/')))
  return entry?.load ? defineAsyncComponent(entry.load) : defineAsyncComponent(() => import('./Portal.vue'))
}
