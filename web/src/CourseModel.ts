export type Page<T> = { items: T[]; total: number; page: number; size: number }

export interface CourseForm {
  name: string
  code: string
  term: string
  teacher: string
  credits: number
  capacity: number
}

export interface Course extends CourseForm {
  id: number
  version: number
  studentCount: number
  gradedCount: number
  averageScore: number | null
}

export interface Enrollment {
  id: number
  studentId: number
  studentNo: string
  studentName: string
  className: string
  score: number | null
  version: number
}

export function currentTerm() {
  const now = new Date()
  const start = now.getFullYear() - (now.getMonth() < 7 ? 1 : 0)
  const term = now.getMonth() >= 1 && now.getMonth() < 7 ? 2 : 1
  return start + '-' + (start + 1) + '-' + term
}

export function formatTerm(term: string) {
  const [from, to, part] = term.split('-')
  return from + '–' + to + ' 第' + (part === '1' ? '一' : '二') + '学期'
}

export function scoreText(score: number | null) {
  return score === null ? '未评分' : score >= 90 ? '优秀' : score >= 60 ? '通过' : '未通过'
}

export function validScore(raw: string) {
  return raw === '' || (/^\d{1,3}(?:\.\d)?$/.test(raw) && Number(raw) <= 100)
}

export function summarize(roster: Enrollment[]) {
  const scores = roster.flatMap((item) => (item.score === null ? [] : [item.score]))
  const passing = scores.filter((v) => v >= 60).length
  const count = scores.length
  // Stored marks have one decimal place. Round the mean from integer tenths just like MySQL ROUND(AVG(score), 1).
  const tenths = scores.reduce((sum, value) => sum + Math.round(value * 10), 0)
  return {
    count,
    average: count ? (Math.round(tenths / count) / 10).toFixed(1) : '—',
    pass: count ? (Math.round((1000 * passing) / count) / 10).toFixed(1) + '%' : '—',
    highest: count ? Math.max(...scores) : '—',
    failing: count - passing,
    outstanding: scores.filter((v) => v >= 90).length,
  }
}

function csvCell(value: string | number) {
  let text = String(value)
  // Prevent spreadsheets from treating names or course codes as formulas.
  if (/^(?:[\r\n\t]|\s*[=+\-@＝＋－＠])/.test(text) || /^0\d+$|^\d{16,}$/.test(text)) {
    text = "'" + text
  }
  return '"' + text.replaceAll('"', '""') + '"'
}

export function exportRoster(course: Course, rows: Enrollment[]) {
  const data = [
    ['学期', '课程代码', '课程名称', '授课教师', '学分', '学号', '姓名', '班级', '成绩', '评定'],
    ...rows.map((item) => [
      course.term,
      course.code,
      course.name,
      course.teacher,
      course.credits,
      item.studentNo,
      item.studentName,
      item.className,
      item.score ?? '',
      scoreText(item.score),
    ]),
  ]
  const csv = data.map((line) => line.map(csvCell).join(',')).join('\r\n')
  const url = URL.createObjectURL(new Blob(['\uFEFF', csv], { type: 'text/csv;charset=utf-8' }))
  const link = document.createElement('a')
  link.href = url
  link.download = course.code + '_' + course.term + '_成绩单.csv'
  link.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
