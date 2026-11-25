<template>
  <div class="cell" aria-hidden="true">
    <div class="cell-media skeleton"></div>
    <div class="cell-body">
      <div class="skeleton line line-sm"></div>
      <div class="skeleton line"></div>
      <div class="skeleton line line-short"></div>
    </div>
    <div class="cell-foot">
      <div class="skeleton price"></div>
    </div>
  </div>
</template>

<style scoped>
.cell {
  background: var(--color-paper);
  padding: var(--space-4);
}

.cell-media {
  aspect-ratio: 4 / 3;
}

.cell-body {
  padding-top: var(--space-3);
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.line {
  height: 12px;
}

.line-sm {
  width: 40%;
}

.line-short {
  width: 60%;
}

.cell-foot {
  margin-top: var(--space-3);
  padding-top: var(--space-3);
  border-top: var(--rule);
}

.price {
  height: 26px;
  width: 45%;
}
</style>
