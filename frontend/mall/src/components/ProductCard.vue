<template>
  <article class="product-card">
    <RouterLink :to="`/product/${product.id}`" class="card-link">
      <div class="cover-wrap">
        <img
          ref="coverRef"
          :src="product.imageUrl"
          :alt="product.name"
          class="cover"
          :class="{ 'is-loaded': loaded }"
          loading="lazy"
          decoding="async"
          @load="loaded = true"
          @error="handleImageError"
        />
      </div>
      <div class="card-body">
        <h3 class="card-title">{{ product.name }}</h3>
        <span class="card-shop">{{ product.shopName || '平台自营' }}</span>
        <p class="card-desc">{{ product.description }}</p>
      </div>
    </RouterLink>

    <div class="card-foot">
      <span class="price tabular"><span class="currency">¥</span>{{ money(product.price) }}</span>
      <el-button
        type="primary"
        size="small"
        circle
        :loading="adding"
        :aria-label="`加入购物车：${product.name}`"
        @click="$emit('add', product, coverRef)"
      >
        <el-icon v-if="added" class="success-pop" aria-hidden="true"><Check /></el-icon>
        <el-icon v-else aria-hidden="true"><Plus /></el-icon>
      </el-button>
    </div>
  </article>
</template>

<script setup>
import { ref } from 'vue'
import { Check, Plus } from '@element-plus/icons-vue'
import { money, onImageError } from '../utils/format'

defineProps({
  product: { type: Object, required: true },
  adding: { type: Boolean, default: false },
  added: { type: Boolean, default: false }
})

defineEmits(['add'])

const coverRef = ref(null)
const loaded = ref(false)

/** 图片加载失败时切换兜底图，同时结束淡入，避免长期半透明 */
const handleImageError = (event) => {
  onImageError(event)
  loaded.value = true
}
</script>

<style scoped>
.product-card {
  display: flex;
  flex-direction: column;
  height: 100%;
  overflow: hidden;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  transition: transform var(--duration-base) var(--ease-standard),
    box-shadow var(--duration-base) var(--ease-standard),
    border-color var(--duration-base) var(--ease-standard);
}

@media (hover: hover) {
  .product-card:hover {
    transform: translateY(-4px);
    border-color: var(--color-primary);
    box-shadow: var(--shadow-md);
  }
}

.card-link {
  display: block;
  color: inherit;
}

.card-link:focus-visible {
  outline-offset: -2px;
}

.cover-wrap {
  position: relative;
  aspect-ratio: 4 / 3;
  overflow: hidden;
  background: var(--color-surface-muted);
}

/* hover 时一道柔和高光扫过封面 */
.cover-wrap::after {
  content: '';
  position: absolute;
  top: -30%;
  bottom: -30%;
  left: -60%;
  width: 45%;
  background: linear-gradient(90deg, transparent, rgba(255, 255, 255, 0.35), transparent);
  transform: rotate(10deg);
  transition: transform 700ms var(--ease-standard);
  pointer-events: none;
}

@media (hover: hover) {
  .product-card:hover .cover-wrap::after {
    transform: translateX(420%) rotate(10deg);
  }
}

.cover {
  width: 100%;
  height: 100%;
  object-fit: cover;
  opacity: 0.72;
  transition: opacity var(--duration-slow) var(--ease-standard),
    transform var(--duration-slow) var(--ease-standard);
}

.cover.is-loaded {
  opacity: 1;
}

@media (hover: hover) {
  .product-card:hover .cover {
    transform: scale(1.03);
  }
}

.card-body {
  padding: var(--space-4) var(--space-4) var(--space-2);
}

.card-title {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 2.6em;
  font-size: 15px;
  font-weight: 600;
  line-height: 1.3;
  color: var(--color-text);
}

.card-shop {
  display: inline-block;
  margin-top: var(--space-2);
  font-size: 12px;
  color: var(--color-text-muted);
}

.card-desc {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  margin-top: var(--space-2);
  font-size: 13px;
  line-height: 1.5;
  color: var(--color-text-secondary);
}

.card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-2) var(--space-4) var(--space-4);
  margin-top: auto;
}

.price {
  font-size: 20px;
  font-weight: 700;
  color: var(--color-text);
}

.currency {
  margin-right: 2px;
  font-size: 13px;
  font-weight: 600;
  color: var(--color-primary-ink);
}

@media (max-width: 640px) {
  .price {
    font-size: 18px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .cover-wrap::after {
    display: none;
  }
}
</style>
