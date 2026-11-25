<template>
  <div class="notifications-page container">
    <header class="page-head">
      <div>
        <h1>消息通知</h1>
        <p class="page-sub">店铺审核、售后进展与审核结果都会出现在这里。</p>
      </div>
      <el-button
        v-if="unreadCount > 0"
        plain
        :loading="markingAll"
        @click="markAll"
      >全部已读</el-button>
    </header>

    <el-alert v-if="loadError" type="error" :closable="false" class="load-error">
      <template #title>消息加载失败：{{ loadError }}</template>
      <el-button size="small" type="primary" plain @click="load">重新加载</el-button>
    </el-alert>

    <div v-if="!loading && !loadError && items.length === 0" class="empty">
      <p class="empty-title">暂时没有消息</p>
      <p class="empty-hint">店铺审核或售后有进展时，会在这里提醒你。</p>
    </div>

    <ul v-else class="notice-list">
      <li
        v-for="item in items"
        :key="item.id"
        class="notice"
        :class="{ 'is-unread': !item.read }"
      >
        <button type="button" class="notice-btn" @click="open(item)">
          <span class="notice-dot" aria-hidden="true"></span>
          <span class="notice-main">
            <span class="notice-title">
              {{ item.title }}
              <span v-if="!item.read" class="sr-only">（未读）</span>
            </span>
            <span class="notice-content">{{ item.content }}</span>
            <span class="notice-time">{{ formatTime(item.createdAt) }}</span>
          </span>
          <el-icon class="notice-arrow" aria-hidden="true"><ArrowRight /></el-icon>
        </button>
      </li>
    </ul>

    <PagerBar
      :page="page"
      :size="size"
      :total="total"
      :page-sizes="[10, 20, 50]"
      @update:page="handlePageChange"
      @update:size="handleSizeChange"
    />
  </div>
</template>

<script setup>
/**
 * 站内消息：列出当前用户的通知，点击标记已读并跳转到相关页面。
 */
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight } from '@element-plus/icons-vue'
import * as notificationApi from '../api/notification'
import { useNotificationStore } from '../stores/notification'
import { formatDateTime } from '../utils/format'
import PagerBar from '../components/PagerBar.vue'

const router = useRouter()
const notificationStore = useNotificationStore()

const items = ref([])
const loading = ref(false)
const loadError = ref('')
const markingAll = ref(false)
const page = ref(0)
const size = ref(20)
const total = ref(0)
const unreadCount = ref(0)

const formatTime = formatDateTime

const load = async () => {
  loading.value = true
  loadError.value = ''
  try {
    const result = await notificationApi.listNotifications({
      page: page.value,
      size: size.value
    })
    items.value = result?.content || []
    total.value = result?.totalElements || 0
    unreadCount.value = items.value.filter((item) => !item.read).length
    await notificationStore.loadUnread()
  } catch (e) {
    loadError.value = e?.message || '网络异常'
  } finally {
    loading.value = false
  }
}

onMounted(load)

const handlePageChange = (nextPage) => {
  page.value = nextPage
  load()
}

const handleSizeChange = (nextSize) => {
  size.value = nextSize
  page.value = 0
  load()
}

const open = async (item) => {
  if (!item.read) {
    try {
      await notificationApi.markRead(item.id)
      item.read = true
      unreadCount.value = Math.max(0, unreadCount.value - 1)
      notificationStore.unread = Math.max(0, notificationStore.unread - 1)
    } catch (e) {
      /* 标记失败不阻止跳转 */
    }
  }
  if (item.link) {
    router.push(item.link)
  }
}

const markAll = async () => {
  markingAll.value = true
  try {
    await notificationApi.markAllRead()
    items.value.forEach((item) => { item.read = true })
    unreadCount.value = 0
    notificationStore.unread = 0
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    markingAll.value = false
  }
}
</script>

<style scoped>
.notifications-page {
  padding: var(--space-10) 0 var(--space-16);
}

.page-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-4);
  flex-wrap: wrap;
  margin-bottom: var(--space-6);
}

.page-head h1 {
  font-size: clamp(1.6rem, 3vw, 2rem);
  font-weight: 750;
  letter-spacing: -0.01em;
}

.page-sub {
  margin-top: var(--space-1);
  font-size: 13px;
  color: var(--color-text-muted);
}

.load-error {
  margin-bottom: var(--space-5);
}

.notice-list {
  margin: 0;
  padding: 0;
  list-style: none;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  overflow: hidden;
}

.notice {
  border-bottom: 1px solid var(--color-border);
}

.notice:last-child {
  border-bottom: none;
}

.notice.is-unread {
  background: var(--color-primary-soft);
}

.notice-btn {
  display: flex;
  align-items: flex-start;
  gap: var(--space-3);
  width: 100%;
  padding: var(--space-4) var(--space-5);
  border: none;
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition: background-color var(--duration-base) var(--ease-standard);
}

.notice-btn:hover {
  background: color-mix(in srgb, var(--color-primary) 6%, transparent);
}

.notice-dot {
  flex: none;
  width: 8px;
  height: 8px;
  margin-top: 7px;
  border-radius: 50%;
  background: transparent;
}

.notice.is-unread .notice-dot {
  background: var(--color-primary);
}

.notice-main {
  display: flex;
  flex-direction: column;
  gap: 4px;
  flex: 1;
  min-width: 0;
}

.notice-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--color-text);
}

.notice-content {
  font-size: 13px;
  color: var(--color-text-secondary);
  line-height: 1.6;
}

.notice-time {
  font-size: 12px;
  color: var(--color-text-muted);
}

.notice-arrow {
  flex: none;
  margin-top: 4px;
  color: var(--color-text-muted);
}

.empty {
  padding: var(--space-16) var(--space-6);
  text-align: center;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
}

.empty-title {
  font-size: 1.1rem;
  font-weight: 700;
}

.empty-hint {
  margin-top: var(--space-2);
  font-size: 14px;
  color: var(--color-text-muted);
}

@media (max-width: 640px) {
  .notifications-page {
    padding-top: var(--space-6);
  }

  .notice-btn {
    padding: var(--space-4);
  }
}
</style>
