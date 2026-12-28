import { test, expect, type Page } from '@playwright/test'

async function capture(page: Page, name: string) {
  await expect
    .poll(() => page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth))
    .toBe(true)
  if (process.env.ZX_CAPTURE) {
    await page.screenshot({ path: '../.local/' + name + '.png', animations: 'disabled', fullPage: true })
  }
}

test('统一入口、访客阅读、筛选、归档和教务入口', async ({ page }) => {
  const errors: string[] = []
  page.on('pageerror', (err) => errors.push(err.message))
  await page.goto('/')
  await expect(page.getByRole('heading', { name: '应用中心' })).toBeVisible()
  await expect(page.locator('.app-tile')).toHaveCount(3)
  await capture(page, 'portal')
  await page.setViewportSize({ width: 375, height: 812 })
  await capture(page, 'portal-mobile')
  await page.getByRole('button', { name: '列表视图' }).click()
  await page.getByLabel('搜索应用').fill('博客')
  await expect(page.locator('.app-tile')).toHaveCount(1)
  await page.locator('.app-tile').click()
  await expect(page.locator('.featured')).toBeVisible()
  await capture(page, 'blog-mobile')
  await page.setViewportSize({ width: 1440, height: 940 })
  await capture(page, 'blog')
  await page.getByRole('button', { name: '夜间模式' }).click()
  await page.getByRole('link', { name: '阅读全文' }).click()
  await expect(page.locator('.blog.night .zx-prose')).toBeVisible()
  await expect(page.locator('.outline a').first()).toBeVisible()
  await capture(page, 'reader-night')
  await page.getByRole('button', { name: '浅色模式' }).click()
  await capture(page, 'reader')
  await page.locator('.outline a').first().click()
  await expect(page).toHaveURL(/#section-1$/)
  await page.locator('.article-end a').first().click()
  await expect(page.locator('.results')).toBeVisible()
  await page.getByRole('link', { name: '清除筛选' }).click()
  await page.getByRole('searchbox', { name: '搜索文章' }).fill('版本检查')
  await page.getByRole('searchbox', { name: '搜索文章' }).press('Enter')
  await expect(page.locator('.stories h2')).toContainText('版本检查')
  await page.getByRole('link', { name: '归档', exact: true }).click()
  await expect(page.locator('.archive-page section a').first()).toBeVisible()
  await page.getByRole('link', { name: '关于', exact: true }).click()
  await expect(page.locator('.about .zx-prose')).toBeVisible()
  await page.getByRole('link', { name: '应用中心' }).click()
  await page.locator('.app-tile[href="/campus"]').click()
  await expect(page.locator('#username')).toBeVisible()
  await page.getByRole('link', { name: '应用中心' }).click()
  await page.locator('.app-tile[href="/blog"]').click()
  await page.getByRole('link', { name: '写作' }).click()
  await expect(page.getByRole('heading', { name: '站长登录' })).toBeVisible()
  await expect(page.locator('.studio')).toHaveCount(0)
  expect(errors).toEqual([])
})

test('同一会话切换系统，独立访客核对草稿、发布、更新和撤回', async ({ page, browser }) => {
  const tag = 'QA' + Date.now()
  const title = '流程验证' + tag
  const visitor = await browser.newPage({ baseURL: 'http://127.0.0.1:18086' })
  const button = (name: string) => page.getByRole('button', { name, exact: true })
  const api = page.request
  let id = 0
  try {
    await page.goto('/')
    await button('登录').click()
    await page.getByLabel('登录账号').fill('admin')
    await page.getByLabel('登录密码').fill(process.env.ZX_E2E_PASSWORD!)
    await page.locator('dialog').getByRole('button', { name: '登录', exact: true }).click()
    await expect(page.locator('.portal-account')).toBeVisible()
    await page.locator('.app-tile[href="/campus"]').click()
    await expect(page.getByText('最近新增学生')).toBeVisible()
    await page.getByRole('link', { name: '应用中心' }).click()
    await page.locator('.app-tile[href="/blog"]').click()
    await page.getByRole('link', { name: '工作室' }).click()
    await expect(page.locator('.studio-row').nth(1)).toBeVisible()
    await capture(page, 'studio')
    await page.getByRole('link', { name: '写文章' }).click()
    await page.getByLabel('文章标题').fill(title)
    await page.getByLabel('文章正文').fill('## 公开内容\n\n**第一版**\n\n<img src=x onerror=alert(1)>')
    await page.locator('#studio-tags').fill(tag)
    await page.locator('#studio-tags').press('Enter')
    await expect(page.locator('.studio-reading strong')).toHaveText('第一版')
    await expect(page.locator('.studio-reading img')).toHaveCount(0)
    await capture(page, 'editor')
    await page.setViewportSize({ width: 375, height: 812 })
    await capture(page, 'editor-mobile')
    await page.setViewportSize({ width: 1440, height: 960 })
    await page.keyboard.press('Control+s')
    await expect(page).toHaveURL(/#edit\/\d+$/)
    id = Number(page.url().split('/').at(-1))
    const publicUrl = '/api/blog/posts/' + id
    expect((await visitor.request.get(publicUrl)).status()).toBe(404)
    await button('发布文章').click()
    await button('确认发布').click()
    await expect(page.locator('.studio-state')).toHaveText('已发布')
    await visitor.goto('/blog/post/' + id)
    await expect(visitor.locator('.zx-prose strong')).toHaveText('第一版')
    await expect(visitor.locator('.zx-prose img')).toHaveCount(0)
    await page.getByLabel('文章正文').fill('## 仅作者可见\n\n**第二版**')
    await button('保存草稿').click()
    await expect(page.locator('.studio-state')).toHaveText('待更新')
    await visitor.reload()
    await expect(visitor.locator('.zx-prose strong')).toHaveText('第一版')
    await button('发布更新').click()
    await button('确认发布').click()
    await expect(page.locator('.studio-state')).toHaveText('已发布')
    await visitor.reload()
    await expect(visitor.locator('.zx-prose strong')).toHaveText('第二版')
    await button('文章管理').click()
    const row = page.locator('.studio-row').filter({ hasText: title })
    await row.getByRole('button', { name: '撤回' }).click()
    await button('确认撤回').click()
    await expect(row.locator('.studio-state')).toHaveText('草稿')
    expect((await visitor.request.get(publicUrl)).status()).toBe(404)
    await row.getByRole('button', { name: '删除草稿' }).click()
    await button('确认删除').click()
    await expect(row).toHaveCount(0)
  } finally {
    await visitor.close()
    if (id) {
      const url = '/api/blog/admin/posts/' + id
      const result = await api.get(url)
      if (result.ok()) {
        let post = await result.json()
        if (post.title === title) {
          const headers = { 'X-CSRF-TOKEN': (await (await api.get('/api/csrf')).json()).token }
          if (post.status !== 'DRAFT')
            post = await (await api.post(url + '/withdraw?version=' + post.version, { headers })).json()
          expect((await api.delete(url + '?version=' + post.version, { headers })).status()).toBe(204)
        }
      }
    }
  }
})
