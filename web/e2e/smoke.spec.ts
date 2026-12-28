import { test, expect, type Page } from '@playwright/test'

async function snapshot(page: Page, name: string) {
  if (process.env.ZX_CAPTURE)
    await page.screenshot({ path: '../.local/' + name + '.png', fullPage: true, animations: 'disabled' })
}
async function fit(page: Page) {
  const widths = await page.evaluate(() => [document.body.scrollWidth, document.documentElement.clientWidth])
  expect(widths[0]).toBeLessThanOrEqual(widths[1])
}
test.beforeEach(async ({ page }) => {
  await page.goto('/campus')
  await expect(page.locator('#username')).toBeVisible()
  await snapshot(page, 'login')
  await page.locator('#username').fill('admin')
  await page.locator('#password').fill(process.env.ZX_E2E_PASSWORD!)
  await page.getByRole('button', { name: '登录系统' }).click()
  await expect(page.getByText('最近新增学生')).toBeVisible()
})

test('工作台、七个入口和窄屏导航', async ({ page }) => {
  const failures: string[] = []
  page.on('pageerror', (e) => failures.push(e.message))
  await expect(page.locator('.latest tbody tr').first()).toBeVisible()
  for (const width of [1440, 1024, 768, 375]) {
    await page.setViewportSize({ width, height: 940 })
    await fit(page)
    await snapshot(page, 'home-' + width)
  }
  await page.getByRole('button', { name: '打开菜单' }).click()
  await page.getByRole('link', { name: '学生管理' }).click()
  await expect(page.locator('.students .person').first()).toBeVisible()
  await fit(page)
  await snapshot(page, 'students-mobile')
  await page.setViewportSize({ width: 1440, height: 960 })
  for (const [hash, title] of Object.entries({
    students: '学生管理',
    classes: '班级管理',
    courses: '课程管理',
    grades: '成绩管理',
    accounts: '账号权限',
    audit: '操作日志',
  })) {
    await page.getByRole('link', { name: title }).click()
    await expect(page.getByRole('heading', { name: title, exact: true })).toBeVisible()
    await expect(page.locator('tbody tr').first()).toBeVisible()
    await fit(page)
    await snapshot(page, hash)
    await page.setViewportSize({ width: 375, height: 820 })
    await fit(page)
    await page.setViewportSize({ width: 1440, height: 960 })
  }
  expect(failures).toEqual([])
  await page.getByRole('button', { name: '退出登录' }).click()
  await expect(page.locator('#password')).toBeVisible()
})

test('新增、检索、档案查看与删除，统计更新', async ({ page }) => {
  const no = 'QA' + Date.now()
  const before = await page.locator('.metric strong').first().innerText()
  await page.getByRole('button', { name: '新增学生' }).click()
  await page.locator('#student-no').fill(no)
  await page.locator('#student-name').fill('演示验收')
  await page.locator('#student-gender').selectOption('女')
  await page.locator('#student-group').selectOption({ index: 1 })
  await snapshot(page, 'form')
  await page.getByRole('button', { name: '保存档案' }).click()
  await expect(page.locator('.person').filter({ hasText: no })).toBeVisible()
  await page.getByRole('link', { name: '工作台' }).click()
  await expect(page.locator('.metric strong').first()).toHaveText(
    (Number(before.replaceAll(',', '')) + 1).toLocaleString('zh-CN'),
  )
  const search = page.getByPlaceholder('搜索姓名或学号', { exact: true })
  await search.fill(no)
  await search.press('Enter')
  await page.locator('.person').filter({ hasText: no }).click()
  await expect(page.locator('dialog')).toContainText(no)
  await page.keyboard.press('Escape')
  await page.getByRole('button', { name: '删除演示验收' }).click()
  await page.getByRole('button', { name: '确认删除' }).click()
  await expect(page.locator('.person').filter({ hasText: no })).toHaveCount(0)
  await page.getByRole('link', { name: '工作台' }).click()
  await expect(page.locator('.metric strong').first()).toHaveText(before)
})

