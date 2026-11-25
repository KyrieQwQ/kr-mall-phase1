<template>
  <article class="product-card skeleton-card" aria-hidden="true">
    <div class="cover skeleton"></div>
    <div class="card-body">
      <div class="line skeleton" style="width: 72%"></div>
      <div class="line skeleton" style="width: 38%"></div>
      <div class="line skeleton" style="width: 92%"></div>
    </div>
    <div class="card-foot">
      <div class="price skeleton"></div>
      <div class="round skeleton"></div>
    </div>
  </article>
</template>

<style scoped>
.product-card {
  display: flex;
  flex-direction: column;
  height: 100%;
  overflow: hidden;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
}

.cover {
  aspect-ratio: 4 / 3;
}

.card-body {
  padding: var(--space-4) var(--space-4) var(--space-2);
}

.line {
  height: 12px;
  margin-top: 10px;
  border-radius: var(--radius-xs);
}

.line:first-child {
  height: 16px;
  margin-top: 0;
}

.card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: var(--space-2) var(--space-4) var(--space-4);
  margin-top: auto;
}

.price {
  width: 64px;
  height: 20px;
}

.round {
  width: 32px;
  height: 32px;
  border-radius: 50%;
}
</style>
