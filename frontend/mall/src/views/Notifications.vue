<template>
  <div class="notices container">
    <header class="notices-head">
      <h1 class="notices-title">消息通知</h1>
      <button
        type="button"
        class="btn btn-sm"
        :disabled="!items.some((item) => !item.readFlag)"
        @click="readAll"
      >
        全部标为已读
      </button>
    </header>

    <div v-if="loading" class="skeleton list-skeleton"></div>

    <div v-else-if="!items.length" class="empty">
      <p class="empty-title">还没有消息</p>
      <p>下单、发货、售后进度都会在这里通知你。</p>
    </div>

    <template v-else>
      <ul class="notice-list">
        <li v-for="item in items" :key="item.id">
          <button
            type="button"
            class="notice"
            :class="{ unread: !item.readFlag }"
            @click="open(item)"
          >
            <span class="notice-dot" aria-hidden="true"></span>
            <span class="notice-main">
              <span class="notice-title">{{ item.title }}</span>
              <span class="notice-body faint">{{ item.content }}</span>
            </span>
            <span class="notice-time faint">{{ formatTime(item.createdAt) }}</span>
          </button>
        </li>
      </ul>

      <Pager
        :page="page"
        :total-pages="totalPages"
        :total-elements="total"
        @change="goPage"
      />
    </template>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import Pager from '../components/Pager.vue'
import { listNotifications, markAllRead, markRead } from '../api/notification'
import { useNotificationStore } from '../stores/notification'

const router = useRouter()
const notificationStore = useNotificationStore()

const items = ref([])
const page = ref(0)
const totalPages = ref(0)
const total = ref(0)
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const result = await listNotifications({ page: page.value, size: 10 })
    items.value = result.content || []
    total.value = result.totalElements || 0
    totalPages.value = result.totalPages || 0
  } catch (e) {
    items.value = []
  } finally {
    loading.value = false
  }
}

function goPage(next) {
  page.value = next
  load()
}

async function open(item) {
  if (!item.readFlag) {
    await markRead(item.id).catch(() => {})
    item.readFlag = true
    notificationStore.loadUnread?.()
  }
  if (item.link) {
    router.push(item.link)
  }
}

async function readAll() {
  await markAllRead()
  items.value = items.value.map((item) => ({ ...item, readFlag: true }))
  notificationStore.loadUnread?.()
}

function formatTime(raw) {
  if (!raw) {
    return ''
  }
  const date = new Date(raw)
  if (Number.isNaN(date.getTime())) {
    return String(raw)
  }
  const pad = (n) => String(n).padStart(2, '0')
  return `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(
    date.getMinutes()
  )}`
}

onMounted(load)
</script>

<style scoped>
.notices {
  padding-top: var(--space-10);
  max-width: 900px;
}

.notices-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-4);
  padding-bottom: var(--space-4);
  border-bottom: 2px solid var(--color-ink);
}

.notices-title {
  font-size: var(--text-display);
  letter-spacing: -0.03em;
}

.notice-list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.notice {
  display: flex;
  align-items: flex-start;
  gap: var(--space-3);
  width: 100%;
  padding: var(--space-4) 0;
  border: 0;
  border-bottom: var(--rule);
  background: none;
  text-align: left;
  cursor: pointer;
}

.notice:hover .notice-title {
  color: var(--color-alert);
}

.notice-dot {
  width: 6px;
  height: 6px;
  margin-top: 8px;
  background: transparent;
}

.notice.unread .notice-dot {
  background: var(--color-alert);
}

.notice-main {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
  flex: 1;
}

.notice-title {
  font-size: var(--text-base);
  font-weight: var(--weight-medium);
  color: var(--color-ink-60);
}

.notice.unread .notice-title {
  color: var(--color-ink);
  font-weight: var(--weight-bold);
}

.notice-body {
  font-size: var(--text-sm);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.notice-time {
  font-size: var(--text-xs);
  white-space: nowrap;
}

.list-skeleton {
  height: 240px;
  margin-top: var(--space-4);
}
</style>