test('建班、导入、建课、批量选课、登分与档案联动', async ({ page }) => {
  const tag = 'ZX' + Date.now(),
    title = '验收课程' + tag
  const button = (name: string) => page.getByRole('button', { name, exact: true })
  const nav = (name: string) => page.getByRole('link', { name, exact: true }).click()
  const req = page.request
  const headers = { 'X-CSRF-TOKEN': (await (await req.get('/api/csrf')).json()).token }
  const list = async (url: string) => (await (await req.get('/api/' + url)).json()).items
  const remove = async (type: string, row: { id: number; version: number }) =>
    expect(
      (await req.delete('/api/' + type + '/' + row.id + '?version=' + row.version, { headers })).status(),
    ).toBe(204)
  try {
    await nav('班级管理')
    await button('新增班级').click()
    await page.locator('#class-name').fill(tag)
    await page.locator('#class-major').fill('测试专业')
    await page.locator('#class-advisor').fill('测试老师')
    await button('保存班级').click()
    await expect(page.locator('dialog')).toHaveCount(0)
    await nav('学生管理')
    await button('批量导入').click()
    const csv = [
      '学号,姓名,性别,班级,学籍状态,联系电话,电子邮箱',
      tag + '1,验收甲,男,' + tag + ',在读,,',
      tag + '2,验收乙,女,' + tag + ',在读,,',
    ].join('\r\n')
    await page
      .locator('input[type=file]')
      .setInputFiles({ name: 'students.csv', mimeType: 'text/csv', buffer: Buffer.from(csv) })
    await button('确认导入').click()
    await expect(page.locator('.person').filter({ hasText: tag })).toHaveCount(2)
    await nav('课程管理')
    await button('新增课程').click()
    await page.getByPlaceholder('例如 数据结构与算法').fill(title)
    await page.getByPlaceholder('例如 CS201').fill(tag)
    await page.getByPlaceholder('教师姓名').fill('测试老师')
    await button('保存课程').click()
    await button(title).click()
    await button('批量选课').click()
    await page.getByLabel('搜索在读学生').fill(tag)
    await expect(page.locator('dialog .student')).toHaveCount(2)
    await page.locator('dialog .select-all input').check()
    await button('确认选课（2 人）').click()
    await page.getByLabel('验收甲的成绩').fill('95.5')
    await page.getByLabel('验收乙的成绩').fill('59')
    await button('保存成绩').click()
    await expect(page.getByText('已保存 2 条成绩')).toBeVisible()
    await expect(page.getByLabel('验收甲的成绩')).toHaveValue('95.5')
    await button('验收甲').click()
    await expect(page.locator('dialog')).toContainText(title)
    await expect(page.locator('dialog')).toContainText('95.5')
    await page.keyboard.press('Escape')
    await nav('操作日志')
    await expect(page.locator('tbody')).toContainText(title)
  } finally {
    // Cleanup only our exact, unique fixture through the same public endpoints.
    for (const c of await list('courses?q=' + tag)) {
      if (c.code !== tag || c.name !== title) continue
      const query = 'enrollments?courseId=' + c.id
      const entries = await list(query)
      expect(entries.every((r: any) => [tag + '1', tag + '2'].includes(r.studentNo))).toBe(true)
      if (entries.length) {
        const result = await req.put('/api/enrollments/scores', {
          headers,
          data: {
            courseId: c.id,
            items: entries.map((r: any) => ({ id: r.id, version: r.version, score: null })),
          },
        })
        expect(result.status()).toBe(204)
        for (const row of await list(query)) await remove('enrollments', row)
      }
      await remove('courses', c)
    }
    for (const s of await list('students?q=' + tag))
      if ([tag + '1', tag + '2'].includes(s.studentNo)) await remove('students', s)
    for (const c of await list('classes?q=' + tag)) if (c.name === tag) await remove('classes', c)
  }
})
