<template>
  <CatalogBrowser
    :title="title"
    :description="description"
    :base-params="{ category: slug }"
  />
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import CatalogBrowser from '../components/CatalogBrowser.vue'
import { listCategories } from '../api/product'

/** 频道页：一级分类落地页，标题与副文案来自分类树 */
const route = useRoute()
const channels = ref([])

const slug = computed(() => route.params.slug)

const channel = computed(() => channels.value.find((item) => item.slug === slug.value))

const title = computed(() => channel.value?.name || '全部商品')

const description = computed(() => {
  const children = channel.value?.children || []
  return children.length ? children.map((child) => child.name).join(' · ') : ''
})

onMounted(async () => {
  if (!channels.value.length) {
    channels.value = (await listCategories().catch(() => [])) || []
  }
})

watch(slug, async () => {
  if (!channels.value.length) {
    channels.value = (await listCategories().catch(() => [])) || []
  }
})
</script>
