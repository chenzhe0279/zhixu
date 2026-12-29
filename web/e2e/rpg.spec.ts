import { test, expect } from '@playwright/test'

test('人生 RPG 登录保护与角色看板', async ({ page }) => {
  await page.goto('/')
  await page.locator('.app-tile[href="/apps/rpg"]').click()
  await expect(page.getByRole('heading', { name: '登录人生 RPG' })).toBeVisible()
  await expect(page.locator('.dashboard')).toHaveCount(0)
  expect((await page.request.get('/api/rpg/characters')).status()).toBe(401)
})

test('角色成长、任务四象限、打卡、周复盘和手机布局', async ({ page }) => {
  const today = '2026-12-29'
  const character = { id: 1, name: '林晓', vision: '成为独立开发者，做出自己喜欢的作品。' }
  const tasks = ['修复登录页异常', '学习数据库索引', '提交本周进度', '收集界面灵感', '完成项目原型'].map(
    (title, index) => ({
      id: index + 1,
      title,
      stageId: index === 4 ? 1 : 2,
      category: ['事业', '学习', '生活', '创造', '创造'][index],
      important: index < 2 || index === 4,
      urgent: index % 2 === 0,
      dueDate: index === 0 ? today : null,
      done: index === 4,
      priority: 2,
      version: 0,
    }),
  )
  const habits = ['晨跑 20 分钟', '阅读 30 分钟', '记录今日开销'].map((title, index) => ({
    id: index + 1,
    title,
    category: ['健康', '学习', '财富'][index],
    checked: index === 0,
    days: [12, 8, 5][index],
    archivedOn: null,
  }))
  const data = {
    today,
    character,
    characters: [character],
    bosses: [{ id: 1, title: '上线第一个独立项目' }],
    stages: [
      { id: 1, bossId: 1, title: '完成原型' },
      { id: 2, bossId: 1, title: '开发与测试' },
    ],
    tasks,
    habits,
    availableTasks: [],
    availableHabits: [],
    reviews: [],
    xp: 145,
    attributes: { 体魄: 12, 智识: 8, 魅力: 0, 创造: 2, 意志: 0, 财商: 5 },
  }
  await page.route('**/api/session', (r) =>
    r.fulfill({ json: { user: { displayName: '林晓' }, owner: false } }),
  )
  await page.route('**/api/rpg/characters', (r) => r.fulfill({ json: [character] }))
  await page.route('**/api/rpg/characters/1', (r) => r.fulfill({ json: data }))
  await page.goto('/apps/rpg')
  await expect(page.locator('.quadrants section')).toHaveCount(4)
  await expect(page.locator('.attributes b')).toHaveCount(6)
  await expect(page.locator('.badge-level')).toHaveText('Lv. 2')
  await expect(page.locator('.stage').first()).toContainText('1 / 1')
  if (process.env.ZX_CAPTURE) await page.screenshot({ path: '../.local/rpg.png', fullPage: true })
  await page.locator('.stage').first().click()
  await expect(page.locator('.tasks .row')).toHaveCount(0)
  await page.getByText('显示已完成').click()
  await expect(page.locator('.tasks .row')).toHaveCount(1)
  await page.getByText('写本周复盘').click()
  await expect(page.locator('textarea')).toHaveCount(4)
  await page.getByLabel('关闭', { exact: true }).click()
  await page.setViewportSize({ width: 375, height: 812 })
  await page.locator('.stage').first().click()
  await expect
    .poll(() => page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth))
    .toBe(true)
  if (process.env.ZX_CAPTURE) await page.screenshot({ path: '../.local/rpg-mobile.png', fullPage: true })
})
