// 活动状态统一字典（与后端 StatusConstants.Activity 及 sql/00_schema.sql ich_activity.status 严格一致）
export const ACTIVITY_STATUS = {
  PENDING: 0,
  ENROLLING: 1,
  ENROLL_CLOSED: 2,
  ONGOING: 3,
  ENDED: 4,
  CANCELLED: 5
}

export const ACTIVITY_STATUS_TEXT = {
  0: '待审核',
  1: '报名中',
  2: '报名结束',
  3: '进行中',
  4: '已结束',
  5: '已取消'
}

export const ACTIVITY_STATUS_TAG = {
  0: 'warning',
  1: 'success',
  2: 'info',
  3: 'primary',
  4: 'info',
  5: 'danger'
}

export const ACTIVITY_STATUS_OPTIONS = [
  { value: 0, label: '待审核' },
  { value: 1, label: '报名中' },
  { value: 2, label: '报名结束' },
  { value: 3, label: '进行中' },
  { value: 4, label: '已结束' },
  { value: 5, label: '已取消' }
]

export function activityStatusText(status, fallback = '未知') {
  return ACTIVITY_STATUS_TEXT[status] || fallback
}

export function activityStatusTag(status) {
  return ACTIVITY_STATUS_TAG[status] || 'info'
}