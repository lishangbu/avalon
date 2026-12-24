<script setup lang="ts">
/** 任务命令入口在人物与现场面板间复用；是否能提交始终由服务端状态决定。 */
import {computed} from 'vue'
import {IonButton} from '@ionic/vue'
import type {QuestAction} from './types'
import QuestRewardPreview from './QuestRewardPreview.vue'

const props = defineProps<{actions: QuestAction[]; location: string; busy: boolean; pendingAcceptance: boolean}>()
defineEmits<{accept: [id: string]; interact: [id: string]}>()

const groups = computed(() => ({
  ready: props.actions.filter((action) => action.accepted && action.interactable),
  active: props.actions.filter((action) => action.accepted && !action.interactable),
  available: props.actions.filter((action) => !action.accepted && action.acceptRequired && action.acceptAvailable),
  blocked: props.actions.filter((action) => !action.accepted && action.acceptRequired && !action.acceptAvailable),
  direct: props.actions.filter((action) => !action.accepted && !action.acceptRequired),
}))

function status(action: QuestAction) {
  if (action.accepted && action.interactable) return '可交付'
  if (action.accepted) return '进行中'
  if (action.acceptRequired && action.acceptAvailable) return '可接取'
  if (action.acceptRequired) return '条件不足'
  return action.interactable ? '可操作' : '暂不可操作'
}

function statusClass(action: QuestAction) {
  if (action.accepted && action.interactable) return 'ready'
  if (action.accepted) return 'active'
  if (action.acceptRequired && !action.acceptAvailable) return 'blocked'
  return 'available'
}
</script>

<template>
  <section v-if="actions.length" aria-label="任务委托">
    <template v-for="(items, group) in groups" :key="group">
      <h3 v-if="items.length" class="quest-group-title">
        {{
          group === 'ready'
            ? '可以交付'
            : group === 'active'
              ? '进行中的任务'
              : group === 'available'
                ? '可以接取'
                : group === 'blocked'
                  ? '尚未满足条件'
                  : '可操作任务'
        }}
      </h3>
      <div v-for="action in items" :key="action.id" class="row quest-card">
        <div class="row-title">
          <strong>{{ action.title }}</strong><span class="quest-status" :class="statusClass(action)">{{
            status(action)
          }}</span>
        </div>
        <p v-if="action.guide">{{ action.guide }}</p>
        <p v-if="action.accepted && !action.interactable" class="muted">已接取，完成任务要求后回来交付。</p>
        <p v-if="!action.accepted && action.acceptRequired && !action.acceptAvailable" class="muted">
          当前条件尚未满足，可能需要完成前置任务或达到指定条件。
        </p>
        <QuestRewardPreview :step="action.id" />
        <div v-if="action.location === location" class="quest-action">
          <IonButton
            v-if="action.acceptRequired && !action.accepted"
            :disabled="busy || !action.acceptAvailable || pendingAcceptance"
            @click="$emit('accept', action.id)"
            >接取任务</IonButton
          >
          <IonButton v-else :disabled="busy || !action.interactable" @click="$emit('interact', action.id)">
            {{ action.label }}
          </IonButton>
        </div>
      </div>
    </template>
  </section>
</template>

<style scoped>
.quest-group-title {
  margin-top: 20px;
}

.quest-card:first-of-type {
  border-top: 1px solid var(--game-border);
}

.quest-status {
  padding: 2px 7px;
  border-radius: 999px;
  background: var(--game-tint);
  color: var(--ion-color-primary);
  font-size: 12px;
  white-space: nowrap;
}
.quest-status.ready {
  color: var(--game-gold);
}
.quest-status.active {
  color: var(--ion-color-primary);
}
.quest-status.blocked {
  color: var(--game-muted);
}

.quest-action {
  margin-top: 10px;
}
</style>
