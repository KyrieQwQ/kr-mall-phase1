<template>
  <CatalogBrowser
    :title="title"
    description="按名称匹配的商品，可用左侧品牌与规格继续缩小范围"
    :base-params="params"
  />
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import CatalogBrowser from '../components/CatalogBrowser.vue'

/** 搜索页：与频道页共用目录浏览，只是把关键字固定在 URL 上 */
const route = useRoute()

const keyword = computed(() => (typeof route.query.q === 'string' ? route.query.q : ''))

const title = computed(() => (keyword.value ? `搜索「${keyword.value}」` : '搜索'))

const params = computed(() => (keyword.value ? { q: keyword.value } : {}))
</script>
