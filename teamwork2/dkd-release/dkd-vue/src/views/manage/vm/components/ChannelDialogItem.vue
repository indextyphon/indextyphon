<template>
  <div v-if="channel" class="item">
    <div class="code">
      {{ channel.channelCode }}
    </div>
    <div class="sku">
      <img
        class="img"
        :src="channel.sku && channel.sku.skuImage
          ? channel.sku.skuImage
          : require('@/assets/vm/default_sku.png')"
      />
      <div class="name" :title="channel.sku ? channel.sku.skuName : '暂无商品'">
        {{ channel.sku ? channel.sku.skuName : '暂无商品' }}
      </div>
      <!-- 新增：库存进度（ChannelVo 没有 capacity 字段时整块不渲染，不会报错） -->
      <div class="stock" v-if="hasStock()">
        <div class="stock-bar">
          <div
            class="stock-fill"
            :style="{ width: stockPct(channel) + '%', background: barColor(channel) }"
          ></div>
        </div>
        <div class="stock-txt">
          {{ channel.currentCapacity }}/{{ channel.maxCapacity }}
        </div>
      </div>
    </div>
    <div>
      <el-button
        type="text"
        class="el-button--primary-text"
        @click="handleSetClick"
      >
        添加
      </el-button>
      <el-button
        type="text"
        class="el-button--danger-text"
        :disabled="!channel.sku ? true : false"
        @click="handleRemoveClick"
      >
        删除
      </el-button>
    </div>
  </div>
</template>

<script setup>
import { require } from '@/utils/validate';

const props = defineProps({
  currentIndex: {
    type: Number,
    default: 0,
  },
  channel: {
    type: Object,
    default: () => ({}),
  },
});

const emit = defineEmits(['openSetSkuDialog', 'openRemoveSkuDialog']);

/* ========== 库存展示：全部用普通函数，不用 computed ========== */
// 用函数而不是常量，切换设备后才会跟着重新求值
function hasStock() {
  return (
    !!props.channel &&
    props.channel.currentCapacity !== undefined &&
    props.channel.currentCapacity !== null &&
    props.channel.maxCapacity !== undefined &&
    props.channel.maxCapacity !== null
  );
}

function stockPct(ch) {
  const max = Number(ch.maxCapacity) || 0;
  const cur = Number(ch.currentCapacity) || 0;
  if (max <= 0) return 0;
  return Math.min(100, Math.round((cur / max) * 100));
}

function barColor(ch) {
  const p = stockPct(ch);
  if (p <= 20) return '#f56c6c';
  if (p <= 45) return '#e6a23c';
  return '#67c23a';
}

/* ========== 原有交互 ========== */
// 添加商品
const handleSetClick = () => {
  emit('openSetSkuDialog', props.currentIndex, props.channel.channelCode);
};

// 删除产品
const handleRemoveClick = () => {
  emit('openRemoveSkuDialog', props.currentIndex, props.channel.channelCode);
};
</script>

<style scoped lang="scss">
@import '@/assets/styles/variables.module.scss';

.item {
  position: relative;
  width: 150px;
  height: 200px; /* 180 → 200，给库存条腾空间 */
  background: $base-menu-light-background;
  box-shadow: 0px 2px 4px 0px rgba(0, 0, 0, 0.06);
  border-radius: 4px;
  text-align: center;

  .code {
    position: absolute;
    top: 10px;
    left: 0;
    width: 43px;
    height: 23px;
    line-height: 23px;
    background: #829bed;
    border-radius: 0px 10px 10px 0px;
    font-size: 12px;
    color: $base-menu-light-background;
  }

  .sku {
    height: 155px; /* 135 → 155 */
    padding-top: 14px;
    background-color: #f6f7fb;
    border-radius: 4px;

    .img {
      display: inline-block;
      width: 76px; /* 84 → 76 */
      height: 66px; /* 78 → 66 */
      margin-bottom: 6px;
      object-fit: contain;
    }

    .name {
      padding: 0 12px;
      margin-bottom: 6px;
      overflow: hidden;
      white-space: nowrap;
      font-size: 13px;
      text-overflow: ellipsis;
    }

    /* 新增：库存进度条 */
    .stock {
      padding: 0 12px;

      .stock-bar {
        height: 4px;
        overflow: hidden;
        background: #ebeef5;
        border-radius: 2px;
      }

      .stock-fill {
        height: 100%;
        transition: width 0.3s ease;
      }

      .stock-txt {
        margin-top: 4px;
        font-size: 11px;
        line-height: 1;
        color: #909399;
      }
    }
  }
}
</style>
