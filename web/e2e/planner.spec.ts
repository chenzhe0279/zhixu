import { test, expect, type Page } from '@playwright/test'

async function login(page: Page) {
  await page.goto('/')
  await page.locator('.app-tile[href="/apps/planner"]').click()
  await page.getByLabel('登录账号').fill('admin')
  await page.getByLabel('登录密码').fill(process.env.ZX_E2E_PASSWORD!)
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await expect(page.getByRole('heading', { name: '我的一天' })).toBeVisible()
}

test('个人待办新增、搜索、完成与删除', async ({ page }) => {
  await login(page)
  const name = '待办测试' + Date.now()
  const row = page.locator('.row').filter({ hasText: name })
  await page.getByText('添加待办').click()
  await page.getByLabel('待办名称').fill(name)
  await page.getByLabel('优先级').selectOption('3')
  await page.getByText('保存待办').click()
  await expect(page.getByRole('dialog')).toHaveCount(0)
  await page.getByLabel('搜索待办').fill(name)
  await expect(row).toContainText('高优先级')
  await page.reload()
  await expect(row).toContainText('高优先级')
  await row.locator('.tick').click()
  await expect(row).toHaveCount(0)
  await page.getByRole('button', { name: '已完成', exact: true }).click()
  await expect(row.locator('.tick')).toHaveAttribute('aria-pressed', 'true')
  await row.locator('.icon').click()
  await page.getByText('删除', { exact: true }).click()
  await page.getByText('确认删除').click()
  await expect(row).toHaveCount(0)
})

test('闰年热力图、跨年查看、补打、撤销及手机布局', async ({ page }) => {
  const today = '2024-12-03'
  const habits = ['晨间跑步 3 公里', '读书 30 分钟', '背 20 个单词', '记录今日开销'].map((title, i) => ({
    id: i + 1,
    title,
    startDate: '2023-12-01',
    archivedOn: null,
    streak: [15, 15, 0, 0][i],
  }))
  const tasks = ['完成数据库课程作业', '整理项目周报', '预约周末羽毛球场', '给小组发会议纪要'].map(
    (title, i) => ({
      id: i + 1,
      title,
      dueDate: [today, '2024-12-04', '2024-12-06', null][i],
      priority: [3, 2, 1, 2][i],
      done: false,
      version: 0,
    }),
  )
  let checks: { day: string; habitId: number }[] = []
  for (let i = 0; i < 338; i++) {
    const day = new Date(Date.UTC(2024, 0, i + 1)).toISOString().slice(0, 10)
    const count = i < 210 ? 0 : i >= 323 ? 2 : (i * 17) % 31 < 16 ? 0 : 1 + ((i * 13) % 4)
    for (let id = 1; id <= count; id++) checks.push({ day, habitId: id })
  }
  await page.route('**/api/session', (route) =>
    route.fulfill({ json: { user: { displayName: '林晓' }, owner: false } }),
  )
  await page.route('**/api/planner**', async (route) => {
    const request = route.request()
    const url = new URL(request.url())
    if (request.method() === 'PUT') {
      const parts = url.pathname.split('/')
      const day = parts.at(-1)!
      const habitId = Number(parts.at(-3))
      checks = checks.filter((c) => c.day !== day || c.habitId !== habitId)
      if (request.postDataJSON().done) checks.push({ day, habitId })
      return route.fulfill({ status: 204 })
    }
    const year = Number(url.searchParams.get('year') ?? 2024)
    return route.fulfill({
      json: {
        today,
        year,
        habits,
        tasks,
        checks: checks.filter((c) => c.day.startsWith(String(year))),
        todayChecks: checks.filter((c) => c.day === today).map((c) => c.habitId),
      },
    })
  })
  await page.goto('/apps/planner')
  await expect(page.locator('.matrix button')).toHaveCount(366)
  await expect(page.locator('.matrix span')).toHaveCount(12)
  expect(await page.locator('.scroll').evaluate((el) => el.scrollWidth - el.clientWidth)).toBeLessThanOrEqual(
    1,
  )
  await expect(page.locator('[data-date="2024-12-04"]')).toBeDisabled()
  if (process.env.ZX_CAPTURE) await page.screenshot({ path: '../.local/planner.png', fullPage: true })
  await page.getByLabel('上一年').click()
  await expect(page.locator('.matrix button')).toHaveCount(365)
  await expect(page.getByLabel('晨间跑步 3 公里 今日打卡')).toHaveAttribute('aria-pressed', 'true')
  await page.getByLabel('下一年').click()
  const cell = page.locator('[data-date="2024-02-29"]')
  await cell.focus()
  await page.keyboard.press('ArrowRight')
  await expect(page.locator('[data-date="2024-03-07"]')).toBeFocused()
  await cell.click()
  await page.getByRole('button', { name: '打卡', exact: true }).first().click()
  await expect(cell).toHaveAttribute('data-level', '1')
  await page.getByText('撤销打卡').click()
  await expect(cell).toHaveAttribute('data-level', '0')
  await page.getByLabel('关闭', { exact: true }).click()
  await page.setViewportSize({ width: 375, height: 812 })
  await expect
    .poll(() => page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth))
    .toBe(true)
  await page.reload()
  await page.locator('.calendar').scrollIntoViewIfNeeded()
  await expect(page.locator('.matrix .today')).toBeInViewport()
  if (process.env.ZX_CAPTURE) await page.screenshot({ path: '../.local/planner-mobile.png', fullPage: true })
})
