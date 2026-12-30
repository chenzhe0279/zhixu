import { test, expect } from '@playwright/test'
import { problems } from '../src/practice/problems'

test('算法练习场运行、提交、保存和恢复', async ({ page }) => {
  await page.goto('/')
  await page.locator('.app-tile[href="/apps/practice"]').click()
  const code = page.locator('.cm-content')
  await expect(code).toBeVisible()
  await page.getByRole('button', { name: '运行', exact: true }).click()
  await expect(page.locator('.verdict')).toContainText('答案错误', { timeout: 15000 })
  await expect(page.locator('.values')).toContainText('undefined')
  await code.fill(problems[0].solution)
  await page.getByRole('button', { name: '提交', exact: true }).click()
  await expect(page.locator('.verdict')).toContainText('10 / 10', { timeout: 15000 })
  if (process.env.ZX_CAPTURE) await page.screenshot({ path: '../.local/practice-submit.png', fullPage: true })
  await page.getByLabel('收藏题目').click()
  await page.getByRole('button', { name: '笔记', exact: true }).click()
  await page.getByLabel('解题笔记').fill('先查再存')
  await page.getByText('保存笔记').click()
  await page.reload()
  await expect(page.locator('.progress')).toContainText('1 / 16')
  await expect(page.getByLabel('收藏题目')).toHaveAttribute('aria-pressed', 'true')
  await page.getByRole('button', { name: '笔记', exact: true }).click()
  await expect(page.getByLabel('解题笔记')).toHaveValue('先查再存')
  await page.getByText('提交记录').click()
  await expect(page.locator('.submission')).toHaveCount(1)
  await page.getByText('题目描述').click()
  await page.getByText('自定义', { exact: true }).click()
  await page.getByLabel('自定义输入').fill('[[5, 2, 3], 5]')
  await page.getByRole('button', { name: '运行', exact: true }).click()
  await expect(page.locator('.values')).toContainText('[1,2]', { timeout: 15000 })
  if (process.env.ZX_CAPTURE) await page.screenshot({ path: '../.local/practice.png', fullPage: true })
  await page.getByText('题库', { exact: true }).click()
  if (process.env.ZX_CAPTURE)
    await page.screenshot({ path: '../.local/practice-library.png', fullPage: true })
  await page.getByLabel('搜索题目').fill('动态规划')
  await expect(page.locator('.problem-row')).toHaveCount(3)
  await page.locator('.problem-row').first().click()
  await page.setViewportSize({ width: 375, height: 812 })
  await expect
    .poll(() => page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth))
    .toBe(true)
  if (process.env.ZX_CAPTURE) await page.screenshot({ path: '../.local/practice-mobile.png', fullPage: true })
})

for (const language of ['Python', 'Java']) {
  test(language + ' 的全部题解、草稿和自定义测试', async ({ page }) => {
    test.setTimeout(240000)
    await page.goto('/apps/practice')
    const editor = page.locator('.cm-content')
    const languagePicker = page.getByLabel('编程语言')
    await expect(editor).toBeVisible()
    await languagePicker.selectOption(language)
    for (const problem of problems) {
      await page.getByText('题解', { exact: true }).click()
      await page.getByText('展开参考解法').click()
      await page.getByText('载入编辑器').click()
      await page.getByRole('button', { name: '提交', exact: true }).click()
      await expect(page.locator('.verdict'), language + ' ' + problem.id).toContainText('通过', {
        timeout: 30000,
      })
      if (problem === problems[0] && process.env.ZX_CAPTURE)
        await page.screenshot({
          path: '../.local/practice-' + language.toLowerCase() + '.png',
          fullPage: true,
        })
      if (problem !== problems.at(-1)) await page.getByLabel('下一题').click()
    }
    await page.reload()
    await expect(languagePicker).toHaveValue(language)
    await expect(editor).toContainText('stack')
    await page.getByText('自定义', { exact: true }).click()
    await page.getByLabel('自定义输入').fill('[[4,4,4]]')
    await page.getByRole('button', { name: '运行', exact: true }).click()
    await expect(page.locator('.values')).toContainText('12', { timeout: 30000 })
  })
}

test('参考解法通过全部题目，TypeScript 与超时处理可用', async ({ page }) => {
  test.setTimeout(150000)
  await page.goto('/apps/practice')
  await expect(page.locator('.cm-content')).toBeVisible()
  for (const problem of problems) {
    await page.getByText('题解', { exact: true }).click()
    await page.getByText('展开参考解法').click()
    await page.getByText('载入编辑器').click()
    await page.getByRole('button', { name: '提交', exact: true }).click()
    await expect(page.locator('.verdict'), problem.id).toContainText('通过', { timeout: 15000 })
    if (problem !== problems.at(-1)) await page.getByLabel('下一题').click()
  }
  await page.getByLabel('编程语言').selectOption('TypeScript')
  await expect(page.locator('.cm-content')).toContainText('number[]')
  await page.getByText('载入编辑器').click()
  await page.getByRole('button', { name: '提交', exact: true }).click()
  await expect(page.locator('.verdict')).toContainText('通过', { timeout: 20000 })
  await page.locator('.cm-content').fill('function solve() { while (true) {} }')
  await page.getByRole('button', { name: '运行', exact: true }).click()
  await expect(page.locator('.verdict')).toContainText('运行超时', { timeout: 20000 })
})
