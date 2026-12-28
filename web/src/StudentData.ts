import { computed } from 'vue'
import { user } from './api'

export interface Group {
  id: number
  name: string
  major: string
  grade: number
  advisor: string
  version: number
  studentCount: number
}

export interface StudentFields {
  studentNo: string
  name: string
  gender: string
  classId: number
  status: string
  phone: string | null
  email: string | null
}

export interface Student extends StudentFields {
  id: number
  version: number
  major: string
  className: string
  grade: number
}

export interface Enrollment {
  id: number
  courseCode: string
  courseName: string
  term: string
  credits: number
  score: number | null
}

export const statuses = ['在读', '休学', '毕业', '退学']
export const statusColors: Record<string, string> = {
  在读: 'green',
  休学: 'orange',
  毕业: 'blue',
  退学: 'gray',
}
export const canManage = computed(() => user.value?.role === 'ADMIN')
export const numberPattern = /^[a-z0-9][a-z0-9_-]{1,23}$/i
export const phonePattern = /^(?=(?:\D*\d){5})[0-9+ ()-]{5,20}$/

export { allPages, message, useList, type Page } from './PagedList'
