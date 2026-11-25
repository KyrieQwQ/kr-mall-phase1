<template>
  <div class="home">
    <section class="hero container">
      <p class="hero-kicker">综合百货 · 自营为主</p>
      <h1 class="hero-title">
        从一支耳机<br />到一间厨房
      </h1>
      <p class="hero-note">
        数码、家电、日用、美妆、食品、服饰，同一次下单都能买到。
        价格、库存与订单以服务端为准。
      </p>
    </section>

    <section class="channels container" aria-label="商品频道">
      <RouterLink
        v-for="channel in channels"
        :key="channel.id"
        :to="`/c/${channel.slug}`"
        class="channel-cell"
      >
        <span class="channel-name">{{ channel.name }}</span>
        <span class="channel-sub faint">
          {{ channel.children.map((child) => child.name).join(' · ') || '敬请期待' }}
        </span>
        <span class="channel-count num">{{ channel.productCount }} 件</span>
      </RouterLink>
    </section>

    <section v-if="brands.length" class="brands container" aria-label="品牌">
      <div class="section-head">
        <h2 class="section-title">品牌</h2>
        <p class="faint">按品牌逛，看到同一家的全部货</p>
      </div>
      <div class="brand-row">
        <RouterLink
          v-for="brand in brands"
          :key="brand.id"
          :to="`/brand/${brand.id}`"
          class="brand-cell"
        >
          <span class="brand-name">{{ brand.name }}</span>
          <span class="brand-desc faint">{{ brand.description }}</span>
        </RouterLink>
      </div>
    </section>

    <section
      v-for="floor in floors"
      :key="floor.slug"
      class="floor container"
      :aria-label="floor.name"
    >
      <div class="section-head">
        <h2 class="section-title">{{ floor.name }}</h2>
        <RouterLink :to="`/c/${floor.slug}`" class="more">查看全部</RouterLink>
      </div>
      <ProductGrid :products="floor.products" :columns="4" />
    </section>

    <section v-if="!loading && !floors.length" class="container empty">
      <p class="empty-title">还没有上架商品</p>
      <p>管理员在后台新增商品后，这里会自动出现。</p>
    </section>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import ProductGrid from '../components/ProductGrid.vue'
import { listCategories, listProducts } from '../api/product'
import { listBrands } from '../api/brand'

const channels = ref([])
const brands = ref([])
const floors = ref([])
const loading = ref(true)

async function load() {
  loading.value = true
  try {
    const [tree, brandList] = await Promise.all([
      listCategories().catch(() => []),
      listBrands().catch(() => [])
    ])
    channels.value = tree || []
    brands.value = brandList || []

    // 每个频道取前 4 个商品做楼层；没有商品的频道不出楼层
    const withProducts = (channels.value || []).filter((channel) => channel.productCount > 0)
    const results = await Promise.all(
      withProducts.map(async (channel) => {
        const page = await listProducts({ category: channel.slug, size: 4 }).catch(() => null)
        return page?.content?.length
          ? { slug: channel.slug, name: channel.name, products: page.content }
          : null
      })
    )
    floors.value = results.filter(Boolean)
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.home {
  padding-bottom: var(--space-8);
}

/* ---------- Hero ---------- */

.hero {
  padding-top: var(--space-16);
  padding-bottom: var(--space-12);
  border-bottom: var(--rule);
}

.hero-kicker {
  font-size: var(--text-sm);
  color: var(--color-ink-60);
  letter-spacing: var(--tracking-wide);
}

.hero-title {
  margin-top: var(--space-4);
  font-size: var(--text-hero);
  font-weight: var(--weight-bold);
  letter-spacing: -0.04em;
  line-height: 1.05;
}

.hero-note {
  margin-top: var(--space-6);
  max-width: 34em;
  color: var(--color-ink-60);
}

/* ---------- 频道 ---------- */

.channels {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 1px;
  background: var(--color-rule);
  border: var(--rule);
  border-top: 0;
}

.channel-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: var(--space-6);
  background: var(--color-paper);
  transition: background var(--duration-fast) var(--ease-standard);
}

.channel-cell:hover {
  background: var(--color-bone);
}

.channel-name {
  font-size: var(--text-xl);
  font-weight: var(--weight-bold);
  letter-spacing: -0.02em;
}

.channel-sub {
  font-size: var(--text-xs);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.channel-count {
  margin-top: var(--space-3);
  font-size: var(--text-xs);
  color: var(--color-ink-30);
}

/* ---------- 区块 ---------- */

.section-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-4);
  padding-bottom: var(--space-3);
  margin-bottom: var(--space-4);
  border-bottom: 2px solid var(--color-ink);
}

.section-head .faint {
  font-size: var(--text-sm);
}

.more {
  font-size: var(--text-sm);
  color: var(--color-ink-60);
  border-bottom: 1px solid var(--color-rule-strong);
  padding-bottom: 1px;
}

.more:hover {
  color: var(--color-ink);
  border-color: var(--color-ink);
}

.brands {
  padding-top: var(--space-12);
}

.brand-row {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 1px;
  background: var(--color-rule);
  border: var(--rule);
}

.brand-cell {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
  padding: var(--space-5) var(--space-4);
  background: var(--color-paper);
}

.brand-cell:hover {
  background: var(--color-bone);
}

.brand-name {
  font-family: var(--font-num);
  font-size: var(--text-base);
  font-weight: var(--weight-bold);
  letter-spacing: 0.02em;
}

.brand-desc {
  font-size: var(--text-xs);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.floor {
  padding-top: var(--space-12);
}

@media (max-width: 1000px) {
  .channels {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .brand-row {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 560px) {
  .channels {
    grid-template-columns: repeat(1, minmax(0, 1fr));
  }

  .brand-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .hero {
    padding-top: var(--space-10);
  }
}
</style>
