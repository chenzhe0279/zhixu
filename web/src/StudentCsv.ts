import Papa from 'papaparse'
import {
  numberPattern,
  phonePattern,
  statuses,
  type Group,
  type Student,
  type StudentFields,
} from './StudentData'

const header = ['学号', '姓名', '性别', '班级', '学籍状态', '联系电话', '电子邮箱']

export function downloadRoster(students?: Student[]) {
  const rows =
    students?.map((s) => [
      s.studentNo,
      s.name,
      s.gender,
      s.className,
      s.status,
      s.phone || '',
      s.email || '',
    ]) ?? []
  const csv = Papa.unparse([header, ...rows], {
    quotes: true,
    escapeFormulae: /^(?:\s*[=+\-@\t\r＝＋－＠]|0\d+$|\d{16,}$)/,
    newline: '\r\n',
  })
  const url = URL.createObjectURL(new Blob(['\uFEFF', csv], { type: 'text/csv;charset=utf-8' }))
  const link = document.createElement('a')
  link.href = url
  link.download = students ? '学生名册-' + students.length + '人.csv' : '学生导入模板.csv'
  link.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}

export function parseRoster(input: string, groups: Group[]) {
  if (input.includes('\uFFFD')) throw new Error('文件编码异常，请另存为 CSV UTF-8 文件。')
  const { data, errors } = Papa.parse<string[]>(input, { delimiter: ',', skipEmptyLines: 'greedy' })
  if (errors.length) throw new Error('CSV 格式有误，请检查引号和英文逗号的位置。')
  const fields = data.shift()?.map((field) => field.trim())
  if (fields?.length !== header.length || !header.every((key, i) => key === fields[i])) {
    throw new Error('表头与模板不一致，请下载模板并按列填写。')
  }
  if (!data.length) throw new Error('文件中没有学生记录。')
  if (data.length > 500) throw new Error('单次最多导入 500 人，请拆分文件后重试。')
  const numbers = new Set<string>()
  const groupIds = new Map(groups.map((g) => [g.name, g.id]))
  const issues: string[] = []
  const items: StudentFields[] = []
  data.forEach((row, index) => {
    const [studentNo, name, gender, className, status, phone, email] = row.map((value) =>
      value.trim().replace(/^'(?=[=+\-@＝＋－＠]|0\d+$|\d{16,}$)/, ''),
    )
    const problem = (reason: string) => issues.push('第 ' + (index + 1) + ' 条 · ' + reason)
    if (row.length !== header.length) return problem('列数不符，请保留空列')
    if (!numberPattern.test(studentNo)) return problem('学号格式不正确')
    if (numbers.has(studentNo.toUpperCase())) return problem('文件内学号重复')
    numbers.add(studentNo.toUpperCase())
    if (!name || name.length > 40 || /\p{Cc}/u.test(name))
      return problem('姓名应为 1 到 40 个字符，且不能有换行或控制字符')
    if (!['男', '女'].includes(gender)) return problem('性别应为男或女')
    const classId = groupIds.get(className)
    if (!classId) return problem('班级不存在，请先建班或检查名称')
    if (!statuses.includes(status)) return problem('学籍状态须为 ' + statuses.join('、') + ' 之一')
    if (phone && !phonePattern.test(phone)) return problem('联系电话格式不正确')
    if (email && (email.length > 100 || !/^[^\s@]+@[^\s@]+$/.test(email))) return problem('邮箱格式不正确')
    items.push({ studentNo, name, gender, classId, status, phone: phone || null, email: email || null })
  })
  return { issues, items }
}
