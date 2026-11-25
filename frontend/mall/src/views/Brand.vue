<template>
  <div>
    <section v-if="brand" class="brand-head container">
      <p class="brand-kicker">品牌馆</p>
      <h1 class="brand-title">{{ brand.name }}</h1>
      <p v-if="brand.description" class="brand-desc">{{ brand.description }}</p>
    </section>

    <CatalogBrowser
      :title="`${brand?.name || '品牌'}的全部商品`"
      :base-params="{ brand: brandId }"
      hide-brand-facet
    />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import CatalogBrowser from '../components/CatalogBrowser.vue'
import { getBrand } from '../api/brand'

/** 品牌馆：品牌头部 + 该品牌的商品列表（列表本身复用目录浏览） */
const route = useRoute()
const brand = ref(null)

const brandId = computed(() => route.params.id)

onMounted(async () => {
  brand.value = await getBrand(brandId.value).catch(() => null)
})
</script>

<style scoped>
.brand-head {
  padding-top: var(--space-12);
  padding-bottom: var(--space-8);
  border-bottom: 2px solid var(--color-ink);
}

.brand-kicker {
  font-size: var(--text-sm);
  color: var(--color-ink-60);
  letter-spacing: var(--tracking-wide);
}

.brand-title {
  margin-top: var(--space-2);
  font-family: var(--font-num);
  font-size: var(--text-hero);
  font-weight: var(--weight-bold);
  letter-spacing: -0.03em;
  line-height: 1.05;
}

.brand-desc {
  margin-top: var(--space-4);
  max-width: 40em;
  color: var(--color-ink-60);
}
</style>
