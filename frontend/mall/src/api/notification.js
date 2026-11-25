import request from './request'

export const listNotifications = (params) =>
  request.get('/user-actions/notifications', { params })

export const getUnreadCount = () =>
  request.get('/user-actions/notifications/unread-count')

export const markRead = (id) =>
  request.put(`/user-actions/notifications/${id}/read`)

export const markAllRead = () =>
  request.put('/user-actions/notifications/read-all')
