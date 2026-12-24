<script setup lang="ts">
import {computed, ref} from 'vue'
import {useQuery} from '@tanstack/vue-query'
import {IonButton} from '@ionic/vue'
import {api} from '@/shared/http'
import ContentLink from '@/features/content/ContentLink.vue'
import AppNotice from '@/shared/ui/AppNotice.vue'
import AppSheet from '@/shared/ui/AppSheet.vue'
const props = defineProps<{step: string}>()
const detailsOpen = ref(false)
function rewardLabel(item: {kind: string; name: string; quantity: number}) {
  return item.kind === 'EXPERIENCE' || item.kind === 'GOLD'
    ? `${item.name} +${item.quantity}`
    : `${item.name} ×${item.quantity}`
}
const rewards = useQuery({
  queryKey: computed(() => ['quests', 'rewards', props.step]),
  queryFn: () =>
    api<{kind: string; code: string | null; name: string; quantity: number}[]>(
      `/api/quests/${encodeURIComponent(props.step)}/rewards`,
    ),
  enabled: true,
})
</script>
<template>
  <div v-if="rewards.isPending.value" class="reward-summary muted">奖励读取中…</div>
  <AppNotice v-else-if="rewards.error.value" tone="danger">{{ rewards.error.value.message }}</AppNotice>
  <div v-else-if="rewards.data.value?.length" class="reward-summary">
    <span>奖励：{{ rewards.data.value.slice(0, 2).map(rewardLabel).join('、') }}</span>
    <IonButton fill="clear" size="small" @click="detailsOpen = true">
      {{ rewards.data.value.length > 2 ? '查看全部' : '详情' }}
    </IonButton>
  </div>
  <div v-else class="reward-summary muted">暂无额外奖励</div>
  <AppSheet v-model="detailsOpen" title="奖励详情">
    <template v-if="rewards.data.value?.length">
      <template v-for="item in rewards.data.value" :key="`${item.kind}-${item.code ?? item.name}`">
        <ContentLink v-if="item.code" kind="item" :code="item.code" :name="rewardLabel(item)" />
        <p v-else>{{ rewardLabel(item) }}</p>
      </template>
    </template>
    <p v-else>此步骤没有额外奖励。</p>
  </AppSheet>
</template>

<style scoped>
.reward-summary {
  display: flex;
  align-items: center;
  gap: 4px;
  color: var(--game-muted);
  font-size: 13px;
}
</style>
