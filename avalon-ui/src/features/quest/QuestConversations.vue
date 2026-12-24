<script setup lang="ts">
import {ref} from 'vue'
import type {QuestConversation} from './types'

defineProps<{conversations: QuestConversation[]}>()
const open = ref<string>()
</script>

<template>
  <section v-if="conversations.length" aria-label="现场交谈">
    <article v-for="conversation in conversations" :key="conversation.step + conversation.stage" class="conversation">
      <button
        class="conversation-toggle"
        :aria-expanded="open === conversation.step + conversation.stage"
        @click="
          open = open === conversation.step + conversation.stage ? undefined : conversation.step + conversation.stage
        "
      >
        <span>{{ conversation.speaker }} · {{ conversation.title }}</span>
        <span class="conversation-mark">{{ open === conversation.step + conversation.stage ? '收起' : '查看' }}</span>
      </button>
      <p v-if="open === conversation.step + conversation.stage">{{ conversation.text }}</p>
    </article>
  </section>
</template>

<style scoped>
.conversation {
  padding-block: 0.75rem;
  border-bottom: 1px solid var(--ion-color-step-150, #ddd);
  overflow-wrap: anywhere;
}
p {
  line-height: 1.8;
  white-space: pre-line;
}
.conversation-toggle {
  width: 100%;
  display: flex;
  justify-content: space-between;
  gap: 8px;
  min-height: 40px;
  border: 0;
  background: transparent;
  color: var(--ion-text-color);
  text-align: left;
}
.conversation-mark {
  color: var(--ion-color-primary);
  font-size: 13px;
  white-space: nowrap;
}
</style>
